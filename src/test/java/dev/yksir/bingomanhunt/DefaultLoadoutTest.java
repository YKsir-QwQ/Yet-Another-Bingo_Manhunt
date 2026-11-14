package dev.yksir.bingomanhunt;

import com.google.gson.Gson;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

final class DefaultLoadoutTest {
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        // Item prototypes are data-pack bound in 26.3; bind the components used by this parser test.
        for (var item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.IRON_SHOVEL,
                Items.STONE_AXE, Items.STONE_PICKAXE, Items.STONE_SHOVEL, Items.GOLDEN_CARROT, Items.OAK_LOG, Items.IRON_CHESTPLATE)) {
            var prototype = net.minecraft.core.component.DataComponentMap.builder()
                    .set(DataComponents.MAX_STACK_SIZE, item == Items.GOLDEN_CARROT || item == Items.OAK_LOG ? 64 : 1);
            if (item != Items.GOLDEN_CARROT && item != Items.OAK_LOG)
                prototype.set(DataComponents.MAX_DAMAGE, 250).set(DataComponents.DAMAGE, 0);
            item.builtInRegistryHolder().bindComponents(prototype.build());
        }
    }
    @Test void requestedKitsParseWithRealVanillaRegistriesAndRetainComponents() {
        var registries = VanillaRegistries.createWorldLookup();
        var hunters = ManhuntLoadout.DEFAULT_HUNTER_ITEMS.stream().map(entry -> ManhuntLoadout.parse(registries, entry)).toList();
        var prey = ManhuntLoadout.DEFAULT_PREY_ITEMS.stream().map(entry -> ManhuntLoadout.parse(registries, entry)).toList();
        assertEquals(List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.IRON_SHOVEL,
                Items.GOLDEN_CARROT, Items.OAK_LOG, Items.IRON_CHESTPLATE), hunters.stream().map(ItemStack::getItem).toList());
        assertEquals(List.of(Items.STONE_AXE, Items.STONE_PICKAXE, Items.STONE_SHOVEL, Items.GOLDEN_CARROT, Items.OAK_LOG), prey.stream().map(ItemStack::getItem).toList());
        var efficiency = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        for (var kit : List.of(hunters, prey)) for (var stack : kit) {
            if (stack.is(Items.GOLDEN_CARROT)) assertEquals(kit == hunters ? 64 : 16, stack.getCount());
            else if (stack.is(Items.OAK_LOG)) assertEquals(16, stack.getCount());
            else {
                assertEquals(1, stack.getCount()); assertTrue(stack.has(DataComponents.UNBREAKABLE));
                if (!stack.is(Items.IRON_SWORD) && !stack.is(Items.IRON_CHESTPLATE))
                    assertEquals(5, stack.get(DataComponents.ENCHANTMENTS).getLevel(efficiency));
                ManhuntKeepItems.mark(stack);
                var inventory = new net.minecraft.world.SimpleContainer(1);
                var restored = new net.minecraft.world.SimpleContainer(1); inventory.setItem(0, stack);
                ManhuntKeepItems.restore(restored, ManhuntKeepItems.extract(inventory));
                assertEquals(stack.getComponents(), restored.getItem(0).getComponents());
            }
        }
    }
    @Test void migrationReplacesOldEmptyDefaultsOnceAndPreservesCustomOrExplicitlyClearedKits() {
        var old = new Gson().fromJson("{\"hunterItems\":[],\"preyItems\":[\"minecraft:diamond 3\"]}", ManhuntRuntime.Saved.class);
        old.upgradeDefaultLoadout();
        assertEquals(ManhuntLoadout.DEFAULT_HUNTER_ITEMS, old.hunterItems);
        assertEquals(List.of("minecraft:diamond 3"), old.preyItems);
        old.hunterItems = List.of();
        var restarted = new Gson().fromJson(new Gson().toJson(old), ManhuntRuntime.Saved.class);
        restarted.upgradeDefaultLoadout(); assertTrue(restarted.hunterItems.isEmpty());
    }
    @Test void legacyIronDefaultsSavedByTheNativeItemEditorMigrateToStoneTools() {
        var registries = VanillaRegistries.createWorldLookup();
        var ops = registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var old = new ManhuntRuntime.Saved(); old.loadoutDefaultsVersion = 2;
        old.preyItems = ManhuntLoadout.LEGACY_PREY_ITEMS.stream().map(entry ->
                ItemStack.CODEC.encodeStart(ops, ManhuntLoadout.parse(registries, entry)).getOrThrow().toString()).toList();
        old.upgradeDefaultLoadout(); assertEquals(ManhuntLoadout.DEFAULT_PREY_ITEMS, old.preyItems);
        old.preyItems = List.of("minecraft:golden_carrot 54"); old.loadoutDefaultsVersion = 2;
        old.upgradeDefaultLoadout(); assertEquals(List.of("minecraft:golden_carrot 54"), old.preyItems);
    }
}
