package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.ManhuntSpectating;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerPlayer.class)
public abstract class SpectatorCameraMixin {
    @ModifyVariable(method = "setCamera", at = @At("HEAD"), argsOnly = true)
    private Entity manhunt$aliveCamera(Entity target) { return ManhuntSpectating.camera((ServerPlayer) (Object) this, target); }
}
