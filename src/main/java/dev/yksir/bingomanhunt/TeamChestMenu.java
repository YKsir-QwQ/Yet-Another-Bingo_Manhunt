package dev.yksir.bingomanhunt;

import java.util.function.Predicate;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Wire-compatible with the ordinary 3-row chest, with server-enforced locked cells. */
public final class TeamChestMenu extends AbstractContainerMenu {
    private final Predicate<Player> valid;
    private final int usable;
    public TeamChestMenu(int sync, Inventory playerInventory, Container inventory, int usable, Predicate<Player> valid) {
        super(MenuType.GENERIC_9x3, sync);
        if (usable != 9 && usable != 18 && usable != 27) throw new IllegalArgumentException("Invalid chest size");
        this.usable = usable; this.valid = valid;
        for (int i = 0; i < 27; i++) {
            final boolean unlocked = i < usable;
            addSlot(new TeamChestSlot(inventory, i, 8 + i % 9 * 18, 18 + i / 9 * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return unlocked; }
                @Override public boolean mayPickup(Player player) { return unlocked; }
            });
        }
        addStandardInventorySlots(playerInventory, 8, 85);
    }
    @Override public boolean stillValid(Player player) { return valid.test(player); }
    @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (!stillValid(player)) return;
        if (slot >= usable && slot < 27) return;
        super.clicked(slot, button, input, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player)) return ItemStack.EMPTY;
        if (index < 0 || index >= slots.size() || (index >= usable && index < 27)) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < 27) {
            if (!moveItemStackTo(stack, 27, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, usable, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
