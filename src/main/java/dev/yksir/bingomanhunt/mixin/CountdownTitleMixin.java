package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.ManhuntOpeningText;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.text.IText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.common.timer.CountdownService", remap = false)
public abstract class CountdownTitleMixin {
    @Redirect(method = "sendCountdownPacket(Lme/jfenn/bingo/platform/IPlayerHandle;Lme/jfenn/bingo/common/timer/CountdownPacket;)V",
            at = @At(value = "INVOKE", ordinal = 1, target =
                    "Lme/jfenn/bingo/platform/IPlayerHandle;sendTitle(Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/platform/text/IText;)V"))
    private void manhunt$startedTitle(IPlayerHandle player, IText title, IText subtitle) {
        ManhuntOpeningText.send(player, title, subtitle);
    }
}
