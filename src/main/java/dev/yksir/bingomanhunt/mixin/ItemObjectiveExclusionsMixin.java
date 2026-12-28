package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.List;
import kotlin.Pair;
import kotlin.jvm.functions.Function1;
import kotlin.sequences.Sequence;
import me.jfenn.bingo.common.card.objective.BingoObjective;
import me.jfenn.bingo.common.team.BingoTeam;
import me.jfenn.bingo.common.utils.InventoryVisitor;
import me.jfenn.bingo.common.utils.InventoryVisitorKt;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.inventory.IInventory;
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
    @Redirect(method = "tick$lambda$0", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/utils/InventoryVisitorKt;allHeldStacks(Lme/jfenn/bingo/platform/IPlayerHandle;)Lkotlin/sequences/Sequence;"))
    private static Sequence<IItemStack> manhunt$scoreChest(IPlayerHandle player, Pair<BingoTeam, IPlayerHandle> entry) {
        var held = InventoryVisitorKt.allHeldStacks(player);
        var chest = ManhuntTeamChests.scoring(player, entry.getFirst());
        return chest == null ? held : chest.withStacks(held);
    }
    @Redirect(method = "confiscateScoredItem", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/utils/InventoryVisitorKt;visitInventories(Ljava/util/List;Lkotlin/jvm/functions/Function1;)V"))
    private void manhunt$consumeChest(List<IInventory> personal, Function1<IItemStack, InventoryVisitor> visitor,
                                     IPlayerHandle player, BingoObjective.ItemEntry objective) {
        var chest = ManhuntTeamChests.scoring(player, null);
        if (chest == null) InventoryVisitorKt.visitInventories(personal, visitor);
        else chest.consume(personal, visitor);
    }
}
