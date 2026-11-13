package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoPrivacy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.scoring.GameMessageService", remap = false)
public abstract class GameMessagePrivacyMixin {
    @Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideNotification(@Coerce Object player, @Coerce Object message, CallbackInfoReturnable<Boolean> cir) {
        if (BingoPrivacy.hideMessage(player, message)) cir.setReturnValue(false);
    }
    @Inject(method = "createMessagePacket", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideHistory(@Coerce Object player, @Coerce Object message, CallbackInfoReturnable<Object> cir) {
        if (BingoPrivacy.hideMessage(player, message)) cir.setReturnValue(null);
    }
}
