package dev.yksir.bingomanhunt;

import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionProviderCheck;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManhuntTestCommandsTest {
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
        assertTrue(ManhuntTestCommands.preview(rules, "full").contains("600 秒"));
        rules.sealSingle = false;
        assertTrue(ManhuntTestCommands.preview(rules, "single").contains(" 0/25"));
        assertTrue(ManhuntTestCommands.preview(rules, "line").contains(" 5/25"));
        rules.sealLines = false;
        assertTrue(ManhuntTestCommands.preview(rules, "line").contains(" 0/25"));
        assertTrue(ManhuntTestCommands.preview(rules, "full").contains("60 秒"));
    }
}
