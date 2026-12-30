package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.TrackingInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ManhuntTracking {
    private ManhuntTracking() {}
    public static Component text(ServerPlayer hunter) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.hunter(hunter)) return Component.empty();
        var id = runtime.match.target(hunter.getUUID());
        if (id == null) return Component.translatable("bingo_manhunt.track.select");
        ServerPlayer prey = runtime.server.getPlayerList().getPlayer(id);
        if (prey == null) return Component.translatable("bingo_manhunt.track.offline",
                Component.translatable("bingo_manhunt.track.target"));
        return describe(prey.getScoreboardName(), prey.level().dimension().equals(hunter.level().dimension()),
                TrackingInfo.blocks(hunter.getX(), hunter.getY(), hunter.getZ(), prey.getX(), prey.getY(), prey.getZ()),
                prey.getBlockY() - hunter.getBlockY());
    }

    static Component describe(String target, boolean sameDimension, long blocks, int heightDifference) {
        if (!sameDimension) return Component.translatable("bingo_manhunt.track.dimension", target);
        var distance = Component.translatable("bingo_manhunt.track.distance", target, blocks);
        if (heightDifference == 0) return distance;
        return distance.append(heightDifference > 0 ? " ↑" : " ↓");
    }

    public static Component append(Component original, ServerPlayer player) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.hunter(player)) return original;
        var tracking = text(player).copy().withColor(0xffd966);
        if (original == null) return tracking;
        return original.copy().append(Component.literal("  |  ").withColor(0xffd966)).append(tracking);
    }
}
