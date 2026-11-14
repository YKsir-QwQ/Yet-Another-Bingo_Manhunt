package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.*;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderState.class)
public abstract class SpectatorHandStateMixin implements SpectatorHandsAccess {
    @Unique private SpectatorPlayerRenderState manhunt$hands;
    @Unique private boolean manhunt$handsVisible;
    public SpectatorPlayerRenderState manhunt$cachedHands() {
        if (manhunt$hands == null) manhunt$hands = new SpectatorPlayerRenderState();
        return manhunt$hands;
    }
    public SpectatorPlayerRenderState manhunt$visibleHands() { return manhunt$handsVisible ? manhunt$hands : null; }
    public void manhunt$handsVisible(boolean visible) { manhunt$handsVisible = visible; }
    @Inject(method = "reset", at = @At("HEAD"))
    private void manhunt$resetHands(CallbackInfo ci) {
        manhunt$handsVisible = false;
        if (manhunt$hands != null) manhunt$hands.reset();
    }
}
