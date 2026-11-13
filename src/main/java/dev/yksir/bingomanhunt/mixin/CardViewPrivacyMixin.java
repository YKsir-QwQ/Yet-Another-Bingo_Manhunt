package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoPrivacy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.map.CardViewService", remap = false)
public abstract class CardViewPrivacyMixin {
    @Inject(method = "isViewingCard", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideHunterCard(@Coerce Object player, @Coerce Object team, CallbackInfoReturnable<Boolean> cir) {
        if (BingoPrivacy.hideCard(player, team)) cir.setReturnValue(false);
        else if (BingoPrivacy.hunterCanSeePrey(player, team)) cir.setReturnValue(true);
    }
}
