package dev.yksir.bingomanhunt.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yksir.bingomanhunt.BingoPrivacy;
import me.jfenn.bingo.common.team.BingoTeam;
import me.jfenn.bingo.platform.text.IText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve Bingo's localized map title, styling and result text around the faction name. */
@Mixin(targets = "me.jfenn.bingo.common.map.MapItemService", remap = false)
public abstract class MapItemNameMixin {
    @ModifyExpressionValue(method = "createMapItem", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/team/BingoTeam;getSimpleName()Lme/jfenn/bingo/platform/text/IText;"))
    private IText manhunt$mapTeam(IText original, BingoTeam team) {
        return BingoPrivacy.cardName(team, original);
    }

    @ModifyExpressionValue(method = "createMementoMapItem", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/team/BingoTeam;getName$default(Lme/jfenn/bingo/common/team/BingoTeam;Lme/jfenn/bingo/common/text/TextProvider;ZZZLme/jfenn/bingo/generated/StringKey;ILjava/lang/Object;)Lme/jfenn/bingo/platform/text/IText;"))
    private IText manhunt$mementoTeam(IText original, BingoTeam team) {
        return BingoPrivacy.cardName(team, original);
    }
}
