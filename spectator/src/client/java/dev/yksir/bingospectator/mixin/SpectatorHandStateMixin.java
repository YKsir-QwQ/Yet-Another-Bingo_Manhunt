package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.*;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderState.class)
public abstract class SpectatorHandStateMixin implements SpectatorHandsAccess {
    @Unique private SpectatorPlayerRenderState bingoSpectator$hands;
    @Unique private boolean bingoSpectator$handsVisible;
    public SpectatorPlayerRenderState bingoSpectator$cachedHands() {
        if (bingoSpectator$hands == null) bingoSpectator$hands = new SpectatorPlayerRenderState();
        return bingoSpectator$hands;
    }
    public SpectatorPlayerRenderState bingoSpectator$visibleHands() { return bingoSpectator$handsVisible ? bingoSpectator$hands : null; }
    public void bingoSpectator$handsVisible(boolean visible) { bingoSpectator$handsVisible = visible; }
    @Inject(method = "reset", at = @At("HEAD"))
    private void bingoSpectator$resetHands(CallbackInfo ci) {
        bingoSpectator$handsVisible = false;
        if (bingoSpectator$hands != null) bingoSpectator$hands.reset();
    }
}
