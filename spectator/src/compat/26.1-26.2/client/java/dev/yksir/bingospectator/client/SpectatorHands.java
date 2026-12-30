package dev.yksir.bingospectator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;

/** Minecraft 26.1 and 26.2 expose the arm renderer before extraction into player render states. */
public final class SpectatorHands {
    private SpectatorHands() {}

    public static AbstractClientPlayer target(Minecraft client) {
        if (!SpectatorPreferences.display().hands() || !SpectatorClient.active()) return null;
        var camera = SpectatorGui.camera(client);
        return !camera.isDetached() && !camera.isPanoramicMode() && camera.entity() instanceof AbstractClientPlayer player
                && SpectatorCameraSync.attachedTo(player) && player.isAlive() && !player.isSpectator() ? player : null;
    }

    public static boolean visible(InteractionHand hand, ItemStack main, ItemStack off, boolean using, InteractionHand used) {
        if (!ranged(main) && !ranged(off)) return true;
        if (using && ranged(used == InteractionHand.MAIN_HAND ? main : off)) return used == hand;
        boolean mainOnly = using ? used == InteractionHand.MAIN_HAND && charged(off) : charged(main);
        return !mainOnly || hand == InteractionHand.MAIN_HAND;
    }

    private static boolean ranged(ItemStack item) { return item.is(Items.BOW) || item.is(Items.CROSSBOW); }
    private static boolean charged(ItemStack item) { return item.is(Items.CROSSBOW) && CrossbowItem.isCharged(item); }
}
