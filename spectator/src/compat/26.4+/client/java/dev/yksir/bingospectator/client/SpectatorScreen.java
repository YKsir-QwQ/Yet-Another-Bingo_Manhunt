package dev.yksir.bingospectator.client;

import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Routes the 26.4 draw callback to the same screen layers and pointer coordinates. */
abstract class SpectatorScreen extends Screen {
    protected SpectatorScreen(Component title) { super(title); }

    protected void drawPanel(GuiGraphicsExtractor graphics) {}
    protected void drawOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

    @Override public final void extractRenderState(GuiGraphicsExtractor graphics) {
        drawPanel(graphics);
        super.extractRenderState(graphics);
        drawOverlay(graphics, graphics.mouseX(), graphics.mouseY());
    }

    static GuiPipeline hudPipeline() { return GuiPipeline.TEXTURED; }
}
