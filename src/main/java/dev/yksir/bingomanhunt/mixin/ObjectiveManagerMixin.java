package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.BingoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.card.objective.BingoObjectiveManager", remap = false)
public abstract class ObjectiveManagerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void manhunt$before(@Coerce Object card, CallbackInfo ci) { BingoBridge.beforeObjectives(card); }
    @Inject(method = "tick", at = @At("RETURN"))
    private void manhunt$after(@Coerce Object card, CallbackInfo ci) { BingoBridge.afterObjectives(card); }
}
