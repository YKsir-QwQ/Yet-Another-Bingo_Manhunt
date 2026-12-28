package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.SpectatorCameraSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ClientPacketListener.class)
public abstract class SpectatorCameraPacketMixin {
    @Redirect(method = "handleSetCamera", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setCameraEntity(Lnet/minecraft/world/entity/Entity;)V"))
    private void bingoSpectator$keepAttachedCamera(Minecraft client, Entity target) {
        if (!SpectatorCameraSync.duplicateCamera(client, target)) {
            if (client.getCameraEntity() != target) SpectatorCameraSync.nativeCameraChanged();
            client.setCameraEntity(target);
        }
    }
}
