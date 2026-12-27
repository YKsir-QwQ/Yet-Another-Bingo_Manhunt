package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minecraft 26.4 screen and widget API. */
abstract class ClientScreen extends Screen {
    protected ClientScreen(Component title) { super(title); }
    protected abstract void drawHeader(GuiGraphicsExtractor graphics);

    @Override public final void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        drawHeader(graphics);
    }

    static void setVisible(AbstractWidget widget, boolean visible) { widget.setVisible(visible); }
    static boolean isVisible(AbstractWidget widget) { return widget.isVisible(); }
}
