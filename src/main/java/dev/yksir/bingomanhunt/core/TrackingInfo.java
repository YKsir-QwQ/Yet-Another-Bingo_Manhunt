package dev.yksir.bingomanhunt.core;

public final class TrackingInfo {
    private TrackingInfo() {}
    public static long blocks(double hunterX, double hunterY, double hunterZ, double preyX, double preyY, double preyZ) {
        return Math.round(Math.hypot(Math.hypot(preyX - hunterX, preyZ - hunterZ), preyY - hunterY));
    }
}
