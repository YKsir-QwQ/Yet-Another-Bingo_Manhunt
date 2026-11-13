package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.client.ManhuntCards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.client.common.hud.card.ClientCardManager", remap = false)
public abstract class SealRefreshMixin {
    @Inject(method = "updateCards", at = @At("HEAD"))
    private void manhunt$refresh(CallbackInfo ci) { ManhuntCards.refresh(this); }
}
