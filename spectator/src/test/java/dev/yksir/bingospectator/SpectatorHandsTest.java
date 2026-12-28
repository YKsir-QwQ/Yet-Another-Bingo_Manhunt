package dev.yksir.bingospectator;

import com.mojang.authlib.GameProfile;
import dev.yksir.bingospectator.client.SpectatorHands;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.core.component.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection.*;

final class SpectatorHandsTest {
    record Model(ItemStack stack, ItemDisplayContext context, ItemOwner owner) {}
    static final class Models extends ItemModelResolver {
        List<Model> calls;
        Models() { super(null); }
        @Override public void updateForTopItem(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Level level, ItemOwner owner, int seed) { calls.add(new Model(stack, context, owner)); }
        @Override public float swapAnimationScale(ItemStack stack) { return 1; }
    }
    static final class Target extends RemotePlayer {
        ItemStack main, off;
        HumanoidArm arm;
        InteractionHand use;
        LivingEntity.SwingDescription swing;
        Target() { super(null, new GameProfile(UUID.randomUUID(), "not-constructed")); }
        @Override public ItemStack getMainHandItem() { return main; }
        @Override public ItemStack getOffhandItem() { return off; }
        @Override public HumanoidArm getMainArm() { return arm; }
        @Override public LivingEntity.SwingDescription getCurrentSwing() { return swing; }
        @Override public boolean isScoping() { return false; }
        @Override public boolean isUsingItem() { return false; }
        @Override public int getUseItemRemainingTicks() { return 0; }
        @Override public InteractionHand getUsedItemHand() { return use; }
    }
    @SuppressWarnings("unchecked") static <T> T allocate(Class<T> type) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return (T) ((sun.misc.Unsafe)field.get(null)).allocateInstance(type);
    }
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        for (Item item : List.of(Items.IRON_PICKAXE, Items.SHIELD, Items.BOW, Items.CROSSBOW, Items.ARROW))
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
    }
    @Test void publicEquipmentIsCopiedIntoTheCorrectFirstPersonHandsWithoutChangingTheTarget() throws Exception {
        var player = allocate(Target.class); player.setId(42); player.main = new ItemStack(Items.IRON_PICKAXE); player.off = new ItemStack(Items.SHIELD); player.arm = HumanoidArm.RIGHT; player.use = InteractionHand.MAIN_HAND;
        player.main.set(DataComponents.CUSTOM_NAME, Component.literal("Target tool"));
        var models = allocate(Models.class); models.calls = new ArrayList<>(); var state = new FirstPersonHandsAndItemsRenderState();
        SpectatorHands.fill(player, state, models, null, 123, -24);
        assertEquals(2, models.calls.size());
        assertEquals(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, models.calls.get(0).context());
        assertEquals(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, models.calls.get(1).context());
        assertTrue(models.calls.stream().allMatch(model -> model.owner() == player));
        assertTrue(ItemStack.isSameItemSameComponents(player.main, state.mainHandItem)); assertNotSame(player.main, state.mainHandItem);
        assertTrue(ItemStack.isSameItemSameComponents(player.off, state.offHandItem)); assertNotSame(player.off, state.offHandItem);
        player.main.setCount(7); assertEquals(1, state.mainHandItem.getCount(), "An extracted frame cannot keep a live inventory stack");
        assertEquals(123, state.viewYRot); assertEquals(state.viewYRot, state.yBob); assertEquals(-24, state.viewXRot); assertEquals(state.viewXRot, state.xBob);
    }
    @Test void handednessSwingHandAndEmptyHandsRefreshWhenEquipmentChanges() throws Exception {
        var player = allocate(Target.class); player.setId(42); player.main = new ItemStack(Items.IRON_PICKAXE); player.off = new ItemStack(Items.SHIELD); player.arm = HumanoidArm.LEFT; player.use = InteractionHand.OFF_HAND;
        player.swing = new LivingEntity.SwingDescription(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, 6);
        var models = allocate(Models.class); models.calls = new ArrayList<>(); var state = new FirstPersonHandsAndItemsRenderState();
        SpectatorHands.fill(player, state, models, null, 0, 0);
        assertEquals(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, models.calls.getFirst().context());
        assertEquals(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, models.calls.getLast().context());
        assertEquals(InteractionHand.OFF_HAND, state.attackHand);
        player.main = ItemStack.EMPTY; player.off = ItemStack.EMPTY; player.swing = null; models.calls.clear();
        SpectatorHands.fill(player, state, models, null, 0, 0);
        assertTrue(state.mainHandItem.isEmpty()); assertTrue(state.offHandItem.isEmpty()); assertEquals(InteractionHand.MAIN_HAND, state.attackHand);
        assertEquals(RENDER_BOTH_HANDS, state.handRenderSelection); assertFalse(state.hasMainHandMapData); assertFalse(state.hasOffHandMapData);
    }
    @Test void rangedItemVisibilityMatchesVanillaForBothUseHandsAndChargedCrossbows() {
        var bow = new ItemStack(Items.BOW); var shield = new ItemStack(Items.SHIELD); var crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
        assertEquals(RENDER_BOTH_HANDS, SpectatorHands.selection(bow, shield, false, InteractionHand.MAIN_HAND));
        assertEquals(RENDER_MAIN_HAND_ONLY, SpectatorHands.selection(bow, shield, true, InteractionHand.MAIN_HAND));
        assertEquals(RENDER_OFF_HAND_ONLY, SpectatorHands.selection(shield, bow, true, InteractionHand.OFF_HAND));
        assertEquals(RENDER_MAIN_HAND_ONLY, SpectatorHands.selection(crossbow, shield, false, InteractionHand.MAIN_HAND));
        assertEquals(RENDER_MAIN_HAND_ONLY, SpectatorHands.selection(shield, crossbow, true, InteractionHand.MAIN_HAND));
        assertEquals(RENDER_BOTH_HANDS, SpectatorHands.selection(ItemStack.EMPTY, shield, true, InteractionHand.OFF_HAND));
    }
}
