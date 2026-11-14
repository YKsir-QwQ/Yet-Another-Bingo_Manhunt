package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyFeatures;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Both modes use one stable grid of nine text controls. */
@Mixin(targets = "me.jfenn.bingo.common.menu.FeaturesKt", remap = false)
public abstract class LobbyFeaturesMixin {
    @Inject(method = "registerFeatures", at = @At("HEAD"), cancellable = true)
    private static void manhunt$textFeatures(@Coerce Object component, Vector3d origin, @Coerce Object service, CallbackInfo ci) {
        LobbyFeatures.register(component, origin, service); ci.cancel();
    }
}
