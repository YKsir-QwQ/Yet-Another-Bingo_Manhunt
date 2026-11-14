package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;

public final class ManhuntSpectating {
    private ManhuntSpectating() {}
    public static boolean locked(ServerPlayer player) {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.data.attachSpectating && BingoBridge.phase().equals("PLAYING")
                && player.isAlive() && player.isSpectator() && runtime.eliminated(player.getUUID());
    }
    private static boolean allowed(ServerPlayer source, Entity target) {
        var runtime = ManhuntRuntime.current();
        return target instanceof ServerPlayer player && player != source && player.isAlive() && !player.isSpectator()
                && runtime.server.getPlayerList().getPlayer(player.getUUID()) == player
                && runtime.spectatable(source.getUUID(), player.getUUID());
    }
    public static ServerPlayer rotationTarget(ServerPlayer viewer) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.data.attachSpectating || !BingoBridge.phase().equals("PLAYING") || !viewer.isSpectator()) return null;
        return viewer.getCamera() instanceof ServerPlayer target && allowed(viewer, target) && target.level() == viewer.level() ? target : null;
    }
    public static void sendRotations(MinecraftServer server) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.data.attachSpectating || !BingoBridge.phase().equals("PLAYING")) return;
        Map<UUID, ManhuntCameraPayload> poses = new HashMap<>();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            ServerPlayer target = rotationTarget(viewer);
            if (target != null && ServerPlayNetworking.canSend(viewer, ManhuntCameraPayload.TYPE))
                ServerPlayNetworking.send(viewer, poses.computeIfAbsent(target.getUUID(), id -> new ManhuntCameraPayload(id,
                        Integer.toUnsignedLong(server.getTickCount()), target.getYRot(), target.getXRot())));
        }
    }
    public static Entity camera(ServerPlayer player, Entity requested) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !BingoBridge.phase().equals("PLAYING") || !player.isSpectator()) return requested;
        if (!runtime.data.attachSpectating) return player;
        if (!locked(player)) return requested == player || allowed(player, requested) ? requested : player;
        if (allowed(player, requested)) return requested;
        if (allowed(player, player.getCamera())) return player.getCamera();
        return ManhuntRuntime.current().server.getPlayerList().getPlayers().stream().filter(target -> allowed(player, target))
                .min(Comparator.comparing(ServerPlayer::getUUID)).map(target -> (Entity) target).orElse(player);
    }
    public static void update(ServerPlayer player) {
        if (!ManhuntRuntime.current().data.attachSpectating) {
            if (player.getCamera() != player) player.setCamera(player);
            return;
        }
        if (!locked(player)) return;
        Entity target = camera(player, player.getCamera());
        if (target instanceof ServerPlayer other && other.level() != player.level())
            player.teleportTo(other.level(), other.getX(), other.getY(), other.getZ(), Set.of(), other.getYRot(), other.getXRot(), false);
        if (target != player.getCamera()) player.setCamera(target);
        if (target == player) {
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            if (ManhuntRuntime.current().server.getTickCount() % 20 == 0)
                player.sendOverlayMessage(Component.translatable("bingo_manhunt.spectate.waiting"));
        }
    }
    public static boolean choose(ServerPlayer player, Entity requested) {
        if (!player.isSpectator() || !allowed(player, requested)) return false;
        var target = (ServerPlayer) requested;
        if (ManhuntRuntime.current().data.attachSpectating) player.setCamera(target);
        else {
            player.setCamera(player);
            // Start outside the player's model. The spectator remains free to fly and rotate afterwards.
            double radians = Math.toRadians(target.getYRot());
            return player.teleportTo(target.level(), target.getX() + Math.sin(radians) * 2.5,
                    target.getY() + 1, target.getZ() - Math.cos(radians) * 2.5,
                    Set.of(), target.getYRot(), 20, true);
        }
        return true;
    }
}
