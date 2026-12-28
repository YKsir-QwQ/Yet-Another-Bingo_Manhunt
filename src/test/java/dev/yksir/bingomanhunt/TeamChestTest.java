package dev.yksir.bingomanhunt;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import kotlin.sequences.SequencesKt;
import me.jfenn.bingo.common.utils.InventoryVisitor;
import me.jfenn.bingo.impl.item.ItemStackImpl;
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
    @Test void scoringReadsOnlyEarnedItemsInUsableSlotsEvenWhenNobodyHasTheChestOpen() {
        var registry = VanillaRegistries.createWorldLookup();
        var held = new ItemStackImpl(new ItemStack(Items.IRON_PICKAXE));
        var locked = ManhuntTeamChests.inventory(registry, 9, List.of(), ignored -> {}).getItem(9);
        for (int usable : List.of(9, 18, 27)) {
            var saved = new AtomicReference<List<String>>(List.of());
            var chest = ManhuntTeamChests.inventory(registry, usable, List.of(), saved::set);
            var starter = new ItemStack(Items.DIAMOND, 8); ManhuntKeepItems.mark(starter);
            var ignored = new ItemStack(Items.DIAMOND, 8); ManhuntKeepItems.ignore(ignored);
            chest.setItem(0, starter); chest.setItem(1, ignored); chest.setItem(2, locked.copy());
            chest.setItem(usable - 1, new ItemStack(Items.DIAMOND, 3));
            var restored = ManhuntTeamChests.inventory(registry, usable, saved.get(), saved::set);
            var scoring = new TeamChestScoring(restored, usable);
            if (usable < 27) restored.setItem(usable, new ItemStack(Items.DIAMOND, 20));
            var stacks = SequencesKt.toList(scoring.withStacks(SequencesKt.sequenceOf(held)));
            assertEquals(2, stacks.size());
            assertSame(held, stacks.getFirst());
            assertEquals(3, stacks.getLast().getCount());
            assertEquals(3, restored.getItem(usable - 1).getCount(), "Scoring alone does not consume");
            restored.removeItem(usable - 1, 3);
            assertTrue(SequencesKt.toList(scoring.withStacks(SequencesKt.emptySequence())).isEmpty());
        }
    }
    @Test void bingoConsumesTheRequiredAmountFromTheChestBeforeTouchingPersonalItems() throws Exception {
        var registry = VanillaRegistries.createWorldLookup();
        var saved = new AtomicReference<List<String>>(List.of());
        var chest = ManhuntTeamChests.inventory(registry, 9, List.of(), saved::set);
        chest.setItem(0, new ItemStack(Items.DIAMOND, 2));
        chest.setItem(8, new ItemStack(Items.DIAMOND, 4));
        var personal = new net.minecraft.world.SimpleContainer(new ItemStack(Items.DIAMOND, 6));
        var manager = StartingItemsTest.itemManager();
        var goal = StartingItemsTest.itemGoal("minecraft:diamond", new ItemStackImpl(new ItemStack(Items.DIAMOND)), 5);
        var scoring = new TeamChestScoring(chest, 9);
        var stacks = SequencesKt.toList(scoring.withStacks(SequencesKt.emptySequence()));
        assertEquals(6, BingoAccess.call(manager, "countSatisfied", stacks, goal));
        var remaining = new kotlin.jvm.internal.Ref.IntRef(); remaining.element = 5;
        scoring.consume(List.of(new TeamChestScoring(personal, 1)), stack -> (InventoryVisitor)
                BingoAccess.call(manager, "confiscateScoredItem$lambda$0", remaining, manager, goal, stack));
        assertEquals(0, remaining.element);
        assertEquals(6, personal.getItem(0).getCount());
        assertTrue(chest.getItem(0).isEmpty());
        assertEquals(1, chest.getItem(8).getCount());
        var restored = ManhuntTeamChests.inventory(registry, 9, saved.get(), next -> {});
        assertTrue(restored.getItem(0).isEmpty());
        assertEquals(1, restored.getItem(8).getCount());
    }
}
