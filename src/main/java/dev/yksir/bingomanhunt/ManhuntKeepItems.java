package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Retain actual remaining stacks, never reconstruct them from the configured kit. */
public final class ManhuntKeepItems {
    private static final String TAG = "bingo_manhunt_starting_item";
    private ManhuntKeepItems() {}
    public static void mark(ItemStack stack) {
        ignore(stack);
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = custom == null ? new CompoundTag() : custom.copyTag();
        tag.putBoolean(TAG, true); tag.putBoolean("bingo_ignore", true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    public static void ignore(ItemStack stack) {
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = custom == null ? new CompoundTag() : custom.copyTag();
        if (tag.getBooleanOr("bingo_ignore", false)) return;
        tag.putBoolean("bingo_ignore", true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    public static void enforceScoringExclusion(Container inventory) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (marked(stack) && !stack.get(DataComponents.CUSTOM_DATA).copyTag().contains("bingo_ignore")) mark(stack);
        }
    }
    public static boolean marked(ItemStack stack) {
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        return !stack.isEmpty() && custom != null && custom.copyTag().getBooleanOr(TAG, false);
    }
    public static boolean active(ServerPlayer player) {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.enabled() && BingoBridge.available()
                && Set.of("PLAYING", "POSTGAME").contains(BingoBridge.phase());
    }
    public static Map<Integer, ItemStack> extract(Container inventory) {
        Map<Integer, ItemStack> kept = new LinkedHashMap<>();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (marked(inventory.getItem(i))) kept.put(i, inventory.removeItemNoUpdate(i));
        return kept;
    }
    public static void restore(Container inventory, Map<Integer, ItemStack> kept) {
        kept.forEach(inventory::setItem);
    }
    public static void copyRemaining(Container oldInventory, Container newInventory) {
        for (int i = 0; i < oldInventory.getContainerSize(); i++) if (marked(oldInventory.getItem(i))) {
            newInventory.setItem(i, oldInventory.getItem(i).copy());
            oldInventory.setItem(i, ItemStack.EMPTY);
        }
    }
}
