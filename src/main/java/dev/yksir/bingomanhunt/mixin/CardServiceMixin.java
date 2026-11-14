package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.common.config.BingoConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.card.CardService", remap = false)
public abstract class CardServiceMixin {
    @Redirect(method = "generateObjectives", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/config/BingoConfig;getExcludeSpawnKitItemsFromCards()Z"))
    private boolean manhunt$keepStartingItemGoals(BingoConfig config) {
        return ManhuntRuntime.current() == null && config.getExcludeSpawnKitItemsFromCards();
    }
    @Inject(method = "shuffleCard", at = @At("HEAD"), cancellable = true)
    private void manhunt$rerollBoth(@Coerce Object card, java.util.Set<?> excluded, CallbackInfo ci) {
        if (BingoBridge.rerollFromLobby()) ci.cancel();
    }
    @Inject(method = "createInitialCards", at = @At("RETURN"))
    private void manhunt$reset(CallbackInfo ci) { BingoBridge.cardsReset(); }
}
