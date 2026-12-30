package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ManhuntDisplayTest {
    private static void visit(Component component, FormattedText.StyledContentConsumer<Object> consumer) {
        BingoAccess.call(component, MinecraftApi.VISITOR, consumer, Style.EMPTY);
    }
    @Test void standardModeLabelIsReplacedOnlyInManhunt() {
        var normal = Component.literal("Standard");
        assertEquals(Component.translatable("bingo_manhunt.mode").getString(),
                ManhuntUiText.scoreboardMode(normal, normal, false).getString());
        assertEquals("Standard", ManhuntUiText.scoreboardMode(normal, normal, false, true, false).getString());
    }
    @Test void dizzyUsesYellowIconsWithOtherModesAndKeepsDefaultFontForTheSuffix() {
        var original = Component.literal("? ☒");
        var combined = ManhuntUiText.scoreboardMode(original, Component.literal("正常模式"), true);
        assertTrue(combined.getString().startsWith("𖦹 ? ☒"));
        assertFalse(combined.getString().contains("dizzy_name"));
        visit(combined, (style, text) -> {
            if (!text.isEmpty()) {
                assertEquals(0xffff55, style.getColor().getValue());
                if (text.contains("𖦹")) assertTrue(style.getFont().toString().contains("bingo_manhunt:icons"));
                else assertEquals(FontDescription.DEFAULT, style.getFont());
            }
            return Optional.<Object>empty();
        });
        var onlyDizzy = ManhuntUiText.scoreboardMode(Component.literal("正常模式"), Component.literal("正常模式"), true);
        assertFalse(onlyDizzy.getString().contains("正常模式"));
        assertTrue(ManhuntUiText.scoreboardMode(original, Component.literal("正常模式"), false).getString().startsWith("? ☒"));
    }
    @Test void verticalTrackingUsesUpDownAndNoArrowAtTheSameBlockHeight() {
        var distance = Component.translatable("bingo_manhunt.track.distance", "Alex", 13L);
        assertEquals(distance.copy().append(" ↑"), ManhuntTracking.describe("Alex", true, 13, 12));
        assertEquals(distance.copy().append(" ↓"), ManhuntTracking.describe("Alex", true, 13, -12));
        assertEquals(distance, ManhuntTracking.describe("Alex", true, 13, 0));
        assertEquals(Component.translatable("bingo_manhunt.track.dimension", "Alex"),
                ManhuntTracking.describe("Alex", false, 13, 12));
    }
    @Test void optionalRulesAreOffAndDefaultSealsLastTenMinutes() {
        var saved = new ManhuntRuntime.Saved();
        assertFalse(saved.hunterRespawnNearPrey); assertFalse(saved.teamTeleport); assertFalse(saved.teamChest);
        assertEquals(9, saved.teamChestSize); assertEquals(1, saved.preyCards); assertEquals(600, saved.sealSeconds);
        assertEquals(600, saved.fullSealSeconds); assertEquals(15, saved.offlineDeathMinutes);
        assertFalse(saved.hardcore);
        assertEquals("items:25", ManhuntGoals.HUNTER); assertEquals("lines:1", saved.preyGoal);
    }
    @Test void migrateOldDefaultOnceWithoutChangingCustomDurations() {
        var world = new ManhuntRuntime.Saved();
        var settings = new ManhuntDefaults.Settings();
        world.loadoutDefaultsVersion = settings.loadoutDefaultsVersion = 3;
        world.sealSeconds = settings.sealSeconds = 300;
        world.upgradeDefaultLoadout(); settings.upgradeDefaultLoadout();
        assertEquals(600, world.sealSeconds); assertEquals(600, settings.sealSeconds);
        world.sealSeconds = settings.sealSeconds = 300;
        world.upgradeDefaultLoadout(); settings.upgradeDefaultLoadout();
        assertEquals(300, world.sealSeconds); assertEquals(300, settings.sealSeconds);
        var custom = new ManhuntRuntime.Saved();
        custom.sealSeconds = 135; custom.upgradeDefaultLoadout();
        assertEquals(135, custom.sealSeconds);
    }
    @Test void oldTimeoutIsMigratedOnceWithoutChangingEitherSealOrLaterChoices() {
        var world = new ManhuntRuntime.Saved();
        var settings = new ManhuntDefaults.Settings();
        world.loadoutDefaultsVersion = settings.loadoutDefaultsVersion = 3;
        world.sealDefaultsVersion = settings.sealDefaultsVersion = 1;
        world.offlineDeathMinutes = settings.offlineDeathMinutes = 5;
        world.sealSeconds = settings.sealSeconds = 300;
        world.fullSealSeconds = settings.fullSealSeconds = 135;
        world.upgradeDefaultLoadout(); settings.upgradeDefaultLoadout();
        assertEquals(15, world.offlineDeathMinutes); assertEquals(15, settings.offlineDeathMinutes);
        assertEquals(300, world.sealSeconds); assertEquals(300, settings.sealSeconds);
        assertEquals(135, world.fullSealSeconds); assertEquals(135, settings.fullSealSeconds);
        world.offlineDeathMinutes = settings.offlineDeathMinutes = 5;
        world.upgradeDefaultLoadout(); settings.upgradeDefaultLoadout();
        assertEquals(5, world.offlineDeathMinutes); assertEquals(5, settings.offlineDeathMinutes);
        var custom = new ManhuntRuntime.Saved();
        custom.offlineDeathMinutes = 7;
        custom.upgradeDefaultLoadout();
        assertEquals(7, custom.offlineDeathMinutes);
    }
    @Test void outOfRangeStoredTimeoutAndFullSealUseTheirOwnDefaults() {
        var world = new ManhuntRuntime.Saved();
        var settings = new ManhuntDefaults.Settings();
        world.offlineDeathMinutes = 0; settings.offlineDeathMinutes = 1441;
        world.fullSealSeconds = 3601; settings.fullSealSeconds = 0;
        world.upgradeDefaultLoadout(); settings.upgradeDefaultLoadout();
        assertEquals(15, world.offlineDeathMinutes); assertEquals(15, settings.offlineDeathMinutes);
        assertEquals(600, world.fullSealSeconds); assertEquals(600, settings.fullSealSeconds);
    }
    @Test void specialModesLeadWithTheirRespectiveIcons() {
        assertEquals(3, HuntCardMode.values().length);
        assertTrue(HuntCardMode.INVENTORY.caption().getString().startsWith("🎒 "));
        assertTrue(HuntCardMode.HIDDEN.caption().getString().startsWith("❓ "));
        assertTrue(HuntCardMode.CONSUME.caption().getString().startsWith("⬚ "));
        assertTrue(ManhuntUiText.dizzyLabel().getString().startsWith("𖦹 "));
        assertTrue(ManhuntUiText.hardcoreLabel().getString().startsWith("☠ "));
    }
    @Test void hardcoreColorsOnlyTheModeValueRedInBothModes() {
        for (boolean manhunt : List.of(false, true)) {
            var original = Component.literal("? ").withColor(0xffff55).append(Component.literal("☒").withColor(0xffff55));
            var value = ManhuntUiText.scoreboardMode(original, Component.literal("正常模式"), true, true, manhunt);
            visit(value, (style, text) -> { if (!text.isEmpty()) assertEquals(0xff5555, style.getColor().getValue()); return Optional.empty(); });
            assertEquals(manhunt, value.getString().contains("𖦹"));
            assertEquals(manhunt, value.getString().startsWith("☠ "));
        }
    }
    @Test void shorterColumnsRedistributeTheirRowsWithoutLeavingAnEmptyLastSlot() {
        var origin = new org.joml.Vector3d(30, 70, 12);
        for (int rows : List.of(4, 5)) {
            assertEquals(69.1, LobbyFeatures.row(origin, 0, rows).y, 1e-6);
            assertEquals(67.4, LobbyFeatures.row(origin, rows - 1, rows).y, 1e-6);
            for (int i = 1; i < rows; i++) {
                double gap = LobbyFeatures.row(origin, i - 1, rows).y - LobbyFeatures.row(origin, i, rows).y;
                assertTrue(gap >= LobbyFeatures.HEIGHT + .1);
            }
        }
        assertEquals(origin, new org.joml.Vector3d(30, 70, 12));
    }
}
