package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.card.CardService", remap = false)
public abstract class CardServiceMixin {
    @Inject(method = "shuffleCard", at = @At("HEAD"), cancellable = true)
    private void manhunt$rerollBoth(@Coerce Object card, java.util.Set<?> excluded, CallbackInfo ci) {
        if (BingoBridge.rerollFromLobby()) ci.cancel();
    }
    @Inject(method = "createInitialCards", at = @At("RETURN"))
    private void manhunt$reset(CallbackInfo ci) { BingoBridge.cardsReset(); }
}
