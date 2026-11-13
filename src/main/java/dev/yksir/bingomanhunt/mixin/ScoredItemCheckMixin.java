package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.scoring.ScoredItemCheck", remap = false)
public abstract class ScoredItemCheckMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void manhunt$attach(CallbackInfo ci) { BingoBridge.attach(this); }
    @Inject(method = "onCardCompleted", at = @At("HEAD"), cancellable = true)
    private void manhunt$noHunterBingo(@Coerce Object team, @Coerce Object card, boolean winner, @Coerce Object stalemate, CallbackInfo ci) {
        if (BingoBridge.blockHunterBingo(team)) ci.cancel();
    }
}
