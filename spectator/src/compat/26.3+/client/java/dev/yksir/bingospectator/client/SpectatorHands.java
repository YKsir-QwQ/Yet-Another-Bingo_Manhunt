package dev.yksir.bingospectator.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import static net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection.*;

/** Use the native skin, arm and item renderer with snapshots of the attached player's public equipment. */
public final class SpectatorHands {
    private SpectatorHands() {}
    public static AbstractClientPlayer target(Camera camera) {
        return !camera.isDetached() && !camera.isPanoramicMode() && camera.entity() instanceof AbstractClientPlayer player
                && SpectatorCameraSync.attachedTo(player) && player.isAlive() && !player.isSpectator() ? player : null;
    }
    public static PlayerRenderState select(PlayerRenderState original) {
        if (!SpectatorPreferences.display().hands()) return original;
        if (original instanceof SpectatorHandsAccess access && isHandView(access.bingoSpectator$visibleHands())) return access.bingoSpectator$visibleHands();
        return original;
    }
    public static boolean isHandView(PlayerRenderState state) {
        return state instanceof SpectatorPlayerRenderState && state.hasPlayer && state.avatarRenderState != null;
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void extract(Minecraft client, Camera camera, DeltaTracker delta, PlayerRenderState original) {
        if (!(original instanceof SpectatorHandsAccess access)) return;
        access.bingoSpectator$handsVisible(false);
        if (!SpectatorPreferences.display().hands()) return;
        AbstractClientPlayer target = target(camera);
        if (target == null) return;
        var renderer = client.getEntityRenderDispatcher().getRenderer(target);
        if (!(renderer instanceof AvatarRenderer avatar)) return;
        float partialTick = camera.getCameraEntityPartialTicks(delta);
        var view = access.bingoSpectator$cachedHands();
        view.reset();
        avatar.extractRenderState(target, view.avatarSnapshot, partialTick);
        view.avatarRenderState = view.avatarSnapshot;
        // This snapshot is private to the hand pass; align map tilt with the attached camera.
        view.avatarSnapshot.xRot = camera.xRot();
        fill(target, view.firstPersonHandsAndItems, client.getItemModelResolver(), client.getMapRenderer(), camera.yRot(), camera.xRot());
        view.hasPlayer = true;
        access.bingoSpectator$handsVisible(true);
    }
    public static void fill(AbstractClientPlayer target, FirstPersonHandsAndItemsRenderState hands, ItemModelResolver models,
                            MapRenderer maps, float yaw, float pitch) {
        var swing = target.getCurrentSwing();
        hands.attackHand = swing == null ? InteractionHand.MAIN_HAND : swing.hand();
        hands.viewYRot = hands.yBob = yaw;
        hands.viewXRot = hands.xBob = pitch;
        hands.isScoping = target.isScoping();
        hands.useItemRemainingTicks = target.getUseItemRemainingTicks();
        hands.mainHandItem = target.getMainHandItem().copy();
        hands.offHandItem = target.getOffhandItem().copy();
        hands.handRenderSelection = selection(hands.mainHandItem, hands.offHandItem, target.isUsingItem(), target.getUsedItemHand());
        // Equip lowering and local camera bob are not synchronized for remote players.
        hands.mainHandHeight = hands.oldMainHandHeight = hands.offHandHeight = hands.oldOffHandHeight = 1;
        hands.mainHandRenderState.clear(); hands.offHandRenderState.clear();
        boolean right = target.getMainArm() == HumanoidArm.RIGHT;
        var main = right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var off = right ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        models.updateForTopItem(hands.mainHandRenderState, hands.mainHandItem, main, target.level(), target, target.getId() + main.ordinal());
        models.updateForTopItem(hands.offHandRenderState, hands.offHandItem, off, target.level(), target, target.getId() + off.ordinal());
        hands.mainHandUseDuration = hands.mainHandItem.getUseDuration(target);
        hands.offHandUseDuration = hands.offHandItem.getUseDuration(target);
        hands.mainHandChargeDuration = hands.mainHandItem.is(Items.CROSSBOW) ? CrossbowItem.getChargeDuration(hands.mainHandItem, target) : 0;
        hands.offHandChargeDuration = hands.offHandItem.is(Items.CROSSBOW) ? CrossbowItem.getChargeDuration(hands.offHandItem, target) : 0;
        hands.mainHandSwapScale = models.swapAnimationScale(hands.mainHandItem);
        hands.offHandSwapScale = models.swapAnimationScale(hands.offHandItem);
        hands.hasMainHandMapData = map(target, hands.mainHandItem, hands.mainHandMapRenderState, maps);
        hands.hasOffHandMapData = map(target, hands.offHandItem, hands.offHandMapRenderState, maps);
    }
    /** Same bow/crossbow hand visibility rules as vanilla FirstPersonHandsAndItems. */
    public static FirstPersonHandsAndItemsRenderState.HandRenderSelection selection(ItemStack main, ItemStack off, boolean using, InteractionHand hand) {
        if (!(ranged(main) || ranged(off))) return RENDER_BOTH_HANDS;
        if (using) {
            if (ranged(hand == InteractionHand.MAIN_HAND ? main : off)) return onlyForHand(hand);
            return hand == InteractionHand.MAIN_HAND && charged(off) ? RENDER_MAIN_HAND_ONLY : RENDER_BOTH_HANDS;
        }
        return charged(main) ? RENDER_MAIN_HAND_ONLY : RENDER_BOTH_HANDS;
    }
    private static boolean ranged(ItemStack item) { return item.is(Items.BOW) || item.is(Items.CROSSBOW); }
    private static boolean charged(ItemStack item) { return item.is(Items.CROSSBOW) && CrossbowItem.isCharged(item); }
    private static boolean map(AbstractClientPlayer target, ItemStack item, MapRenderState state, MapRenderer renderer) {
        var id = item.get(DataComponents.MAP_ID);
        if (id == null || renderer == null) return false;
        var data = MapItem.getSavedData(id, target.level());
        if (data == null) return false;
        renderer.extractRenderState(id, data, state);
        return true;
    }
}
