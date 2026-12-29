package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import java.util.Set;
import me.jfenn.bingo.common.card.objective.BingoObjective;
import me.jfenn.bingo.common.config.BingoConfig;
import me.jfenn.bingo.common.data.ScopedData;
import me.jfenn.bingo.common.options.BingoCardOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.card.CardService", remap = false)
public abstract class CardServiceMixin {
    @Shadow @Final private ScopedData data;

    // Includes native Bingo initial cards, shuffles, single-tile rerolls and extra boards.
    @ModifyVariable(method = "generateObjectives", at = @At("HEAD"), argsOnly = true)
    private Set<String> manhunt$excludeDeathGoals(Set<String> excluded, long seed, BingoCardOptions options) {
        return DeathObjectives.exclude(data, DeathObjectives.preyOptions(options), excluded);
    }

    @Inject(method = "replaceEntry(Lme/jfenn/bingo/common/card/BingoCard;IILme/jfenn/bingo/common/card/objective/BingoObjective;)V",
            at = @At("HEAD"), cancellable = true)
    private void manhunt$guardManualGoal(@Coerce Object card, int x, int y, BingoObjective objective, CallbackInfo ci) {
        if (DeathObjectives.blocked(data, BingoBridge.role(card) == dev.yksir.bingomanhunt.core.ManhuntMatch.Role.PREY,
                objective.getId())) ci.cancel();
    }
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
