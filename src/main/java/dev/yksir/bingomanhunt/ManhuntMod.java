package dev.yksir.bingomanhunt;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import org.slf4j.*;
import java.util.List;
import static net.minecraft.commands.Commands.*;

public final class ManhuntMod implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("bingo_manhunt");
    public static Item TRACKER;
    @Override public void onInitialize() {
        ManhuntDefaults.load();
        var id = Identifier.fromNamespaceAndPath("bingo_manhunt", "tracking_compass");
        var key = ResourceKey.create(Registries.ITEM, id);
        TRACKER = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)));
        PayloadTypeRegistry.clientboundPlay().register(ManhuntPayload.TYPE, ManhuntPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ManhuntPayload.TYPE, ManhuntPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ManhuntPayload.TYPE, (packet, context) ->
                context.server().execute(() -> {
                    var runtime = ManhuntRuntime.current();
                    if (runtime != null) runtime.request(context.player(), packet.json());
                }));
        ServerLifecycleEvents.SERVER_STARTING.register(ManhuntRuntime::start);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> ManhuntRespawn.afterRespawn(player, alive));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.joinedPlayers.add(handler.player.getUUID());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> { var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.settleDeaths(); });
        ServerTickEvents.END_SERVER_TICK.register(server -> ManhuntRespawn.tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            var runtime = ManhuntRuntime.current(); if (runtime != null) { runtime.rememberRules(); runtime.save(); }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ManhuntRuntime.stop());
        ServerLifecycleEvents.AFTER_SAVE.register((server, flush, force) -> {
            var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.save();
        });
        // Before Bingo's objective tick: death elimination and the seal clock run first.
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.tick();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            var runtime = ManhuntRuntime.current();
            if (runtime != null && entity instanceof ServerPlayer p) runtime.died(p);
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!ManhuntRuntime.isCompass(player.getItemInHand(hand))) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && ManhuntRuntime.current() != null) ManhuntRuntime.current().useCompass(p);
            return InteractionResult.SUCCESS;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> {
            var root = literal("manhunt").executes(c -> {
                c.getSource().sendSuccess(() -> Component.translatable("bingo_manhunt.command.help"), false);
                return 1;
            });
            root.then(literal("lobby").executes(c -> {
                requireOperator(c.getSource());
                try {
                    var runtime = requireRuntime();
                    runtime.openOptions(c.getSource().getPlayer());
                }
                catch (IllegalStateException e) { throw new SimpleCommandExceptionType(ManhuntText.problem(e)).create(); }
                c.getSource().sendSuccess(() -> Component.translatable("bingo_manhunt.command.lobby"), true); return 1;
            }));
            for (String mode : List.of("enable", "disable"))
                root.then(literal(mode).executes(c -> {
                    requireOperator(c.getSource());
                    try { requireRuntime().setEnabled(mode.equals("enable")); }
                    catch (IllegalStateException e) { throw new SimpleCommandExceptionType(ManhuntText.problem(e)).create(); }
                    c.getSource().sendSuccess(() -> Component.translatable("bingo_manhunt.command." + mode), true);
                    return 1;
                }));
            var join = literal("join");
            var difficulties = literal("difficulty");
            for (String role : List.of("hunter", "prey")) {
                join.then(literal(role).executes(c -> {
                    try { requireRuntime().join(c.getSource().getPlayerOrException(), role); }
                    catch (IllegalStateException e) { throw new SimpleCommandExceptionType(ManhuntText.problem(e)).create(); }
                    return 1;
                }));
                var team = literal(role);
                for (String difficulty : List.of("easy", "medium", "hard", "extreme", "impossible")) {
                    team.then(literal(difficulty).executes(c -> {
                        requireOperator(c.getSource());
                        var runtime = requireRuntime();
                        if (!runtime.enabled() || !BingoBridge.lobby()) throw error("bingo_manhunt.error.difficulty_lobby");
                        runtime.setDifficulty(role, difficulty);
                        c.getSource().sendSuccess(() -> Component.translatable("bingo_manhunt.command.difficulty",
                                Component.translatable(role.equals("hunter") ? "bingo_manhunt.hunters" : "bingo_manhunt.prey"),
                                Component.translatable("bingo.card_difficulty." + difficulty)), true);
                        return 1;
                    }));
                }
                difficulties.then(team);
            }
            root.then(join).then(difficulties).then(ManhuntTestCommands.tree());
            dispatcher.register(root);
        });
    }
    // Bingo host rights depend on the current lobby. 26.4 cannot serialize that predicate into a command tree.
    private static void requireOperator(CommandSourceStack source) throws CommandSyntaxException {
        if (source.getEntity() == null || source.getEntity() instanceof ServerPlayer p && BingoBridge.mayConfigure(p.getUUID())) return;
        throw error("bingo_manhunt.error.operator");
    }
    private static ManhuntRuntime requireRuntime() throws CommandSyntaxException {
        var runtime = ManhuntRuntime.current(); if (runtime == null || !BingoBridge.available()) throw error("bingo_manhunt.error.wait"); return runtime;
    }
    private static CommandSyntaxException error(String text) {
        return new SimpleCommandExceptionType(Component.translatable(text)).create();
    }
}
