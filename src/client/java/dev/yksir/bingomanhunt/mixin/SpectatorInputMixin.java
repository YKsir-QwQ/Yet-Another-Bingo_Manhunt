package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.ManhuntClient;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class SpectatorInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("RETURN"))
    private void manhunt$attachedOnly(CallbackInfo ci) {
        var view = ManhuntClient.view;
        if (view != null && view.enabled() && "PLAYING".equals(view.phase()) && "eliminated".equals(view.role())) {
            keyPresses = Input.EMPTY; moveVector = Vec2.ZERO;
        }
    }
}
