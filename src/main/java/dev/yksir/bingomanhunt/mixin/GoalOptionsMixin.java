package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import kotlin.reflect.KMutableProperty1;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.options.OptionsService", remap = false)
public abstract class GoalOptionsMixin {
    // Both the native mode command and the regular lobby can reach OptionsService.
    // Bingo 3 receives a replacement options object, Bingo 2 receives a Kotlin property.
    @Group(name = "manhunt$lockout", min = 1, max = 1)
    @Inject(method = "setCardMode", at = @At("HEAD"), cancellable = true, require = 0)
    private void manhunt$blockLockout(@Coerce Object card, @Coerce Object options, CallbackInfo ci) {
        if (ManhuntSpawns.active() && (boolean) BingoAccess.call(options, "isLockoutMode")) ci.cancel();
    }
    @Group(name = "manhunt$lockout", min = 1, max = 1)
    @Inject(method = "toggleCardMode", at = @At("HEAD"), cancellable = true, require = 0)
    private void manhunt$blockLegacyLockout(@Coerce Object card, KMutableProperty1<?, ?> property, Boolean value, CallbackInfo ci) {
        if (ManhuntSpawns.active() && "isLockoutMode".equals(property.getName()) && !Boolean.FALSE.equals(value)) ci.cancel();
    }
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
