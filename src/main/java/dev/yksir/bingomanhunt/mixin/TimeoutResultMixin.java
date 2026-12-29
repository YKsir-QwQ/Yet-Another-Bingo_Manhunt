package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.common.game.GameEndReason;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.game.GameOverService", remap = false)
public abstract class TimeoutResultMixin {
    @Redirect(method = "getGameInfo", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/game/GameEndReason;isForfeit()Z"))
    private boolean manhunt$timeoutHasWinner(GameEndReason reason) {
        return reason.isForfeit() && !(reason.getClass().getSimpleName().equals("Timer") && (BingoBridge.hunterTimeout() || BingoBridge.hardcoreTimerWinner()));
    }
    @Inject(method = "getMessage", at = @At("HEAD"), cancellable = true)
    private void manhunt$timeoutMessage(@Coerce Object info, CallbackInfoReturnable<Object> cir) {
        if (BingoBridge.hardcoreAllOut()) { cir.setReturnValue(NativeLobbyUi.text(BingoBridge.hardcoreAllOutMessage())); return; }
        Object reason = BingoAccess.call(info, "getReason");
        Component elimination = BingoBridge.hunterEliminationMessage(reason);
        if (elimination != null) { cir.setReturnValue(NativeLobbyUi.text(elimination)); return; }
        if (reason == null || !reason.getClass().getSimpleName().equals("Timer")) return;
        if (BingoBridge.hardcoreTimerWinner()) {
            Object winner = BingoBridge.teams().stream().filter(team -> (boolean) BingoAccess.call(team, "isFinished")).findFirst().orElse(null);
            if (winner != null) cir.setReturnValue(NativeLobbyUi.text(Component.translatable("bingo_manhunt.hardcore.timeout_win", BingoBridge.teamName(winner))));
            return;
        }
        if (BingoBridge.hunterTimeout())
            cir.setReturnValue(NativeLobbyUi.text(Component.translatable("bingo_manhunt.timeout_win")));
    }
}
