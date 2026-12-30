package dev.yksir.bingospectator;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yksir.bingospectator.core.SpectatorMode;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorLanguageTest {
    private JsonObject messages(String language) throws IOException {
        String path = "/assets/bingo_spectator/lang/" + language + ".json";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test void languageFilesHaveMatchingKeysArgumentsAndModes() throws IOException {
        var english = messages("en_us");
        var chinese = messages("zh_cn");
        assertEquals(english.keySet(), chinese.keySet());
        for (String key : english.keySet()) {
            String en = english.get(key).getAsString(), zh = chinese.get(key).getAsString();
            assertFalse(en.isBlank() || zh.isBlank(), key);
            assertFalse(en.codePoints().anyMatch(Character::isIdeographic), key);
            assertEquals(en.split("%s", -1).length, zh.split("%s", -1).length, key);
        }
        for (var mode : SpectatorMode.values()) {
            for (String prefix : new String[]{"settings.", "settings.hint.", "mode."})
                assertTrue(english.has("bingo_spectator." + prefix + mode.id), mode.id);
        }
        for (var display : SpectatorDisplay.values()) {
            String name = display.name().toLowerCase(Locale.ROOT);
            assertTrue(english.has("bingo_spectator.display." + name));
            assertTrue(english.has("bingo_spectator.settings.display." + name));
        }
    }

    @Test void englishLabelsFitWithoutEllipsesAtMinimumGuiSize() throws IOException {
        var en = messages("en_us");
        int panel = 320 - 20;
        for (var mode : SpectatorMode.values()) {
            fits("✓ " + en.get("bingo_spectator.settings." + mode.id).getAsString(), (panel - 16) / 3 - 4 - 8);
            fits(en.get("bingo_spectator.settings.hint." + mode.id).getAsString(), panel - 20);
        }
        for (var display : SpectatorDisplay.values()) {
            String name = display.name().toLowerCase(Locale.ROOT);
            String option = en.get("bingo_spectator.display." + name).getAsString();
            fits("✓ " + option, (panel - 16) / 2 - 4 - 8);
            fits(en.get("bingo_spectator.display").getAsString().formatted(option), 212 - 8);
            fits(en.get("bingo_spectator.settings.display." + name).getAsString(), panel - 20);
        }
        for (String key : new String[]{"detach", "spectator_backpack"})
            fits(en.get("bingo_spectator." + key).getAsString(), 140 - 8);
        fits(en.get("bingo_spectator.spectator_backpack.title").getAsString().formatted("W".repeat(16)), 180);
        fits(en.get("bingo_spectator.spectator_backpack.readonly").getAsString(), 180);
    }

    // Conservative upper bounds for the default English font, including the selection glyph.
    private static void fits(String label, int budget) {
        int width = label.codePoints().map(c -> c == ' ' ? 4 : c >= 127 || c == '@' || c == '~' ? 9 : 6).sum();
        assertTrue(width <= budget, () -> label + " needs up to " + width + " px, available " + budget);
    }
}
