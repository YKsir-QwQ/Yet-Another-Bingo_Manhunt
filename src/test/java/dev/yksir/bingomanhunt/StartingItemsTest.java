package dev.yksir.bingomanhunt;

import com.google.gson.Gson;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

final class StartingItemsTest {
    @Test void starterItemsRemainExcludedAfterCopyAndRestoreWhileNewlyMadeItemsAreAllowed() {
        var starter = new ItemStack(Items.DIAMOND_SWORD); ManhuntKeepItems.mark(starter);
        Object wrapped = BingoAccess.construct("me.jfenn.bingo.impl.item.ItemStackImpl", new Class<?>[]{ItemStack.class}, starter.copy());
        assertEquals(true, BingoAccess.call(wrapped, "hasCustomTag", "bingo_ignore"));
        var old = new SimpleContainer(1); var restored = new SimpleContainer(1); old.setItem(0, starter);
        ManhuntKeepItems.restore(restored, ManhuntKeepItems.extract(old));
        Object returned = BingoAccess.construct("me.jfenn.bingo.impl.item.ItemStackImpl", new Class<?>[]{ItemStack.class}, restored.getItem(0));
        assertEquals(true, BingoAccess.call(returned, "hasCustomTag", "bingo_ignore"));
        Object crafted = BingoAccess.construct("me.jfenn.bingo.impl.item.ItemStackImpl", new Class<?>[]{ItemStack.class}, new ItemStack(Items.DIAMOND_SWORD));
        assertEquals(false, BingoAccess.call(crafted, "hasCustomTag", "bingo_ignore"));
    }
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        // 26.3 binds item prototypes from loaded data packs. These tests use only the relevant components.
        for (Item item : List.of(Items.GOLDEN_CARROT, Items.DIAMOND, Items.DIAMOND_SWORD, Items.IRON_CHESTPLATE)) {
            var prototype = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE,
                    item == Items.DIAMOND_SWORD || item == Items.IRON_CHESTPLATE ? 1 : 64);
            if (item == Items.DIAMOND_SWORD || item == Items.IRON_CHESTPLATE)
                prototype.set(DataComponents.MAX_DAMAGE, 1561).set(DataComponents.DAMAGE, 0);
            item.builtInRegistryHolder().bindComponents(prototype.build());
        }
    }
    @Test void consumedFoodIsKeptAs54AndHarvestedItemsStillDrop() {
        var oldInventory = new SimpleContainer(41); var newInventory = new SimpleContainer(41);
        var carrots = new ItemStack(Items.GOLDEN_CARROT, 64); ManhuntKeepItems.mark(carrots); carrots.shrink(10);
        oldInventory.setItem(3, carrots); oldInventory.setItem(4, new ItemStack(Items.DIAMOND, 7));
        var kept = ManhuntKeepItems.extract(oldInventory);
        assertTrue(oldInventory.getItem(3).isEmpty(), "Starter supplies cannot enter the death drops");
        assertEquals(7, oldInventory.getItem(4).getCount(), "Other items remain available for vanilla drops");
        oldInventory.clearContent(); // vanilla drops the unprotected contents
        ManhuntKeepItems.restore(oldInventory, kept);
        ManhuntKeepItems.copyRemaining(oldInventory, newInventory);
        assertEquals(54, newInventory.getItem(3).getCount());
        assertTrue(newInventory.getItem(4).isEmpty());
        assertTrue(oldInventory.getItem(3).isEmpty());
        ManhuntKeepItems.copyRemaining(oldInventory, newInventory);
        assertEquals(54, newInventory.getItem(3).getCount(), "Repeated copy must not duplicate supplies");
    }
    @Test void fullyUsedSuppliesAreNotRecreatedAndSplitStacksKeepTheirAmounts() {
        var inventory = new SimpleContainer(41);
        var consumed = new ItemStack(Items.GOLDEN_CARROT, 10); ManhuntKeepItems.mark(consumed); consumed.shrink(10);
        inventory.setItem(0, consumed);
        var stack = new ItemStack(Items.GOLDEN_CARROT, 54); ManhuntKeepItems.mark(stack);
        inventory.setItem(1, stack.split(20)); inventory.setItem(2, stack);
        var kept = ManhuntKeepItems.extract(inventory);
        assertFalse(kept.containsKey(0)); assertEquals(20, kept.get(1).getCount()); assertEquals(34, kept.get(2).getCount());
    }
    @Test void equipmentAndOffhandRetainDamageNameAndComponents() {
        var oldInventory = new SimpleContainer(41); var newInventory = new SimpleContainer(41);
        var sword = new ItemStack(Items.DIAMOND_SWORD); sword.setDamageValue(217);
        sword.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Remaining durability")); ManhuntKeepItems.mark(sword);
        var armor = new ItemStack(Items.IRON_CHESTPLATE); armor.setDamageValue(83); ManhuntKeepItems.mark(armor);
        oldInventory.setItem(40, sword); oldInventory.setItem(38, armor);
        var kept = ManhuntKeepItems.extract(oldInventory); oldInventory.clearContent(); ManhuntKeepItems.restore(oldInventory, kept);
        ManhuntKeepItems.copyRemaining(oldInventory, newInventory);
        assertEquals(217, newInventory.getItem(40).getDamageValue()); assertEquals(83, newInventory.getItem(38).getDamageValue());
        assertEquals(sword.getComponents(), newInventory.getItem(40).getComponents());
        assertTrue(newInventory.getItem(40).has(DataComponents.UNBREAKABLE), "Unbreakable must survive death and respawn");
        assertTrue(ManhuntKeepItems.marked(newInventory.getItem(38)));
    }
    @Test void initialKitIsGrantedOncePerGameIncludingAfterSaveAndReconnect() {
        var data = new ManhuntRuntime.Saved(); var game = UUID.randomUUID(); var player = UUID.randomUUID();
        assertTrue(ManhuntLoadout.claimInitialKit(data, game, player));
        assertFalse(ManhuntLoadout.claimInitialKit(data, game, player), "No respawn refill");
        var saved = new Gson().fromJson(new Gson().toJson(data), ManhuntRuntime.Saved.class);
        assertFalse(ManhuntLoadout.claimInitialKit(saved, game, player), "No refill after world restart");
        assertTrue(ManhuntLoadout.claimInitialKit(saved, game, UUID.randomUUID()));
        assertTrue(ManhuntLoadout.claimInitialKit(saved, UUID.randomUUID(), player), "A new game grants its new starting kit");
    }
}
