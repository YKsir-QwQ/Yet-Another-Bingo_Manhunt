package dev.yksir.bingospectator.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Keep translated labels and decorated player names within the current font's pixel budget. */
final class SpectatorLabels {
    private SpectatorLabels() {}

    static Component fit(Font font, Component label, int pixels) {
        // The headless layout probe runs before Minecraft initializes its font.
        if (font == null || font.width(label) <= pixels) return label;
        int available = pixels - font.width("…");
        if (available < 0) return Component.empty();
        // Keep selection colors. A server-supplied player name can include a wider font or bold spans.
        var result = Component.literal(font.plainSubstrByWidth(label.getString(), available) + "…");
        return result.withStyle(style -> style.withColor(label.getStyle().getColor()));
    }

    static void set(Font font, Button button, Component label) {
        button.setMessage(fit(font, label, button.getWidth() - 8));
    }
}
