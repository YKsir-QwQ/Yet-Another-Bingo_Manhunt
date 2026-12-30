package dev.yksir.bingomanhunt;

final class MinecraftApi {
    private MinecraftApi() {}
    static final String VISITOR = "visit";
    static net.minecraft.server.permissions.PermissionCheck adminPermission() {
        return net.minecraft.commands.Commands.LEVEL_ADMINS;
    }
}
