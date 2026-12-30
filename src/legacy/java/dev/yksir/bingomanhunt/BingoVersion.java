package dev.yksir.bingomanhunt;

/** Bingo 2.x and Minecraft 26.3 bindings. */
public final class BingoVersion {
    private BingoVersion() {}
    static final boolean MODERN = false;
    static net.minecraft.server.permissions.PermissionCheck adminPermission() {
        return net.minecraft.commands.Commands.LEVEL_ADMINS;
    }
    public static final String SCORE_UPDATE = "updateScores$lambda$5";
    public static final String CARD_MODE = "toggleCardMode";
}
