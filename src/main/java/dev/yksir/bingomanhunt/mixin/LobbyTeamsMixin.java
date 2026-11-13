package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.LobbyRolePanels;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.menu.TeamsKt", remap = false)
public abstract class LobbyTeamsMixin {
    @Inject(method = "registerTeams", at = @At("HEAD"))
    private static void manhunt$begin(@Coerce Object component, Vector3d origin, @Coerce Object service, @Coerce Object server, @Coerce Object options, CallbackInfo ci) { LobbyRolePanels.begin(component); }
    @Inject(method = "registerTeams", at = @At("RETURN"))
    private static void manhunt$finish(@Coerce Object component, Vector3d origin, @Coerce Object service, @Coerce Object server, @Coerce Object options, CallbackInfo ci) { LobbyRolePanels.finish(component, origin, true); }
}
