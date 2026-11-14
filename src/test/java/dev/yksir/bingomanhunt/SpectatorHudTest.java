package dev.yksir.bingomanhunt;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.yksir.bingomanhunt.client.SpectatorHud;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorHudTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
    }
    record Sprite(String name, int x, int y, int width, int height) {}
    static final class Graphics extends GuiGraphicsExtractor {
        List<Sprite> sprites;
        List<String> labels;
        int width, height;
        Graphics() { super(null, null, 0, 0); }
        @Override public int guiWidth() { return width; }
        @Override public int guiHeight() { return height; }
        @Override public void blitSprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h) { sprites.add(new Sprite(id.getPath(), x, y, w, h)); }
        @Override public void blitSprite(RenderPipeline pipeline, Identifier id, int sw, int sh, int u, int v, int x, int y, int w, int h) { sprites.add(new Sprite(id.getPath(), x, y, w, h)); }
        @Override public void centeredText(Font font, String value, int x, int y, int color) { labels.add(value); }
    }
    static Graphics graphics(int width, int height) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        var g = (Graphics) ((sun.misc.Unsafe) field.get(null)).allocateInstance(Graphics.class);
        g.width = width; g.height = height; g.sprites = new ArrayList<>(); g.labels = new ArrayList<>(); return g;
    }
    @Test void targetHealthHungerArmorExperienceAirAndSelectedHotbarRenderAtNativeScale() throws Exception {
        var g = graphics(320, 240);
        var stats = new ManhuntSpectatorInventoryPayload.Stats(13, 20, 4, 15, 6, 12, .75f, 120, 300);
        SpectatorHud.draw(g, stats, 2, ignored -> ItemStack.EMPTY, null);
        assertEquals(6, g.sprites.stream().filter(s -> s.name.equals("hud/heart/full")).count());
        assertEquals(1, g.sprites.stream().filter(s -> s.name.equals("hud/heart/half")).count());
        assertEquals(2, g.sprites.stream().filter(s -> s.name.equals("hud/heart/absorbing_full")).count());
        assertEquals(7, g.sprites.stream().filter(s -> s.name.equals("hud/food_full")).count());
        assertEquals(1, g.sprites.stream().filter(s -> s.name.equals("hud/food_half")).count());
        assertEquals(3, g.sprites.stream().filter(s -> s.name.equals("hud/armor_full")).count());
        assertEquals(4, g.sprites.stream().filter(s -> s.name.equals("hud/air")).count());
        assertTrue(g.sprites.contains(new Sprite("hud/hotbar_selection", 108, 217, 24, 23)));
        assertEquals(136, g.sprites.stream().filter(s -> s.name.equals("hud/experience_bar_progress")).findFirst().orElseThrow().width);
        assertEquals(List.of("12"), g.labels);
        assertTrue(g.sprites.stream().allMatch(s -> s.x >= 0 && s.y >= 0 && s.x + s.width <= g.width && s.y + s.height <= g.height));
    }
    @Test void emptyStatsDoNotDisplayTheSpectatorsOwnHeartsFoodArmorOrExperience() throws Exception {
        var g = graphics(640, 360);
        SpectatorHud.draw(g, new ManhuntSpectatorInventoryPayload.Stats(0, 20, 0, 0, 0, 0, 0, 300, 300), 8, ignored -> ItemStack.EMPTY, null);
        assertEquals(10, g.sprites.stream().filter(s -> s.name.equals("hud/heart/container")).count());
        assertFalse(g.sprites.stream().anyMatch(s -> s.name.equals("hud/heart/full") || s.name.startsWith("hud/armor_") || s.name.equals("hud/food_full") || s.name.equals("hud/air") || s.name.equals("hud/experience_bar_progress")));
        assertTrue(g.labels.isEmpty());
    }
}
