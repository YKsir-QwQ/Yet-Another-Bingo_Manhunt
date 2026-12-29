package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoPrivacy;
import me.jfenn.bingo.common.team.BingoTeam;
import me.jfenn.bingo.platform.text.IText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.map.CardViewService", remap = false)
public abstract class CardViewPrivacyMixin {
    // Both the Y screen and map display packets take their title from this method.
    @Inject(method = "getMapName", at = @At("HEAD"), cancellable = true)
    private void manhunt$cardName(BingoTeam team, boolean compact, CallbackInfoReturnable<IText> cir) {
        IText label = BingoPrivacy.cardName(team, null);
        if (label != null) cir.setReturnValue(label);
    }
    @Inject(method = "isViewingCard", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideHunterCard(@Coerce Object player, @Coerce Object team, CallbackInfoReturnable<Boolean> cir) {
        if (BingoPrivacy.hideCard(player, team)) cir.setReturnValue(false);
        else if (BingoPrivacy.hunterCanSeePrey(player, team)) cir.setReturnValue(true);
    }
}
