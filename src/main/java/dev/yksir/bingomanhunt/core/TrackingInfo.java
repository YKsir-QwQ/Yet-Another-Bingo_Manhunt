package dev.yksir.bingomanhunt.core;

public final class TrackingInfo {
    private TrackingInfo() {}
    public static long blocks(double hunterX, double hunterY, double hunterZ, double preyX, double preyY, double preyZ) {
        return Math.round(Math.hypot(Math.hypot(preyX - hunterX, preyZ - hunterZ), preyY - hunterY));
    }
    public static String describe(String target, boolean online, boolean sameDimension, long blocks) {
        return describe(target, online, sameDimension, blocks, 0);
    }
    public static String describe(String target, boolean online, boolean sameDimension, long blocks, int heightDifference) {
        if (target == null) return "右键指南针选择猎物";
        if (!online) return target + " · 目标离线";
        if (!sameDimension) return target + " · 不同维度";
        return "猎物 " + target + " · " + blocks + " 方块" + (heightDifference > 0 ? " ↑" : heightDifference < 0 ? " ↓" : "");
    }
}
