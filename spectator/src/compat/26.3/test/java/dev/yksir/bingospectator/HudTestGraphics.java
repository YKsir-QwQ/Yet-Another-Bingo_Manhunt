package dev.yksir.bingospectator;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

abstract class HudTestGraphics extends GuiGraphicsExtractor {
    HudTestGraphics() { super(null, null, 0, 0); }

    abstract void sprite(Identifier id, int x, int y, int width, int height);

    @Override public void blitSprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h) {
        sprite(id, x, y, w, h);
    }

    @Override public void blitSprite(RenderPipeline pipeline, Identifier id, int sw, int sh, int u, int v, int x, int y, int w, int h) {
        sprite(id, x, y, w, h);
    }
}
