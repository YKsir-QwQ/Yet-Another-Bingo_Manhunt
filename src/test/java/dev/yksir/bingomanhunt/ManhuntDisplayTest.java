package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.*;
import dev.yksir.bingomanhunt.core.TrackingInfo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ManhuntDisplayTest {
    @Test void dizzyUsesYellowIconsWithOtherModesAndKeepsDefaultFontForTheSuffix() {
        var original = Component.literal("? ☒");
        var combined = ManhuntUiText.scoreboardMode(original, Component.literal("正常模式"), true);
        assertTrue(combined.getString().startsWith("𖦹 ? ☒"));
        assertFalse(combined.getString().contains("dizzy_name"));
        combined.visit((Style style, String text) -> {
            if (!text.isEmpty()) {
                assertEquals(0xffff55, style.getColor().getValue());
                if (text.contains("𖦹")) assertTrue(style.getFont().toString().contains("bingo_manhunt:icons"));
                else assertEquals(FontDescription.DEFAULT, style.getFont());
            }
            return Optional.<Object>empty();
        }, Style.EMPTY);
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
    }
}
