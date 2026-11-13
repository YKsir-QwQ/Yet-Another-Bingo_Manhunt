package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.TrackingInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ManhuntTracking {
    private ManhuntTracking() {}
    public static String text(ServerPlayer hunter) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.hunter(hunter)) return "";
        var id = runtime.match.target(hunter.getUUID());
        if (id == null) return TrackingInfo.describe(null, false, false, 0);
        ServerPlayer prey = runtime.server.getPlayerList().getPlayer(id);
        String name = prey == null ? "所选猎物" : prey.getScoreboardName();
        return TrackingInfo.describe(name, prey != null, prey != null && prey.level().dimension().equals(hunter.level().dimension()),
                prey == null ? 0 : TrackingInfo.blocks(hunter.getX(), hunter.getY(), hunter.getZ(), prey.getX(), prey.getY(), prey.getZ()),
                prey == null ? 0 : prey.getBlockY() - hunter.getBlockY());
    }
    public static Component append(Component original, ServerPlayer player) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.hunter(player)) return original;
        String tracking = text(player);
        if (tracking.isEmpty()) return original;
        if (original == null) return Component.literal(tracking).withColor(0xffd966);
        return original.copy().append(Component.literal("  |  " + tracking).withColor(0xffd966));
    }
}
