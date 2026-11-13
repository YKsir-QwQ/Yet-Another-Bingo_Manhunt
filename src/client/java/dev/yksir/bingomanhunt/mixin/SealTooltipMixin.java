package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.client.ManhuntCards;
import java.util.List;
import me.jfenn.bingo.client.platform.renderer.IDrawService;
import me.jfenn.bingo.client.common.state.ClientCard;
import me.jfenn.bingo.common.map.CardTile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(targets = "me.jfenn.bingo.client.common.hud.card.ClientCardRenderer", remap = false)
public abstract class SealTooltipMixin {
    @ModifyVariable(method = "drawTooltip", at = @At("STORE"), name = "tooltip")
    private List<?> manhunt$time(List<?> tooltip, IDrawService service, ClientCard card, CardTile tile, int mouseX, int mouseY, int z) {
        return ManhuntCards.tooltip(tooltip, card, tile);
    }
}
