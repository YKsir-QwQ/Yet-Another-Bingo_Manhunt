package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.*;
import dev.yksir.bingomanhunt.core.TrackingInfo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ManhuntDisplayTest {
    private static void visit(Component component, FormattedText.StyledContentConsumer<Object> consumer) {
        BingoAccess.call(component, BingoCards.MODERN ? "visitUnbounded" : "visit", consumer, Style.EMPTY);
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
        assertTrue(TrackingInfo.describe("Alex", true, true, 13, 12).endsWith("13 方块 ↑"));
        assertTrue(TrackingInfo.describe("Alex", true, true, 13, -12).endsWith("13 方块 ↓"));
        assertTrue(TrackingInfo.describe("Alex", true, true, 13, 0).endsWith("13 方块"));
        assertFalse(TrackingInfo.describe("Alex", true, false, 13, 12).contains("↑"));
    }
    @Test void optionalRulesAreOffAndDefaultsUseTwoHunterCardsAndFiveMinuteSeals() {
        var saved = new ManhuntRuntime.Saved();
        assertFalse(saved.preyFreeRespawn); assertFalse(saved.hunterRespawnNearPrey); assertFalse(saved.teamTeleport); assertFalse(saved.teamChest);
        assertEquals(9, saved.teamChestSize); assertEquals(2, saved.hunterCards); assertEquals(1, saved.preyCards); assertEquals(300, saved.sealSeconds);
        assertFalse(saved.hardcore);
        assertEquals("items:25", saved.hunterGoal); assertEquals("lines:1", saved.preyGoal);
    }
    @Test void hardcoreColorsOnlyTheModeValueRedInBothModes() {
        for (boolean manhunt : List.of(false, true)) {
            var original = Component.literal("? ").withColor(0xffff55).append(Component.literal("☒").withColor(0xffff55));
            var value = ManhuntUiText.scoreboardMode(original, Component.literal("正常模式"), true, true, manhunt);
            visit(value, (style, text) -> { if (!text.isEmpty()) assertEquals(0xff5555, style.getColor().getValue()); return Optional.empty(); });
            assertEquals(manhunt, value.getString().contains("𖦹"));
        }
    }
    @Test void nineTextFeaturesFitThePanelWithoutTouchingEachOther() {
        assertEquals(9, LobbyFeatures.KEYS.size());
        var origin = new org.joml.Vector3d(30, 70, 12);
        for (int i = 0; i < 9; i++) for (int j = i + 1; j < 9; j++) {
            var a = LobbyFeatures.position(origin, i); var b = LobbyFeatures.position(origin, j);
            double halfWidths = (i == 8 ? 1.25 : 0.6) + (j == 8 ? 1.25 : 0.6);
            assertTrue(Math.abs(a.x - b.x) >= halfWidths || Math.abs(a.y - b.y) >= LobbyFeatures.HEIGHT);
        }
        assertEquals(origin, new org.joml.Vector3d(30, 70, 12));
    }
}
