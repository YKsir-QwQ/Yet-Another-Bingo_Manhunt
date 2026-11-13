package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.client.ManhuntClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.client.common.hud.card.ClientCardBufferRenderer", remap = false)
public abstract class CardOverlayMixin {
    @Inject(method = "drawCard", at = @At("RETURN"))
    private void manhunt$seals(@Coerce Object service, @Coerce Object card, CallbackInfo ci) { ManhuntClient.seals(service, card); }
}
