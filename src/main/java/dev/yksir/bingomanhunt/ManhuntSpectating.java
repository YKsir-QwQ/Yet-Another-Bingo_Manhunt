package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class ManhuntSpectating {
    private ManhuntSpectating() {}
    public static boolean locked(ServerPlayer player) {
        var runtime = ManhuntRuntime.current();
        return runtime != null && BingoBridge.phase().equals("PLAYING")
                && player.isAlive() && player.isSpectator() && runtime.eliminated(player.getUUID());
    }
    private static boolean allowed(ServerPlayer source, Entity target) {
        var runtime = ManhuntRuntime.current();
        return target instanceof ServerPlayer player && player != source && player.isAlive() && !player.isSpectator()
                && runtime.server.getPlayerList().getPlayer(player.getUUID()) == player
                && runtime.spectatable(source.getUUID(), player.getUUID());
    }
    public static Entity camera(ServerPlayer player, Entity requested) {
        if (!locked(player)) return requested;
        if (allowed(player, requested)) return requested;
        if (allowed(player, player.getCamera())) return player.getCamera();
        return ManhuntRuntime.current().server.getPlayerList().getPlayers().stream().filter(target -> allowed(player, target))
                .min(Comparator.comparing(ServerPlayer::getUUID)).map(target -> (Entity) target).orElse(player);
    }
    public static void update(ServerPlayer player) {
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
}
