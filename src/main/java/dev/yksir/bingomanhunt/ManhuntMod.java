package dev.yksir.bingomanhunt;

import com.mojang.brigadier.arguments.StringArgumentType;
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
        PayloadTypeRegistry.clientboundPlay().register(ManhuntCameraPayload.TYPE, ManhuntCameraPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ManhuntSpectatorInventoryPayload.TYPE, ManhuntSpectatorInventoryPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ManhuntSpectatorOptionsPayload.TYPE, ManhuntSpectatorOptionsPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ManhuntSpectatorOptionsPayload.TYPE, (packet, context) ->
                context.server().execute(() -> ManhuntSpectatorInventory.preference(context.player(), packet.mode())));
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
        ServerTickEvents.END_SERVER_TICK.register(ManhuntSpectating::sendRotations);
        ServerTickEvents.END_SERVER_TICK.register(ManhuntSpectatorInventory::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ManhuntSpectatorInventory.forget(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ManhuntSpectatorInventory.reset());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            ManhuntVoiceChat.end();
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
                c.getSource().sendSuccess(() -> Component.literal("/manhunt lobby | join hunter/prey | difficulty hunter/prey easy/medium/hard/extreme/impossible；在原 Bingo 大厅准备并开始"), false);
                return 1;
            });
            root.then(literal("lobby").requires(ManhuntMod::operator).executes(c -> {
                try {
                    var runtime = requireRuntime();
                    runtime.openOptions(c.getSource().getPlayer());
                }
                catch (IllegalStateException e) { throw error(e.getMessage()); }
                c.getSource().sendSuccess(() -> Component.literal("已打开原大厅中的猎人游戏选项卡"), true); return 1;
            }));
            for (String mode : List.of("enable", "disable"))
                root.then(literal(mode).requires(ManhuntMod::operator).executes(c -> {
                    try { requireRuntime().setEnabled(mode.equals("enable")); }
                    catch (IllegalStateException e) { throw error(e.getMessage()); }
                    c.getSource().sendSuccess(() -> Component.literal(mode.equals("enable") ? "已启用猎人游戏" : "已关闭猎人游戏，恢复普通 Bingo 设置"), true);
                    return 1;
                }));
            root.then(literal("join").then(argument("role", StringArgumentType.word())
                    .suggests((c, b) -> { b.suggest("hunter"); b.suggest("prey"); return b.buildFuture(); })
                    .executes(c -> {
                        String role = StringArgumentType.getString(c, "role");
                        if (!List.of("hunter", "prey").contains(role)) throw error("阵营只能是 hunter 或 prey");
                        try { requireRuntime().join(c.getSource().getPlayerOrException(), role); }
                        catch (IllegalStateException e) { throw error(e.getMessage()); }
                        return 1;
                    })));
            root.then(literal("difficulty").requires(ManhuntMod::operator)
                    .then(argument("role", StringArgumentType.word()).then(argument("difficulty", StringArgumentType.word())
                            .suggests((c, b) -> { for (String d : List.of("easy", "medium", "hard", "extreme", "impossible")) b.suggest(d); return b.buildFuture(); })
                            .executes(c -> {
                                var runtime = requireRuntime();
                                if (!runtime.enabled() || !BingoBridge.lobby()) throw error("请先在原大厅启用猎人模式，且只能在赛前修改难度");
                                String role = StringArgumentType.getString(c, "role"), difficulty = StringArgumentType.getString(c, "difficulty");
                                if (!List.of("hunter", "prey").contains(role) || !List.of("easy", "medium", "hard", "extreme", "impossible").contains(difficulty)) throw error("无效的阵营或难度");
                                runtime.setDifficulty(role, difficulty);
                                c.getSource().sendSuccess(() -> Component.literal("已重新生成双方卡片，" + role + " 难度：" + difficulty), true); return 1;
                            }))));
            dispatcher.register(root);
        });
    }
    private static boolean operator(CommandSourceStack source) {
        return source.getEntity() == null || source.getEntity() instanceof ServerPlayer p && BingoBridge.mayConfigure(p.getUUID());
    }
    private static ManhuntRuntime requireRuntime() throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var runtime = ManhuntRuntime.current(); if (runtime == null || !BingoBridge.available()) throw error("Bingo 尚未初始化"); return runtime;
    }
    private static com.mojang.brigadier.exceptions.CommandSyntaxException error(String text) {
        return new SimpleCommandExceptionType(Component.literal(text)).create();
    }
}
