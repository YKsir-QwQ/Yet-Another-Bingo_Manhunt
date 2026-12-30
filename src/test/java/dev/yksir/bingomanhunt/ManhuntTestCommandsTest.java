package dev.yksir.bingomanhunt;

import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionProviderCheck;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManhuntTestCommandsTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void onlyAdministratorsAndOwnersCanReachAnyTestAction() {
        var test = ManhuntTestCommands.tree().build();
        var predicate = assertInstanceOf(PermissionProviderCheck.class, test.getRequirement());
        var permission = predicate.test();
        assertFalse(permission.check(LevelBasedPermissionSet.ALL));
        assertFalse(permission.check(LevelBasedPermissionSet.MODERATOR));
        assertFalse(permission.check(LevelBasedPermissionSet.GAMEMASTER));
        assertTrue(permission.check(LevelBasedPermissionSet.ADMIN));
        assertTrue(permission.check(LevelBasedPermissionSet.OWNER));
        assertNull(test.getChild("mode").getChild("lockout"));
        assertNotNull(test.getChild("mode").getChild("consume").getChild("off").getCommand());
    }

    @Test void previewsUseConfiguredRulesAndNeverShareTheirBoard() {
        var rules = new ManhuntRuntime.Saved();
        rules.sealSeconds = 125;
        rules.fullSealSeconds = 930;
        var single = ManhuntTestCommands.simulate(rules, "single");
        var row = ManhuntTestCommands.simulate(rules, "line");
        var full = ManhuntTestCommands.simulate(rules, "full");
        for (int i = 0; i < 25; i++) {
            assertEquals(i == 12 ? 2500 : 0, single.remainingTicks(i));
            assertEquals(i / 5 == 2 ? 2500 : 0, row.remainingTicks(i));
            assertEquals(18600, full.remainingTicks(i));
        }
        assertNull(rules.snapshot);
        assertFalse(rules.enabled);
    }

    @Test void disabledSealsAndLongerExistingSealsRemainEffectiveInThePreview() {
        var rules = new ManhuntRuntime.Saved();
        rules.fullSealSeconds = 60;
        assertTrue(ManhuntTestCommands.preview(rules, "full").getSiblings().contains(
                net.minecraft.network.chat.Component.translatable("bingo_manhunt.test.remaining", "600")));
        rules.sealSingle = false;
        assertEquals(0, ManhuntTestCommands.preview(rules, "single").getSiblings().getFirst().getString().chars().filter(c -> c == '■').count());
        assertEquals(5, ManhuntTestCommands.preview(rules, "line").getSiblings().getFirst().getString().chars().filter(c -> c == '■').count());
        rules.sealLines = false;
        assertEquals(0, ManhuntTestCommands.preview(rules, "line").getSiblings().getFirst().getString().chars().filter(c -> c == '■').count());
        assertTrue(ManhuntTestCommands.preview(rules, "full").getSiblings().contains(
                net.minecraft.network.chat.Component.translatable("bingo_manhunt.test.remaining", "60")));
    }
}
