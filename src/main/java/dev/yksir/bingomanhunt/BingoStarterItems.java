package dev.yksir.bingomanhunt;

import kotlin.sequences.*;
import me.jfenn.bingo.platform.item.IItemStack;

/** Starting stacks are independent from ordinary stacks with the same vanilla item ID. */
public final class BingoStarterItems {
    private BingoStarterItems() {}
    public static net.minecraft.world.item.ItemStack advancementStack(net.minecraft.world.item.ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return ManhuntKeepItems.marked(stack) || data != null && data.copyTag().getBooleanOr("bingo_ignore", false)
                || stack.getItem() == ManhuntMod.TRACKER ? net.minecraft.world.item.ItemStack.EMPTY : stack;
    }
    public static boolean trackerObjective(String id) { return id.equals("bingo_manhunt:tracking_compass") || id.equals("item!bingo_manhunt:tracking_compass"); }
    public static java.util.List<String> availableObjectives(Iterable<String> ids) {
        var available = new java.util.ArrayList<String>();
        for (String id : ids) if (!trackerObjective(id)) available.add(id);
        return available;
    }
    public static Sequence<IItemStack> ordinaryItems(Sequence<IItemStack> stacks) {
        return SequencesKt.filter(stacks, stack -> !stack.hasCustomTag("bingo_ignore")
                && !trackerObjective(BingoAccess.call(stack, "getIdentifier").toString()));
    }
    public static void mark(java.util.List<? extends IItemStack> stacks) {
        for (IItemStack stack : stacks) if (!stack.isEmpty()) {
            ManhuntKeepItems.mark(stack.getStack());
            var bundle = stack.getBundleInventory();
            if (bundle != null) { var contents = new java.util.ArrayList<>(bundle); mark(contents); stack.setBundleInventory(contents); }
            var container = stack.getContainerInventory();
            if (container != null) { var contents = new java.util.ArrayList<>(container); mark(contents); stack.setContainerInventory(contents); }
        }
    }
}
