package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.SpectatorClient;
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
    private void bingoSpectator$attachedOnly(CallbackInfo ci) {
        if (SpectatorClient.active() && SpectatorClient.mode().locked()) {
            keyPresses = Input.EMPTY; moveVector = Vec2.ZERO;
        }
    }
}
