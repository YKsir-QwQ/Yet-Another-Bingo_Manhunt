package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.options.OptionsService", remap = false)
public abstract class GoalOptionsMixin {
    @Inject(method = {"setEndWhen", "setStalemateBehaviorInternal"}, at = @At("HEAD"), cancellable = true)
    private void manhunt$fixedEndRules(@Coerce Object value, CallbackInfo ci) {
        if (ManhuntSpawns.active()) ci.cancel();
    }
    @Inject(method = "setSpawnDistance", at = @At("HEAD"), cancellable = true)
    private void manhunt$fixedDistance(int value, CallbackInfo ci) {
        if (ManhuntSpawns.active()) ci.cancel();
    }
    @Inject(method = "setGoal", at = @At("RETURN"))
    private void manhunt$sharedGoal(@Coerce Object card, @Coerce Object goal, CallbackInfo ci) {
        BingoBridge.syncGoal(card);
        var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.rememberRules();
    }
    @Inject(method = {"setWinConditionInternal", BingoVersion.CARD_MODE, "toggleKeepInventory", "togglePreviewCard",
            "toggleElytra", "toggleNightVision", "togglePvp", "toggleUnlockRecipes", "setTimeLimit", "setCardFilter"}, at = @At("RETURN"))
    private void manhunt$remember(CallbackInfo ci) {
        var runtime = ManhuntRuntime.current(); if (runtime != null) runtime.rememberRules();
    }
}
