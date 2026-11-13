package dev.yksir.bingomanhunt;

import net.minecraft.network.chat.FontDescription;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.gui.font.providers.GlyphProviderDefinition;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DizzyIconTest {
    @Test void completeFontDefinitionUsesValidVanillaProviderTypes() throws Exception {
        assertInstanceOf(FontDescription.Resource.class, ManhuntUiText.dizzyGlyph().getStyle().getFont());
        assertTrue(ManhuntUiText.dizzyGlyph().getStyle().getFont().toString().contains("bingo_manhunt:icons"));
        try (var font = getClass().getClassLoader().getResourceAsStream("assets/bingo_manhunt/font/icons.json");
             var texture = getClass().getClassLoader().getResourceAsStream("assets/bingo_manhunt/textures/font/dizzy.png")) {
            assertNotNull(font); assertNotNull(texture);
            var providers = JsonParser.parseReader(new java.io.InputStreamReader(font)).getAsJsonObject().getAsJsonArray("providers");
            for (var provider : providers) assertTrue(GlyphProviderDefinition.Conditional.CODEC.parse(JsonOps.INSTANCE, provider).isSuccess(), provider.toString());
            var broken = providers.get(0).getAsJsonObject().deepCopy(); broken.addProperty("type", "minecraft:bitmap");
            assertTrue(GlyphProviderDefinition.Conditional.CODEC.parse(JsonOps.INSTANCE, broken).isError(), "Reproduce the previously rejected font definition");
            assertEquals("𖦹", providers.get(0).getAsJsonObject().getAsJsonArray("chars").get(0).getAsString());
            var bitmap = ImageIO.read(texture); assertEquals(32, bitmap.getWidth()); assertEquals(32, bitmap.getHeight());
            int visible = 0; for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) if ((bitmap.getRGB(x, y) >>> 24) > 0) visible++;
            assertTrue(visible > 100 && visible < 800, "A visible spiral with transparent background");
        }
    }
}
