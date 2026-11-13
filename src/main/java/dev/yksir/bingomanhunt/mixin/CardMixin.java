package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets = "me.jfenn.bingo.common.card.BingoCard", remap = false)
public abstract class CardMixin {
    @Inject(method = "getTeamScore", at = @At("HEAD"), cancellable = true)
    private void manhunt$score(@Coerce Object team, CallbackInfoReturnable<Object> cir) {
        Object score = BingoBridge.score(this, team); if (score != null) cir.setReturnValue(score);
    }
}
