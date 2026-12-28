package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.SpectatorCameraSync;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class SpectatorRotationMixin {
    @Shadow private Entity entity;
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    // Before Camera.update builds its frustum and render state, so culling and the view agree.
    @Inject(method = "alignWithEntity", at = @At("RETURN"))
    private void bingoSpectator$directAngles(float partialTick, CallbackInfo ci) {
        if (detached) return;
        var rotation = SpectatorCameraSync.rotation(entity, System.nanoTime());
        if (rotation != null) setRotation(rotation.yaw(), rotation.pitch());
    }
}
