package dev.yksir.bingospectator.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yksir.bingospectator.client.SpectatorHands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reuse the native arm pass with the attached player's equipment. Never swap the local player or inventory. */
@Mixin(ItemInHandRenderer.class)
public abstract class SpectatorHandExtractionMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Unique private AbstractClientPlayer bingoSpectator$drawing;

    @Shadow(aliases = "submitArmWithItem")
    private void renderArmWithItem(AbstractClientPlayer player, float delta, float pitch, InteractionHand hand,
                                   float swing, ItemStack item, float equip, PoseStack poses, SubmitNodeCollector collector,
                                   int light) { throw new AssertionError(); }

    @Inject(method = {"renderHandsWithItems", "submitHandsWithItems"}, at = @At("HEAD"), cancellable = true)
    private void bingoSpectator$extractHands(float delta, PoseStack poses, SubmitNodeCollector collector, LocalPlayer viewer,
                                             int light, CallbackInfo ci) {
        var target = SpectatorHands.target(minecraft);
        if (target == null) return;
        ci.cancel();
        ItemStack main = target.getMainHandItem(), off = target.getOffhandItem();
        InteractionHand swinging = target.swingingArm == null ? InteractionHand.MAIN_HAND : target.swingingArm;
        float swing = target.getAttackAnim(delta);
        bingoSpectator$drawing = target;
        try {
            for (var hand : InteractionHand.values()) {
                if (SpectatorHands.visible(hand, main, off, target.isUsingItem(), target.getUsedItemHand())) {
                    renderArmWithItem(target, delta, target.getViewXRot(delta), hand, hand == swinging ? swing : 0,
                            hand == InteractionHand.MAIN_HAND ? main : off, 0, poses, collector, light);
                }
            }
        } finally {
            bingoSpectator$drawing = null;
        }
    }

    @ModifyArg(method = {"renderPlayerArm", "renderMapHand"}, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;getPlayerRenderer(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;"))
    private AbstractClientPlayer bingoSpectator$model(AbstractClientPlayer player) {
        return bingoSpectator$drawing == null ? player : bingoSpectator$drawing;
    }

    @Redirect(method = "renderPlayerArm", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/player/AbstractClientPlayer;getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;"))
    private PlayerSkin bingoSpectator$skin(AbstractClientPlayer player) {
        return bingoSpectator$model(player).getSkin();
    }

    @Redirect(method = "renderMapHand", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/player/LocalPlayer;getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;"))
    private PlayerSkin bingoSpectator$mapSkin(LocalPlayer player) {
        return bingoSpectator$model(player).getSkin();
    }

    @Redirect(method = "renderPlayerArm", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/player/AbstractClientPlayer;isModelPartShown(Lnet/minecraft/world/entity/player/PlayerModelPart;)Z"))
    private boolean bingoSpectator$sleeve(AbstractClientPlayer player, PlayerModelPart part) {
        return bingoSpectator$model(player).isModelPartShown(part);
    }

    @Redirect(method = "renderMapHand", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/player/LocalPlayer;isModelPartShown(Lnet/minecraft/world/entity/player/PlayerModelPart;)Z"))
    private boolean bingoSpectator$mapSleeve(LocalPlayer player, PlayerModelPart part) {
        return bingoSpectator$model(player).isModelPartShown(part);
    }

    @Redirect(method = {"renderOneHandedMap", "renderTwoHandedMap"}, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/player/LocalPlayer;isInvisible()Z"))
    private boolean bingoSpectator$mapInvisible(LocalPlayer player) {
        return bingoSpectator$model(player).isInvisible();
    }

    @Redirect(method = "renderTwoHandedMap", at = @At(value = "FIELD", target =
            "Lnet/minecraft/client/renderer/ItemInHandRenderer;mainHandItem:Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack bingoSpectator$map(ItemInHandRenderer renderer) {
        return bingoSpectator$drawing == null ? mainHandItem : bingoSpectator$drawing.getMainHandItem();
    }

    @Redirect(method = {"renderArmWithItem", "submitArmWithItem"}, at = @At(value = "FIELD", target =
            "Lnet/minecraft/client/renderer/ItemInHandRenderer;offHandItem:Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack bingoSpectator$offHand(ItemInHandRenderer renderer) {
        return bingoSpectator$drawing == null ? offHandItem : bingoSpectator$drawing.getOffhandItem();
    }
}
