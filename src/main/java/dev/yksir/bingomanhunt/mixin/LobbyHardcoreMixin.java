package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyFeatures;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.menu.SpawnDistanceKt", remap = false)
public abstract class LobbyHardcoreMixin {
    @Inject(method = "registerSpawnDistance", at = @At("RETURN"))
    private static void manhunt$hardcore(@Coerce Object component, Vector3d origin, double width, @Coerce Object options, CallbackInfo ci) {
        LobbyFeatures.extras(component, origin, width);
    }
}
