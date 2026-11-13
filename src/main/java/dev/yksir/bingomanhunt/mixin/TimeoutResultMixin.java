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
        return reason.isForfeit() && !(reason.getClass().getSimpleName().equals("Timer") && BingoBridge.hunterTimeout());
    }
    @Inject(method = "getMessage", at = @At("HEAD"), cancellable = true)
    private void manhunt$timeoutMessage(@Coerce Object info, CallbackInfoReturnable<Object> cir) {
        if (BingoBridge.hunterTimeout() && BingoAccess.call(info, "getReason").getClass().getSimpleName().equals("Timer"))
            cir.setReturnValue(NativeLobbyUi.text(Component.translatable("bingo_manhunt.timeout_win")));
    }
}
