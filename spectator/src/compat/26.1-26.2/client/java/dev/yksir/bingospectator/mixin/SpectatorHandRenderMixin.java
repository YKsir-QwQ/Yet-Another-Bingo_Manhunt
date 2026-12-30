package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.SpectatorHands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(GameRenderer.class)
public abstract class SpectatorHandRenderMixin {
    @Shadow @Final private Minecraft minecraft;

    @Redirect(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPlayerMode()Lnet/minecraft/world/level/GameType;"))
    private GameType bingoSpectator$allowHandPass(MultiPlayerGameMode mode) {
        return SpectatorHands.target(minecraft) == null ? mode.getPlayerMode() : GameType.SURVIVAL;
    }
}
