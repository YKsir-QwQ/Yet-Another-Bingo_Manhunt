package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.List;
import me.jfenn.bingo.common.text.TextProvider;
import me.jfenn.bingo.generated.StringKey;
import me.jfenn.bingo.platform.text.IText;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.scoreboard.ScoreboardController", remap = false)
public abstract class ManhuntScoreboardMixin {
    @Redirect(method = "_init_$lambda$2", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/text/TextProvider;string(Lme/jfenn/bingo/generated/StringKey;[Ljava/lang/Object;)Lme/jfenn/bingo/platform/text/IText;"))
    private static IText manhunt$modeName(TextProvider text, StringKey key, Object[] args) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && (runtime.enabled() || runtime.data.hardcore) && key == StringKey.ScoreboardMode && args.length > 0) {
            IText mode = (IText) args[0];
            args[0] = NativeLobbyUi.text(ManhuntUiText.scoreboardMode(mode.getValue(),
                    text.string(StringKey.OptionsModeStandard, new Object[0]).getValue(), runtime.data.dizzy, runtime.data.hardcore, runtime.enabled()));
        }
        return text.string(key, args);
    }
    @Inject(method = "getTeamScores", at = @At("HEAD"), cancellable = true)
    private void manhunt$onlyPreyScore(@Coerce Object team, @Coerce Object card, CallbackInfoReturnable<List<?>> cir) {
        if (ManhuntSpawns.active() && team != null && BingoBridge.PREY.equals(BingoBridge.teamId(team)))
            cir.setReturnValue((List<?>) BingoAccess.call(this, "getTeamScore", team));
    }
    @Inject(method = "getLeadingScore", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideLeadingScore(@Coerce Object team, @Coerce Object leader, CallbackInfoReturnable<List<?>> cir) {
        if (ManhuntSpawns.active()) cir.setReturnValue(List.of());
    }
    @Inject(method = "getLeadingName", at = @At("HEAD"), cancellable = true)
    private void manhunt$hideLeadingName(@Coerce Object leader, CallbackInfoReturnable<Object> cir) {
        if (ManhuntSpawns.active()) cir.setReturnValue(null);
    }
}
