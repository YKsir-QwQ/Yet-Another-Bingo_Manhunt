package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minecraft 26.3 screen and widget API. */
abstract class ClientScreen extends Screen {
    protected ClientScreen(Component title) { super(title); }
    protected abstract void drawHeader(GuiGraphicsExtractor graphics);

    @Override public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        drawHeader(graphics);
    }

    static void setVisible(AbstractWidget widget, boolean visible) { widget.visible = visible; }
    static boolean isVisible(AbstractWidget widget) { return widget.visible; }
}
