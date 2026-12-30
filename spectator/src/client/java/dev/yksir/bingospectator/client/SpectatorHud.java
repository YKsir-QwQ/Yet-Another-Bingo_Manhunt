package dev.yksir.bingospectator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import dev.yksir.bingospectator.ManhuntSpectatorInventoryPayload.Stats;
import java.util.function.IntFunction;
import static dev.yksir.bingospectator.client.SpectatorScreen.hudPipeline;
import net.minecraft.resources.Identifier;

import net.minecraft.world.item.ItemStack;

/** Draws the target snapshot without granting the observer survival controls or inventory access. */
public final class SpectatorHud {
    private SpectatorHud() {}
    public static boolean extract(GuiGraphicsExtractor g) {
        var mc = Minecraft.getInstance();
        if (!SpectatorInventoryView.valid() || SpectatorGui.menuActive(mc)) return false;
        draw(g, SpectatorInventoryView.stats(), SpectatorInventoryView.selected(), SpectatorInventoryView::item, mc.font);
        return true;
    }
    public static void draw(GuiGraphicsExtractor g, Stats s, int selected, IntFunction<ItemStack> items, Font font) {
        int x = g.guiWidth() / 2 - 91, bottom = g.guiHeight(), y = bottom - 22;
        sprite(g, "hotbar", x, y, 182, 22);
        sprite(g, "hotbar_selection", x - 1 + selected * 20, y - 1, 24, 23);
        for (int i = 0; i < 9; i++) item(g, items.apply(i), x + 3 + i * 20, y + 3, font);
        ItemStack off = items.apply(40);
        if (!off.isEmpty()) { sprite(g, "hotbar_offhand_left", x - 29, y - 1, 29, 24); item(g, off, x - 26, y + 3, font); }
        int healthY = bottom - 39;
        int hearts = Math.clamp((int) Math.ceil(s.maxHealth() / 2), 1, 100);
        int absorption = Math.clamp((int) Math.ceil(s.absorption() / 2), 0, 20);
        int rows = (hearts + absorption + 9) / 10;
        for (int i = 0; i < hearts + absorption; i++) {
            int hx = x + i % 10 * 8, hy = healthY - i / 10 * 10;
            sprite(g, "heart/container", hx, hy, 9, 9);
            float value = i < hearts ? s.health() - i * 2 : s.absorption() - (i - hearts) * 2;
            if (value > 0) sprite(g, "heart/" + (i < hearts ? "" : "absorbing_") + (value <= 1 ? "half" : "full"), hx, hy, 9, 9);
        }
        for (int i = 0; i < 10; i++) {
            int fx = x + 173 - i * 8;
            sprite(g, "food_empty", fx, healthY, 9, 9);
            if (s.food() > i * 2) sprite(g, s.food() == i * 2 + 1 ? "food_half" : "food_full", fx, healthY, 9, 9);
            if (s.armor() > 0) sprite(g, s.armor() >= (i + 1) * 2 ? "armor_full" : s.armor() == i * 2 + 1 ? "armor_half" : "armor_empty", x + i * 8, healthY - rows * 10, 9, 9);
        }
        if (s.air() < s.maxAir()) {
            int bubbles = Math.clamp((int) Math.ceil(s.air() * 10.0 / Math.max(1, s.maxAir())), 0, 10);
            for (int i = 0; i < bubbles; i++) sprite(g, "air", x + 173 - i * 8, healthY - 10, 9, 9);
        }
        sprite(g, "experience_bar_background", x, bottom - 29, 182, 5);
        int fill = (int) (Math.clamp(s.experience(), 0, 1) * 182);
        if (fill > 0) g.blitSprite(hudPipeline(), Identifier.withDefaultNamespace("hud/experience_bar_progress"), 182, 5, 0, 0, x, bottom - 29, fill, 5);
        if (s.level() > 0) g.centeredText(font, Integer.toString(s.level()), g.guiWidth() / 2, bottom - 35, 0xff80ff20);
    }
    private static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) {
        g.blitSprite(hudPipeline(), Identifier.withDefaultNamespace("hud/" + name), x, y, w, h);
    }
    static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        item(g, stack, x, y, Minecraft.getInstance().font);
    }
    private static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, Font font) {
        if (!stack.isEmpty()) { g.item(stack, x, y); g.itemDecorations(font, stack, x, y); }
    }
}
