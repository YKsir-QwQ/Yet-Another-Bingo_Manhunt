package dev.yksir.bingospectator;

import dev.yksir.bingospectator.client.SpectatorHands;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ChargedProjectiles;
import org.junit.jupiter.api.*;
import static net.minecraft.world.InteractionHand.*;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorHandsTest {
    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (Item item : List.of(Items.SHIELD, Items.BOW, Items.CROSSBOW, Items.ARROW))
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
    }
    @Test void defaultAndEmptyEquipmentShowBothHands() {
        for (var hand : InteractionHand.values()) {
            assertTrue(SpectatorHands.visible(hand, ItemStack.EMPTY, ItemStack.EMPTY, false, MAIN_HAND));
            assertTrue(SpectatorHands.visible(hand, new ItemStack(Items.BOW), new ItemStack(Items.SHIELD), false, MAIN_HAND));
        }
    }
    @Test void bowDrawHidesOnlyTheUnusedHand() {
        var bow = new ItemStack(Items.BOW);
        var shield = new ItemStack(Items.SHIELD);
        assertTrue(SpectatorHands.visible(MAIN_HAND, bow, shield, true, MAIN_HAND));
        assertFalse(SpectatorHands.visible(OFF_HAND, bow, shield, true, MAIN_HAND));
        assertFalse(SpectatorHands.visible(MAIN_HAND, shield, bow, true, OFF_HAND));
        assertTrue(SpectatorHands.visible(OFF_HAND, shield, bow, true, OFF_HAND));
    }
    @Test void aChargedCrossbowCanHideTheOffHand() {
        var charged = new ItemStack(Items.CROSSBOW);
        charged.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
        var shield = new ItemStack(Items.SHIELD);
        assertTrue(SpectatorHands.visible(MAIN_HAND, charged, shield, false, MAIN_HAND));
        assertFalse(SpectatorHands.visible(OFF_HAND, charged, shield, false, MAIN_HAND));
        assertFalse(SpectatorHands.visible(OFF_HAND, shield, charged, true, MAIN_HAND));
    }
}
