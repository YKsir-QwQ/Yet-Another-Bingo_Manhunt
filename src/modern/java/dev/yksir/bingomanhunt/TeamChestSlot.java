package dev.yksir.bingomanhunt;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

abstract class TeamChestSlot extends Slot {
    TeamChestSlot(Container inventory, int index, int x, int y) {
        super(inventory, index, x, y, Slot.Section.CONTAINER);
    }
}
