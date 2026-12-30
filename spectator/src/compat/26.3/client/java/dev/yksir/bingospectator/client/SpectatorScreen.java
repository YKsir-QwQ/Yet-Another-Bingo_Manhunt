package dev.yksir.bingospectator.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** Routes the pre-26.4 draw callback to the same screen layers and pointer coordinates. */
abstract class SpectatorScreen extends Screen {
    protected SpectatorScreen(Component title) { super(title); }

    protected void drawPanel(GuiGraphicsExtractor graphics) {}
    protected void drawOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

    @Override public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        drawPanel(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        drawOverlay(graphics, mouseX, mouseY);
    }

    static RenderPipeline hudPipeline() { return RenderPipelines.GUI_TEXTURED; }
}
