package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.state.BingoState", remap = false)
public abstract class RuleMemoryMixin {
    @Inject(method = "reset", at = @At("RETURN"))
    private void manhunt$restoreRules(CallbackInfo ci) { BingoBridge.restoreRulesAfterReset(); }
}
