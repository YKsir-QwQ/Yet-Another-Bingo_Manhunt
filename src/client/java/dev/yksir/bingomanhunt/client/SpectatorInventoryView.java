package dev.yksir.bingomanhunt.client;

import dev.yksir.bingomanhunt.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Private read-only mirror, never substituted into the spectator's real inventory. */
public final class SpectatorInventoryView {
    private static UUID target;
    private static long tick = -1, received;
    private static int mode, selected;
    private static ManhuntSpectatorInventoryPayload.Stats stats;
    private static final ItemStack[] slots = new ItemStack[41];
    static { Arrays.fill(slots, ItemStack.EMPTY); }
    private SpectatorInventoryView() {}
    public static void receive(ManhuntSpectatorInventoryPayload packet, long now) {
        if (packet.target().equals(ManhuntSpectatorInventoryPayload.NONE)) { clear(); return; }
        if (packet.target().equals(target) && packet.tick() < tick) return;
        if (!packet.full() && !packet.target().equals(target)) { SpectatorPreferences.send(); return; }
        if (packet.full()) Arrays.fill(slots, ItemStack.EMPTY);
        packet.slots().forEach((i, stack) -> slots[i] = stack.copy());
        target = packet.target(); tick = packet.tick(); mode = packet.mode(); selected = packet.selected(); stats = packet.stats(); received = now;
    }
    public static boolean valid() {
        var client = Minecraft.getInstance(); var camera = client.getCameraEntity();
        if (target == null || !SpectatorPreferences.display().hud() || camera == null || !camera.getUUID().equals(target)
                || !SpectatorCameraSync.attachedTo(camera) || client.player == null || !client.player.isSpectator() || !camera.isAlive()) return false;
        long now = System.nanoTime();
        // Bingo's Y screen can pause the integrated server. Its frozen snapshot remains current,
        // and must survive opening the non-pausing backpack until the next server update arrives.
        if (client.isPaused()) received = now;
        return now - received < 3_000_000_000L;
    }
    public static boolean backpack() { return SpectatorPreferences.display().backpack() && mode == SpectatorDisplay.ALL.ordinal() && valid(); }
    public static ItemStack item(int slot) { return slots[slot]; }
    public static int selected() { return selected; }
    public static ManhuntSpectatorInventoryPayload.Stats stats() { return stats; }
    public static void clear() { target = null; tick = -1; received = 0; stats = null; mode = 0; Arrays.fill(slots, ItemStack.EMPTY); }
}
