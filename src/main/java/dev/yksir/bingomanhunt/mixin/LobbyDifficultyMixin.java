package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.LobbyRolePanels;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.menu.CardDifficultyKt", remap = false)
public abstract class LobbyDifficultyMixin {
    @Inject(method = "registerCardDifficulty", at = @At("HEAD"))
    private static void manhunt$begin(@Coerce Object component, Vector3d origin, @Coerce Object config, @Coerce Object state, @Coerce Object service, CallbackInfo ci) { LobbyRolePanels.begin(component); }
    @Inject(method = "registerCardDifficulty", at = @At("RETURN"))
    private static void manhunt$finish(@Coerce Object component, Vector3d origin, @Coerce Object config, @Coerce Object state, @Coerce Object service, CallbackInfo ci) { LobbyRolePanels.finish(component, origin, false); }
}
