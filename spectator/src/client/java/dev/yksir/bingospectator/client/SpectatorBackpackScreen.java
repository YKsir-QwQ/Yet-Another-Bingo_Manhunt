package dev.yksir.bingospectator.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A plain screen, deliberately has no container/menu and sends no item interaction packets. */
public final class SpectatorBackpackScreen extends Screen {
    private final Screen parent;
    public SpectatorBackpackScreen(Screen parent) { super(Component.translatable("bingo_spectator.spectator_backpack")); this.parent = parent; }
    @Override protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 81, height / 2 + 80, 162, 20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mx = g.mouseX(), my = g.mouseY();
        if (!SpectatorInventoryView.backpack()) return;
        int x = width / 2 - 90, y = height / 2 - 92;
        g.fill(x - 8, y - 8, x + 188, y + 167, 0xef303030);
        var camera = minecraft.getCameraEntity();
        g.centeredText(minecraft.font, Component.translatable("bingo_spectator.spectator_backpack.title", camera.getDisplayName()), width / 2, y, 0xffffffff);
        g.centeredText(minecraft.font, Component.translatable("bingo_spectator.spectator_backpack.readonly"), width / 2, y + 13, 0xffaaaaaa);
        for (int i = 0; i < 4; i++) slot(g, 39 - i, x + i * 20, y + 31, mx, my);
        slot(g, 40, x + 160, y + 31, mx, my);
        for (int i = 9; i < 36; i++) slot(g, i, x + (i - 9) % 9 * 20, y + 57 + (i - 9) / 9 * 20, mx, my);
        for (int i = 0; i < 9; i++) slot(g, i, x + i * 20, y + 123, mx, my);
    }
    private void slot(GuiGraphicsExtractor g, int slot, int x, int y, int mx, int my) {
        g.fill(x, y, x + 18, y + 18, 0xff151515);
        if (slot == SpectatorInventoryView.selected()) g.outline(x, y, 18, 18, 0xffffff80);
        var stack = SpectatorInventoryView.item(slot);
        SpectatorHud.item(g, stack, x + 1, y + 1);
        if (!stack.isEmpty() && mx >= x && mx < x + 18 && my >= y && my < y + 18)
            g.setTooltipForNextFrame(minecraft.font, stack, mx, my);
    }
    @Override public void tick() { if (!SpectatorInventoryView.backpack()) minecraft.gui.setScreen(null); }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
