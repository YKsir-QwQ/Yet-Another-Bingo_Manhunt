package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoBridge;
import dev.yksir.bingomanhunt.BingoVersion;
import me.jfenn.bingo.common.card.objective.BingoObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.scoring.ScoredItemCheck", remap = false)
public abstract class ScoredItemCheckMixin {
    @Redirect(method = {"updateScores", BingoVersion.SCORE_UPDATE}, at = @At(value = "INVOKE", desc =
            @Desc(owner = BingoObjective.class, value = "hasTeamAchieved-DNZx0G4", args = String.class, ret = boolean.class)))
    private static boolean manhunt$sealedCannotReplace(@Coerce Object objective, String team) {
        return BingoBridge.unsealedAchievement(objective, team);
    }
    @Inject(method = "<init>", at = @At("RETURN"))
    private void manhunt$attach(CallbackInfo ci) { BingoBridge.attach(this); }
    @Inject(method = "onCardCompleted", at = @At("HEAD"), cancellable = true)
    private void manhunt$noHunterBingo(@Coerce Object team, @Coerce Object card, boolean winner, @Coerce Object stalemate, CallbackInfo ci) {
        if (BingoBridge.factionCardCompleted(team, card, winner, stalemate)) ci.cancel();
    }
    @Inject(method = "postTickCards", at = @At("HEAD"))
    private void manhunt$nextFactionCard(CallbackInfo ci) { BingoBridge.advanceFactionCards(); }
}
