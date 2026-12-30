package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.SpectatorHands;
import net.minecraft.client.*;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class SpectatorHandExtractionMixin {
    @Shadow @Final private Minecraft minecraft;
    @Inject(method = "extractPlayerState", at = @At("RETURN"))
    private void bingoSpectator$extractHands(Camera camera, DeltaTracker delta, float partialTick, PlayerRenderState state, CallbackInfo ci) {
        SpectatorHands.extract(minecraft, camera, delta, state);
    }
}
