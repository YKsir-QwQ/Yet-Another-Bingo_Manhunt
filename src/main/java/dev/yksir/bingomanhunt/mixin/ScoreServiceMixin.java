package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets = "me.jfenn.bingo.common.scoring.ScoreService", remap = false)
public abstract class ScoreServiceMixin {
    @Inject(method = "isStalemate", at = @At("HEAD"), cancellable = true)
    private void manhunt$noStalemate(@Coerce Object state, @Coerce Object card, CallbackInfoReturnable<Object> cir) {
        var runtime = ManhuntRuntime.current(); if (runtime != null && runtime.enabled()) cir.setReturnValue(null);
    }
}
