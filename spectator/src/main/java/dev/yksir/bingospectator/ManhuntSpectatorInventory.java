package dev.yksir.bingospectator;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Only the authorized native camera target can supply data. No container is opened or shared. */
public final class ManhuntSpectatorInventory {
    private record Sent(ManhuntSpectatorInventoryPayload snapshot, long at) {}
    private static final Map<UUID, SpectatorDisplay> preferences = new HashMap<>();
    private static final Map<UUID, Sent> sent = new HashMap<>();
    private ManhuntSpectatorInventory() {}
    public static void preference(ServerPlayer viewer, int mode) {
        if (mode < 0 || mode > 3) return;
        var display = SpectatorDisplay.of(mode);
        preferences.put(viewer.getUUID(), display);
        // The client re-sends its preference after a level transfer if the baseline is missing.
        // When disabling the HUD, keep the last record until tick sends the explicit clear.
        if (display.hud()) sent.remove(viewer.getUUID());
    }
    public static void forget(UUID viewer) { preferences.remove(viewer); sent.remove(viewer); }
    public static void reset() { preferences.clear(); sent.clear(); }
    public static void tick(MinecraftServer server) {
        long tick = Integer.toUnsignedLong(server.getTickCount());
        Map<UUID, ManhuntSpectatorInventoryPayload> snapshots = new HashMap<>();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(viewer, ManhuntSpectatorInventoryPayload.TYPE)) continue;
            UUID id = viewer.getUUID(); var mode = preferences.getOrDefault(id, SpectatorDisplay.HANDS_HUD);
            ServerPlayer target = ManhuntSpectating.rotationTarget(viewer);
            Sent previous = sent.get(id);
            if (!mode.hud() || target == null) {
                if (previous != null) { ServerPlayNetworking.send(viewer, ManhuntSpectatorInventoryPayload.clear(tick)); sent.remove(id); }
                continue;
            }
            boolean full = previous == null || !previous.snapshot.target().equals(target.getUUID()) || previous.snapshot.mode() != mode.ordinal();
            if (!full && tick % 4 != 0) continue;
            var source = snapshots.computeIfAbsent(target.getUUID(), ignored -> capture(target, tick));
            Map<Integer, ItemStack> visible = new HashMap<>();
            source.slots().forEach((slot, stack) -> { if (mode.backpack() || slot < 9 || slot >= 36) visible.put(slot, stack); });
            var snapshot = new ManhuntSpectatorInventoryPayload(source.target(), tick, true, mode.ordinal(), source.selected(), source.stats(), visible);
            var delta = changes(full ? null : previous.snapshot, snapshot);
            if (full || !delta.isEmpty() || !previous.snapshot.stats().equals(snapshot.stats()) || previous.snapshot.selected() != snapshot.selected() || tick - previous.at >= 20) {
                ServerPlayNetworking.send(viewer, new ManhuntSpectatorInventoryPayload(snapshot.target(), tick, full, mode.ordinal(), snapshot.selected(), snapshot.stats(), delta));
                sent.put(id, new Sent(snapshot, tick));
            }
        }
    }
    public static Map<Integer, ItemStack> changes(ManhuntSpectatorInventoryPayload before, ManhuntSpectatorInventoryPayload after) {
        Map<Integer, ItemStack> delta = new HashMap<>();
        after.slots().forEach((i, stack) -> { if (before == null || !ItemStack.matches(before.slots().getOrDefault(i, ItemStack.EMPTY), stack)) delta.put(i, stack); });
        return delta;
    }
    private static ManhuntSpectatorInventoryPayload capture(ServerPlayer player, long tick) {
        Map<Integer, ItemStack> slots = new HashMap<>();
        for (int i = 0; i < 36; i++) slots.put(i, player.getInventory().getItem(i).copy());
        var armor = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        for (int i = 0; i < 4; i++) slots.put(36 + i, player.getItemBySlot(armor[i]).copy());
        slots.put(40, player.getOffhandItem().copy());
        var stats = new ManhuntSpectatorInventoryPayload.Stats(player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(),
                player.getFoodData().getFoodLevel(), player.getArmorValue(), player.experienceLevel, player.experienceProgress, player.getAirSupply(), player.getMaxAirSupply());
        return new ManhuntSpectatorInventoryPayload(player.getUUID(), tick, true, 3, player.getInventory().getSelectedSlot(), stats, slots);
    }
}
