package dev.yksir.bingomanhunt;

import com.google.gson.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DizzyIconTest {
    @Test void spiralUsesItsBundledBitmapInsteadOfDefaultFontCoverage() throws Exception {
        var style = ManhuntUiText.dizzyGlyph().getStyle();
        assertTrue(style.getFont().toString().contains("bingo_manhunt:icons"));
        try (var font = getClass().getClassLoader().getResourceAsStream("assets/bingo_manhunt/font/icons.json");
             var texture = getClass().getClassLoader().getResourceAsStream("assets/bingo_manhunt/textures/font/dizzy.png")) {
            assertNotNull(font); assertNotNull(texture);
            var provider = JsonParser.parseReader(new java.io.InputStreamReader(font)).getAsJsonObject().getAsJsonArray("providers").get(0).getAsJsonObject();
            assertEquals("𖦹", provider.getAsJsonArray("chars").get(0).getAsString());
            var bitmap = ImageIO.read(texture); assertEquals(32, bitmap.getWidth()); assertEquals(32, bitmap.getHeight());
            int visible = 0; for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) if ((bitmap.getRGB(x, y) >>> 24) > 0) visible++;
            assertTrue(visible > 100 && visible < 800, "A visible spiral with transparent background");
        }
    }
}
