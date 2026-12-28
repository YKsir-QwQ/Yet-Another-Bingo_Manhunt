package dev.yksir.bingospectator;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import static dev.yksir.bingospectator.SpectatorMod.mode;

public final class ManhuntSpectating {
    private static final Map<UUID, SpectatorStatePayload> sent = new HashMap<>();
    private static final Set<UUID> assigned = new HashSet<>();
    private ManhuntSpectating() {}

    /** Only called from the optional out-of-play callback, never from a packet or command. */
    public static boolean waiting(MinecraftServer server, ServerPlayer viewer) {
        if (!viewer.isAlive() || server.getPlayerList().getPlayer(viewer.getUUID()) != viewer
                || !ServerPlayNetworking.canSend(viewer, SpectatorStatePayload.TYPE)
                || !SpectatorRoster.waiting(viewer.getUUID())) return false;
        if (viewer.isSpectator()) return true;
        if (!viewer.setGameMode(GameType.SPECTATOR) || !viewer.isSpectator()) return false;
        assigned.add(viewer.getUUID());
        return true;
    }
    public static boolean active(ServerPlayer viewer) {
        return viewer.isAlive() && viewer.isSpectator() && viewer.connection != null
                && viewer.level().getServer().getPlayerList().getPlayer(viewer.getUUID()) == viewer
                && ServerPlayNetworking.canSend(viewer, SpectatorStatePayload.TYPE)
                && SpectatorRoster.current(viewer.level().getServer()).active();
    }
    public static boolean locked(ServerPlayer viewer) { return mode().locked() && active(viewer); }
    private static boolean allowed(ServerPlayer source, Entity target) {
        if (!(target instanceof ServerPlayer player) || source == player || !player.isAlive() || player.isSpectator()) return false;
        var server = source.level().getServer();
        return server.getPlayerList().getPlayer(player.getUUID()) == player
                && SpectatorRoster.current(server).allows(source.getUUID(), player.getUUID());
    }
    static ServerPlayer rotationTarget(ServerPlayer viewer) {
        if (!mode().attachment() || !active(viewer)) return null;
        return viewer.getCamera() instanceof ServerPlayer target && allowed(viewer, target)
                && target.level() == viewer.level() ? target : null;
    }
    /** Validate native attack-to-spectate, commands, the native menu and direct camera updates alike. */
    public static Entity camera(ServerPlayer player, Entity requested) {
        if (!active(player)) return requested;
        if (!mode().attachment()) return player;
        if (allowed(player, requested)) return requested;
        if (!mode().locked()) return player;
        if (allowed(player, player.getCamera())) return player.getCamera();
        return player.level().getServer().getPlayerList().getPlayers().stream()
                .filter(target -> allowed(player, target)).min(Comparator.comparing(ServerPlayer::getUUID))
                .map(target -> (Entity) target).orElse(player);
    }
    public static boolean choose(ServerPlayer viewer, Entity requested) {
        if (!active(viewer)) return false;
        if (requested == viewer && !mode().locked()) {
            viewer.setCamera(viewer);
            return true;
        }
        if (!allowed(viewer, requested)) return false;
        var target = (ServerPlayer) requested;
        if (mode().attachment()) {
            viewer.setCamera(target);
            return viewer.getCamera() == target;
        }
        viewer.setCamera(viewer);
        double radians = Math.toRadians(target.getYRot());
        return viewer.teleportTo(target.level(), target.getX() + Math.sin(radians) * 2.5,
                target.getY() + 1, target.getZ() - Math.cos(radians) * 2.5,
                Set.of(), target.getYRot(), 20, true);
    }

    // The selected player keeps their entity when using a portal, so vanilla setCamera short-circuits.
    private static boolean followDimension(ServerPlayer viewer, Entity desired) {
        if (!(desired instanceof ServerPlayer follow) || follow == viewer || viewer.getCamera() != follow
                || viewer.level() == follow.level()) return false;
        return viewer.teleportTo(follow.level(), follow.getX(), follow.getY(), follow.getZ(),
                Set.of(), follow.getYRot(), follow.getXRot(), false);
    }

    public static void tick(MinecraftServer server) {
        SpectatorRoster.invalidate();
        int now = server.getTickCount();
        Map<UUID, ManhuntCameraPayload> angles = new HashMap<>();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            UUID id = viewer.getUUID();
            if (assigned.contains(id) && !SpectatorRoster.waiting(id)) release(viewer);
            if (!active(viewer)) {
                var previous = sent.remove(id);
                if (previous != null) {
                    if (previous.camera() != null && previous.camera().equals(viewer.getCamera().getUUID()))
                        viewer.setCamera(viewer);
                    if (ServerPlayNetworking.canSend(viewer, SpectatorStatePayload.TYPE))
                        ServerPlayNetworking.send(viewer, new SpectatorStatePayload(false, mode().id, List.of(), null));
                }
                continue;
            }
            Entity desired = camera(viewer, viewer.getCamera());
            if (desired != viewer.getCamera()) viewer.setCamera(desired);
            boolean crossedDimension = followDimension(viewer, desired);
            if (crossedDimension) viewer.level().getChunkSource().move(viewer);
            if (mode().locked() && desired == viewer) {
                viewer.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                if (now % 20 == 0) viewer.sendOverlayMessage(Component.translatable("bingo_spectator.waiting"));
            }
            ServerPlayer target = rotationTarget(viewer);
            UUID cameraId = target == null ? null : target.getUUID();
            var last = sent.get(id);
            if (last == null || !Objects.equals(last.camera(), cameraId) || !last.mode().equals(mode().id) || now % 20 == 0) {
                var targets = server.getPlayerList().getPlayers().stream().filter(other -> allowed(viewer, other))
                        .limit(SpectatorStatePayload.LIMIT)
                        .map(other -> new SpectatorStatePayload.Target(other.getUUID(), other.getScoreboardName())).toList();
                var state = new SpectatorStatePayload(true, mode().id, targets, cameraId);
                ServerPlayNetworking.send(viewer, state);
                sent.put(id, state);
            }
            if (target != null) {
                if (crossedDimension || now % 20 == 0) viewer.connection.send(new ClientboundSetCameraPacket(target));
                if (ServerPlayNetworking.canSend(viewer, ManhuntCameraPayload.TYPE))
                    ServerPlayNetworking.send(viewer, angles.computeIfAbsent(cameraId, key ->
                            new ManhuntCameraPayload(key, Integer.toUnsignedLong(now), target.getYRot(), target.getXRot())));
            }
        }
        ManhuntSpectatorInventory.tick(server);
    }
    /** Revoke only modes this add-on granted. Respect any later game mode chosen by Bingo. */
    static void release(ServerPlayer viewer) {
        if (assigned.remove(viewer.getUUID()) && viewer.isSpectator()) viewer.setGameMode(GameType.ADVENTURE);
    }
    static void forget(ServerPlayer viewer) {
        release(viewer);
        UUID id = viewer.getUUID();
        sent.remove(id);
        ManhuntSpectatorInventory.forget(id);
    }
    static void reset() {
        sent.clear();
        assigned.clear();
        SpectatorRoster.reset();
        ManhuntSpectatorInventory.reset();
    }
}
