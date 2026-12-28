package dev.yksir.bingospectator;

import dev.yksir.bingospectator.client.SpectatorInventoryView;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorInventoryTest {
    private static final UUID TARGET = UUID.randomUUID();
    private static final ManhuntSpectatorInventoryPayload.Stats STATS = new ManhuntSpectatorInventoryPayload.Stats(13, 20, 4, 15, 6, 12, .75f, 120, 300);
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        for (Item item : List.of(Items.GOLDEN_CARROT, Items.IRON_CHESTPLATE))
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
    }
    @AfterEach void clear() { SpectatorInventoryView.clear(); }
    private static ManhuntSpectatorInventoryPayload packet(UUID id, long tick, boolean full, Map<Integer, ItemStack> slots) {
        return new ManhuntSpectatorInventoryPayload(id, tick, full, 3, 2, STATS, slots);
    }
    @Test void fourModesExposeExactlyTheRequestedFeaturesAndDefaultIsHandsWithHud() {
        assertFalse(SpectatorDisplay.CLEAR.hands()); assertFalse(SpectatorDisplay.CLEAR.hud());
        assertTrue(SpectatorDisplay.HANDS.hands()); assertFalse(SpectatorDisplay.HANDS.hud());
        assertTrue(SpectatorDisplay.HANDS_HUD.hud()); assertFalse(SpectatorDisplay.HANDS_HUD.backpack());
        assertTrue(SpectatorDisplay.ALL.hands()); assertTrue(SpectatorDisplay.ALL.hud()); assertTrue(SpectatorDisplay.ALL.backpack());
        assertEquals(SpectatorDisplay.HANDS_HUD, SpectatorDisplay.of(-1));
        assertEquals(SpectatorDisplay.HANDS_HUD, dev.yksir.bingospectator.client.SpectatorPreferences.display());
    }
    @Test void deltaIncludesConsumptionRemovalAndComponentChangesButSkipsUnchangedSlots() {
        var stack = new ItemStack(Items.GOLDEN_CARROT, 64);
        var before = packet(TARGET, 1, true, Map.of(0, stack.copy(), 9, stack.copy(), 40, stack.copy()));
        var consumed = stack.copy(); consumed.setCount(54);
        var renamed = stack.copy(); renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Target's food"));
        var after = packet(TARGET, 2, true, Map.of(0, consumed, 9, stack.copy(), 36, renamed, 40, ItemStack.EMPTY));
        var delta = ManhuntSpectatorInventory.changes(before, after);
        assertEquals(Set.of(0, 36, 40), delta.keySet()); assertEquals(54, delta.get(0).getCount()); assertTrue(delta.get(40).isEmpty());
        assertEquals(after.slots().keySet(), ManhuntSpectatorInventory.changes(null, after).keySet());
    }
    @Test void snapshotsCopyStacksApplyDeltasAndClearThePreviousTargetsBackpack() {
        var food = new ItemStack(Items.GOLDEN_CARROT, 54);
        SpectatorInventoryView.receive(packet(TARGET, 10, true, Map.of(0, food, 30, food)), 10);
        food.setCount(1); assertEquals(54, SpectatorInventoryView.item(0).getCount());
        SpectatorInventoryView.receive(packet(TARGET, 11, false, Map.of(0, ItemStack.EMPTY)), 20);
        assertTrue(SpectatorInventoryView.item(0).isEmpty()); assertEquals(54, SpectatorInventoryView.item(30).getCount());
        assertEquals(STATS, SpectatorInventoryView.stats()); assertEquals(2, SpectatorInventoryView.selected());
        SpectatorInventoryView.receive(packet(TARGET, 9, true, Map.of(0, food)), 30);
        assertTrue(SpectatorInventoryView.item(0).isEmpty(), "Old snapshots must not overwrite a newer delta");
        SpectatorInventoryView.receive(packet(UUID.randomUUID(), 12, true, Map.of(1, food)), 40);
        assertTrue(SpectatorInventoryView.item(30).isEmpty(), "Switching target clears unseen backpack slots");
        SpectatorInventoryView.receive(ManhuntSpectatorInventoryPayload.clear(13), 50);
        assertNull(SpectatorInventoryView.stats()); assertTrue(SpectatorInventoryView.item(1).isEmpty());
    }
    @Test void binaryRoundTripRetainsHealthHungerArmorExperienceAirAndItemComponents() {
        var armor = new ItemStack(Items.IRON_CHESTPLATE); armor.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        armor.set(DataComponents.CUSTOM_NAME, Component.literal("Starter armor"));
        var original = packet(TARGET, 42, true, Map.of(38, armor, 0, new ItemStack(Items.GOLDEN_CARROT, 54), 40, ItemStack.EMPTY));
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            ManhuntSpectatorInventoryPayload.CODEC.encode(bytes, original);
            var copy = ManhuntSpectatorInventoryPayload.CODEC.decode(bytes);
            assertEquals(original.target(), copy.target()); assertEquals(STATS, copy.stats()); assertEquals(original.selected(), copy.selected());
            assertTrue(ItemStack.matches(armor, copy.slots().get(38))); assertEquals(54, copy.slots().get(0).getCount()); assertTrue(copy.slots().get(40).isEmpty()); assertFalse(bytes.isReadable());
        } finally { bytes.release(); }
    }
    @Test void malformedSlotIndicesAndOversizedListsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> packet(TARGET, 1, true, Map.of(41, ItemStack.EMPTY)));
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            bytes.writeUUID(TARGET); bytes.writeVarLong(1); bytes.writeBoolean(true); bytes.writeByte(3); bytes.writeByte(0);
            bytes.writeFloat(20); bytes.writeFloat(20); bytes.writeFloat(0);
            bytes.writeVarInt(20); bytes.writeVarInt(0); bytes.writeVarInt(0); bytes.writeFloat(0); bytes.writeVarInt(300); bytes.writeVarInt(300); bytes.writeVarInt(42);
            assertThrows(IllegalArgumentException.class, () -> ManhuntSpectatorInventoryPayload.CODEC.decode(bytes));
        } finally { bytes.release(); }
    }
}
