package dev.yksir.bingomanhunt;

/** Compile-time names used by Mixin on Bingo 3.0.1. */
public final class BingoVersion {
    private BingoVersion() {}
    static final boolean MODERN = true;
    static net.minecraft.server.permissions.PermissionCheck adminPermission() { return MinecraftApi.adminPermission(); }
    public static final String SCORE_UPDATE = "updateScores$lambda$4";
    public static final String CARD_MODE = "setCardMode";
}
