package dev.yksir.bingospectator.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.yksir.bingospectator.client.SpectatorHands;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(GameRenderer.class)
public abstract class SpectatorHandRenderMixin {
    @ModifyVariable(method = "renderItemInHand", at = @At("HEAD"), argsOnly = true)
    private PlayerRenderState bingoSpectator$targetHands(PlayerRenderState original) { return SpectatorHands.select(original); }
    @Redirect(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"))
    private GameType bingoSpectator$allowHandPass(MultiPlayerGameMode mode, CameraRenderState camera, PlayerRenderState player, GpuTextureView target) {
        return SpectatorHands.isHandView(player) ? GameType.SURVIVAL : mode.getPlayerMode();
    }
}
