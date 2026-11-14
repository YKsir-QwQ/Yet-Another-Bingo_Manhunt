package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.ManhuntCardSelection;
import me.jfenn.bingo.client.common.hud.screen.BingoHudScreen;
import me.jfenn.bingo.client.common.state.ClientCard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BingoHudScreen.class, remap = false)
public abstract class BingoCardSelectionMixin {
    @Inject(method = "cardsWidget$lambda$1", at = @At("HEAD"), cancellable = true)
    private static void manhunt$selectWithoutClosing(BingoHudScreen screen, ClientCard card, CallbackInfoReturnable<Boolean> ci) {
        if (ManhuntCardSelection.select(screen, card)) ci.setReturnValue(true);
    }
}
