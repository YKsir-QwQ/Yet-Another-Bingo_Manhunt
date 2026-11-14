package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import kotlin.sequences.Sequence;
import me.jfenn.bingo.common.utils.InventoryVisitorKt;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.item.IItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.card.objective.ItemObjectiveManager", remap = false)
public abstract class ItemObjectiveExclusionsMixin {
    @Inject(method = "list", at = @At("RETURN"), cancellable = true)
    private void manhunt$trackerIsNotAGoal(CallbackInfoReturnable<Iterable<String>> cir) {
        cir.setReturnValue(BingoStarterItems.availableObjectives(cir.getReturnValue()));
    }
    @Inject(method = "find", at = @At("HEAD"), cancellable = true)
    private void manhunt$neverScoreTracker(String id, @Coerce Object state, CallbackInfoReturnable<Object> cir) {
        if (BingoStarterItems.trackerObjective(id)) cir.setReturnValue(null);
    }
    @Redirect(method = "listExcludedIds$lambda$0", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/utils/InventoryVisitorKt;allHeldStacks(Lme/jfenn/bingo/platform/IPlayerHandle;)Lkotlin/sequences/Sequence;"))
    private static Sequence<IItemStack> manhunt$independentStacks(IPlayerHandle player) {
        var stacks = InventoryVisitorKt.allHeldStacks(player);
        return ManhuntRuntime.current() == null ? stacks : BingoStarterItems.ordinaryItems(stacks);
    }
}
