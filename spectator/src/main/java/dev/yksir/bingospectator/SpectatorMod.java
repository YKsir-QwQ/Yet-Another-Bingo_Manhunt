package dev.yksir.bingospectator;

import dev.yksir.bingospectator.core.SpectatorMode;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static net.minecraft.commands.Commands.*;

/** A separate Fabric entry point. No game-mode command or game-rule packet is exposed to clients. */
public final class SpectatorMod implements ModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("bingo_spectator");
    private static SpectatorMode mode = SpectatorMode.NORMAL;
    public static SpectatorMode mode() { return mode; }

    @Override public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(ManhuntCameraPayload.TYPE, ManhuntCameraPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ManhuntSpectatorInventoryPayload.TYPE, ManhuntSpectatorInventoryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SpectatorStatePayload.TYPE, SpectatorStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SpectatorSettingsPayload.TYPE, SpectatorSettingsPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SpectatorSettingsPayload.Request.TYPE, SpectatorSettingsPayload.Request.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SpectatorSettingsPayload.Request.TYPE, (packet, context) ->
                context.server().execute(() -> settingsRequest(context.player(), packet.selection())));
        PayloadTypeRegistry.serverboundPlay().register(ManhuntSpectatorOptionsPayload.TYPE, ManhuntSpectatorOptionsPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SpectatorChoosePayload.TYPE, SpectatorChoosePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ManhuntSpectatorOptionsPayload.TYPE, (packet, context) ->
                ManhuntSpectatorInventory.preference(context.player(), packet.mode()));
        ServerPlayNetworking.registerGlobalReceiver(SpectatorChoosePayload.TYPE, (packet, context) -> {
            var viewer = context.player();
            var target = packet.target() == null ? viewer : context.server().getPlayerList().getPlayer(packet.target());
            if (!ManhuntSpectating.choose(viewer, target))
                viewer.sendOverlayMessage(Component.translatable("bingo_spectator.denied"));
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> mode = readMode(config()));
        ServerTickEvents.END_SERVER_TICK.register(ManhuntSpectating::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ManhuntSpectating.forget(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
                server.getPlayerList().getPlayers().forEach(ManhuntSpectating::release));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ManhuntSpectating.reset();
            mode = SpectatorMode.NORMAL;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> {
            var root = literal("bingospectator").executes(c -> status(c.getSource()));
            root.then(literal("status").executes(c -> status(c.getSource())));
            var modes = literal("mode").requires(hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)));
            for (var option : SpectatorMode.values())
                modes.then(literal(option.id).executes(c -> setMode(c.getSource(), option)));
            root.then(modes);
            root.then(literal("watch").then(argument("player", EntityArgument.player()).executes(c ->
                    choose(c.getSource(), EntityArgument.getPlayer(c, "player")))));
            root.then(literal("leave").executes(c -> choose(c.getSource(), c.getSource().getPlayerOrException())));
            dispatcher.register(root);
        });
    }

    private static int choose(CommandSourceStack source, net.minecraft.server.level.ServerPlayer target)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (ManhuntSpectating.choose(source.getPlayerOrException(), target)) return 1;
        source.sendFailure(Component.translatable("bingo_spectator.denied"));
        return 0;
    }
    private static int status(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("bingo_spectator.mode.status",
                Component.translatable("bingo_spectator.settings." + mode.id)), false);
        return 1;
    }
    private static Path config() { return FabricLoader.getInstance().getConfigDir().resolve("bingo-spectator.properties"); }
    /** Main-menu preferences for the next integrated server. Never write these on behalf of a remote server. */
    public static SpectatorMode localDefault() { return readMode(config()); }
    public static void localDefault(SpectatorMode option) throws IOException { writeMode(config(), option); }
    static SpectatorMode readMode(Path path) {
        if (Files.notExists(path)) return SpectatorMode.NORMAL;
        Properties config = new Properties();
        try (var in = Files.newBufferedReader(path)) {
            config.load(in);
            return SpectatorMode.parse(config.getProperty("mode", SpectatorMode.NORMAL.id));
        } catch (IOException | IllegalArgumentException ex) {
            LOG.warn("Cannot read spectator mode, falling back to normal", ex);
            return SpectatorMode.NORMAL;
        }
    }
    static void writeMode(Path path, SpectatorMode option) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, "mode=" + option.id + "\n");
        try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException e) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
    }
    private static boolean mayEdit(ServerPlayer player) {
        return mayEdit(player.permissions(), player.level().getServer().isSingleplayerOwner(player.nameAndId()));
    }
    static boolean mayEdit(PermissionSet permissions, boolean host) {
        return host || permissions.hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
    static boolean sendSettings(ServerPlayer player, boolean open, boolean failed) {
        if (!ServerPlayNetworking.canSend(player, SpectatorSettingsPayload.TYPE)) return false;
        ServerPlayNetworking.send(player, new SpectatorSettingsPayload(mode, mayEdit(player), open, failed));
        return true;
    }
    private static void settingsRequest(ServerPlayer player, SpectatorMode selection) {
        var server = player.level().getServer();
        if (server.getPlayerList().getPlayer(player.getUUID()) != player
                || !ServerPlayNetworking.canSend(player, SpectatorSettingsPayload.TYPE)) return;
        // Re-check on every write, including when permissions changed while the panel was open.
        if (selection == null || selection == mode || !mayEdit(player)) {
            sendSettings(player, false, false);
        } else if (!applyMode(server, selection)) {
            sendSettings(player, false, true);
        }
    }
    private static boolean applyMode(MinecraftServer server, SpectatorMode option) {
        try { writeMode(config(), option); }
        catch (IOException ex) {
            LOG.error("Cannot save spectator mode", ex);
            return false;
        }
        mode = option;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendSettings(player, false, false);
        return true;
    }
    private static int setMode(CommandSourceStack source, SpectatorMode option) {
        if (!applyMode(source.getServer(), option)) {
            source.sendFailure(Component.translatable("bingo_spectator.mode.error"));
            return 0;
        }
        return status(source);
    }
}
