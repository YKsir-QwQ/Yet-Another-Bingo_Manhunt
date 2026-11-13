package dev.yksir.bingomanhunt;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.component.*;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

final class TeamChestTest {
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        for (Item item : List.of(Items.BARRIER, Items.DIAMOND, Items.IRON_PICKAXE)) {
            var components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, item == Items.IRON_PICKAXE ? 1 : 64);
            if (item == Items.IRON_PICKAXE) components.set(DataComponents.MAX_DAMAGE, 250).set(DataComponents.DAMAGE, 0);
            item.builtInRegistryHolder().bindComponents(components.build());
        }
    }
    @Test void nineEighteenAndTwentySevenSlotsHaveLockedUnavailableRows() {
        var registry = VanillaRegistries.createWorldLookup();
        for (int usable : List.of(9, 18, 27)) {
            var chest = ManhuntTeamChests.inventory(registry, usable, List.of(), saved -> {});
            var menu = new TeamChestMenu(1, new Inventory(null, new EntityEquipment()), chest, usable, p -> true);
            for (int i = 0; i < 27; i++) {
                assertEquals(i < usable, menu.slots.get(i).mayPlace(new ItemStack(Items.DIAMOND)));
                assertEquals(i < usable, menu.slots.get(i).mayPickup(null));
                if (i >= usable) {
                    assertTrue(chest.getItem(i).is(Items.BARRIER)); assertTrue(ManhuntTeamChests.lockedStack(chest.getItem(i)));
                    assertEquals(0xff5555, chest.getItem(i).get(DataComponents.CUSTOM_NAME).getStyle().getColor().getValue());
                    for (var input : ContainerInput.values()) menu.clicked(i, 8, input, null);
                    assertTrue(menu.quickMoveStack(null, i).isEmpty()); assertTrue(chest.getItem(i).is(Items.BARRIER));
                }
            }
        }
    }
    @Test void twoViewersShareOneInventoryAndCannotTakeTheSameStackTwice() {
        var chest = ManhuntTeamChests.inventory(VanillaRegistries.createWorldLookup(), 9, List.of(), saved -> {});
        var inventoryA = new Inventory(null, new EntityEquipment()); var inventoryB = new Inventory(null, new EntityEquipment());
        var first = new TeamChestMenu(1, inventoryA, chest, 9, p -> true);
        var second = new TeamChestMenu(2, inventoryB, chest, 9, p -> true);
        chest.setItem(0, new ItemStack(Items.DIAMOND, 20));
        assertEquals(20, second.slots.getFirst().getItem().getCount());
        assertEquals(20, first.quickMoveStack(null, 0).getCount());
        assertTrue(second.slots.getFirst().getItem().isEmpty()); assertTrue(second.quickMoveStack(null, 0).isEmpty());
        int total = 0; for (int i = 0; i < inventoryA.getContainerSize(); i++) total += inventoryA.getItem(i).getCount();
        assertEquals(20, total); assertTrue(inventoryB.isEmpty());
    }
    @Test void savedItemsKeepComponentsAndExcludeBarrierRows() {
        var registry = VanillaRegistries.createWorldLookup(); var saved = new AtomicReference<List<String>>(List.of());
        var chest = ManhuntTeamChests.inventory(registry, 9, List.of(), saved::set);
        var pickaxe = new ItemStack(Items.IRON_PICKAXE); pickaxe.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        pickaxe.set(DataComponents.CUSTOM_NAME, Component.literal("Custom tool")); ManhuntKeepItems.mark(pickaxe);
        chest.setItem(4, pickaxe); assertEquals(9, saved.get().size());
        var restored = ManhuntTeamChests.inventory(registry, 9, saved.get(), next -> {});
        assertEquals(pickaxe.getComponents(), restored.getItem(4).getComponents());
        assertTrue(ManhuntKeepItems.marked(restored.getItem(4)));
        assertTrue(restored.getItem(4).get(DataComponents.CUSTOM_DATA).copyTag().contains("bingo_ignore"));
        assertTrue(restored.getItem(9).is(Items.BARRIER));
    }
    @Test void invalidViewerCannotTakeItemsAfterRoundOrTeamChanges() {
        var chest = ManhuntTeamChests.inventory(VanillaRegistries.createWorldLookup(), 9, List.of(), saved -> {});
        chest.setItem(0, new ItemStack(Items.DIAMOND, 5));
        var menu = new TeamChestMenu(1, new Inventory(null, new EntityEquipment()), chest, 9, p -> false);
        menu.clicked(0, 0, ContainerInput.PICKUP, null); assertTrue(menu.quickMoveStack(null, 0).isEmpty());
        assertEquals(5, chest.getItem(0).getCount());
    }
}
