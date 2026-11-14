package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.ManhuntCardSelection;
import kotlin.Pair;
import me.jfenn.bingo.common.config.BingoConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.client.common.hud.BingoHudController", remap = false)
public abstract class HunterHudPositionMixin {
    @Shadow @Final private BingoConfig config;
    @Inject(method = "getCardPos", at = @At("HEAD"), cancellable = true)
    private void manhunt$topLeft(CallbackInfoReturnable<Pair<Float, Float>> ci) {
        if (ManhuntCardSelection.active()) ci.setReturnValue(new Pair<>((float) config.getClient().getCardOffsetX(), (float) config.getClient().getCardOffsetY()));
    }
}
