package dev.yksir.bingomanhunt;

final class MinecraftApi {
    private MinecraftApi() {}
    static final String VISITOR = "visitUnbounded";
    static net.minecraft.server.permissions.PermissionCheck adminPermission() {
        return net.minecraft.commands.CommandPermissionLevels.LEVEL_ADMINS;
    }
}
