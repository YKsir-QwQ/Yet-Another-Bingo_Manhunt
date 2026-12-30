package dev.yksir.bingospectator.client;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorLabelsTest {
    // Simulate a wide resource-pack font without opening a window or initializing an atlas.
    private final Font wide = new Font(null) {
        @Override public int width(FormattedText text) { return width(((Component) text).getString()); }
        @Override public int width(String text) { return text.length() * 10; }
        @Override public String plainSubstrByWidth(String text, int pixels) {
            return text.substring(0, Math.min(text.length(), pixels / 10));
        }
    };

    @Test void selectionKeepsColorAndReservesSpaceForEllipsis() {
        var name = Component.literal("▶ WVeryLongPlayerName").withColor(0x9cebb6);
        var fitted = SpectatorLabels.fit(wide, name, 132);
        assertEquals("▶ WVeryLongP…", fitted.getString());
        assertTrue(wide.width(fitted) <= 132);
        assertEquals(name.getStyle().getColor(), fitted.getStyle().getColor());
    }

    @Test void labelsThatAlreadyFitKeepTheirStyleAndTranslation() {
        var label = Component.literal("✓ 自由观察").withColor(0x8adcf7);
        assertSame(label, SpectatorLabels.fit(wide, label, wide.width(label)));
        assertEquals("", SpectatorLabels.fit(wide, label, 8).getString());
    }
}
