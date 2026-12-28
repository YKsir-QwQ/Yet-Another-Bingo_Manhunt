package dev.yksir.bingomanhunt;

import java.util.*;
import kotlin.jvm.functions.Function1;
import kotlin.sequences.Sequence;
import kotlin.sequences.SequencesKt;
import me.jfenn.bingo.common.utils.InventoryVisitor;
import me.jfenn.bingo.common.utils.InventoryVisitorKt;
import me.jfenn.bingo.impl.inventory.AbstractInventoryImpl;
import me.jfenn.bingo.impl.item.ItemStackFactory;
import me.jfenn.bingo.impl.item.ItemStackImpl;
import me.jfenn.bingo.platform.inventory.IInventory;
import me.jfenn.bingo.platform.item.IItemStack;
import net.minecraft.world.SimpleContainer;

/** A bounded view for Bingo's native item matching and consume-items visitor. */
public final class TeamChestScoring extends AbstractInventoryImpl {
    private final SimpleContainer chest;
    private final int usable;

    TeamChestScoring(SimpleContainer chest, int usable) {
        this.chest = chest;
        this.usable = usable;
    }

    @Override public ItemStackFactory getItemStackFactory() { return ItemStackFactory.INSTANCE; }
    @Override public SimpleContainer getInventory() { return chest; }
    @Override public int getSize() { return usable; }
    @Override public IItemStack get(int slot) {
        if (slot < 0 || slot >= usable) return null;
        var stack = chest.getItem(slot);
        if (stack.isEmpty() || ManhuntTeamChests.lockedStack(stack)
                || BingoStarterItems.advancementStack(stack).isEmpty()) return null;
        return new ItemStackImpl(stack);
    }
    @Override public void set(int slot, IItemStack item) {
        Objects.checkIndex(slot, usable);
        super.set(slot, item);
    }

    public Sequence<IItemStack> withStacks(Sequence<IItemStack> held) {
        var items = new ArrayList<IItemStack>();
        InventoryVisitorKt.visitInventories(List.of(this), stack -> {
            items.add(stack);
            return InventoryVisitor.SKIP;
        });
        return items.isEmpty() ? held : SequencesKt.plus(held, items);
    }

    public void consume(List<IInventory> personal, Function1<IItemStack, InventoryVisitor> visitor) {
        var inventories = new ArrayList<IInventory>(personal.size() + 1);
        inventories.add(this);
        inventories.addAll(personal);
        InventoryVisitorKt.visitInventories(inventories, visitor);
        // The visitor can change a bundle's contents without calling set on its parent slot.
        chest.setChanged();
    }
}
