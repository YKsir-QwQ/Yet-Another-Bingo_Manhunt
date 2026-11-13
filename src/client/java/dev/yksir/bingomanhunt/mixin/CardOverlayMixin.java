package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoAccess;
import dev.yksir.bingomanhunt.client.ManhuntCards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Paint after the original green/progress background, before drawing the task icon. */
@Mixin(targets = "me.jfenn.bingo.client.common.hud.card.ClientCardBufferRenderer", remap = false)
public abstract class CardOverlayMixin {
    @Redirect(method = "drawCard", at = @At(value = "INVOKE", target = "Lme/jfenn/bingo/client/common/hud/card/CardTileRenderer;renderTile(Lme/jfenn/bingo/client/platform/renderer/IDrawService;Lme/jfenn/bingo/common/map/CardTile;II)V"))
    private void manhunt$background(@Coerce Object renderer, @Coerce Object service, @Coerce Object tile, int x, int y,
                                    @Coerce Object originalService, @Coerce Object card) {
        ManhuntCards.background(service, card, tile, x, y);
        BingoAccess.call(renderer, "renderTile", service, tile, x, y);
    }
}
