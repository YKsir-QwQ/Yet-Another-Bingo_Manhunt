package dev.yksir.bingomanhunt;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.yksir.bingomanhunt.core.SpawnRing;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import static org.junit.jupiter.api.Assertions.*;

@Isolated("Minecraft uses one active language per client")
final class ManhuntLanguageTest {
    private Map<String, String> messages(String locale) throws IOException {
        String path = "/assets/bingo_manhunt/lang/" + locale + ".json";
        var entries = new HashMap<String, String>();
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            try (var json = new JsonReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                json.beginObject();
                while (json.hasNext()) {
                    String key = json.nextName();
                    assertEquals(JsonToken.STRING, json.peek(), key);
                    String value = json.nextString();
                    assertNull(entries.put(key, value), "Duplicate translation: " + key);
                    assertFalse(value.isBlank(), key);
                    assertFalse(value.contains("\\\n") || value.contains("\\n"), "Malformed line break: " + key);
                }
                json.endObject();
                assertEquals(JsonToken.END_DOCUMENT, json.peek(), path);
            }
        }
        return entries;
    }

    @Test void translationsAgreeOnKeysAndArguments() throws IOException {
        var english = messages("en_us");
        var chinese = messages("zh_cn");
        assertEquals(english.keySet(), chinese.keySet());
        english.forEach((key, value) -> {
            assertFalse(value.codePoints().anyMatch(Character::isIdeographic), key);
            assertEquals(value.split("%s", -1).length, chinese.get(key).split("%s", -1).length, key);
        });
        for (var preset : SpawnRing.Preset.values())
            assertTrue(english.containsKey("bingo_manhunt.spawn_range." + preset.id), preset.id);
        for (String role : List.of("hunter", "prey")) {
            for (String suffix : List.of("_config", "_difficulty", "_count"))
                assertTrue(english.containsKey("bingo_manhunt." + role + suffix), role + suffix);
            for (String suffix : List.of(".title", ".subtitle"))
                assertTrue(english.containsKey("bingo_manhunt.start." + role + suffix), role + suffix);
        }
    }

    @Test void compactLabelsFitTheDefaultFontAtMaximumProgress() throws IOException {
        var english = messages("en_us");
        var chinese = messages("zh_cn");
        // The card skin has 72 px for the team name. The hover text still shows the full counters.
        fits(chinese, "prey_progress_short", 72, 25, 12);
        fits(english, "prey_progress_short", 72, 25, 12);
        fits(english, "goal.lines", 56, 12);
        fits(english, "goal.items", 56, 25);
        fits(english, "goal.full_card", 56);
        fits(english, "lobby.difficulty", 69);
        fits(english, "lobby.hunter_goal", 105);
        for (var key : List.of("edit_items", "clear_items", "reset_items")) fits(english, key, 84);
        fits(english, "spawn_range.500", 90);
    }

    private static void fits(Map<String, String> messages, String key, int budget, Object... args) {
        String caption = messages.get("bingo_manhunt." + key).formatted(args);
        // Upper bounds for the Latin and CJK glyphs used by these captions, in GUI pixels.
        int width = caption.codePoints().map(c -> c == ' ' ? 4 : c >= 127 ? 9 : 6).sum();
        assertTrue(width <= budget, () -> caption + " may take " + width + " px in " + budget + " px");
    }

    private Language language(String locale, Language base) throws IOException {
        var messages = messages(locale);
        return new Language() {
            @Override public String getOrDefault(String key, String fallback) {
                return messages.containsKey(key) ? messages.get(key) : base.getOrDefault(key, fallback);
            }
            @Override public boolean has(String key) { return messages.containsKey(key) || base.has(key); }
            @Override public boolean isDefaultRightToLeft() { return false; }
            @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return base.getVisualOrder(text); }
        };
    }

    @Test void theSameServerComponentsRenderInEachClientsLanguage() throws IOException {
        var tracking = ManhuntTracking.describe("Alex", true, 13, 4);
        var error = ManhuntText.problem(new ManhuntText.InvalidDimension("example:cave"));
        var preview = ManhuntTestCommands.preview(new ManhuntRuntime.Saved(), "full");
        var time = Component.translatable("bingo_manhunt.lobby.duration", ManhuntUiText.duration(600));
        var initial = Language.getInstance();
        try {
            Language.inject(language("en_us", initial));
            assertEquals("Prey Alex · 13 blocks ↑", tracking.getString());
            assertEquals("Spawn dimension example:cave is unavailable.", error.getString());
            assertEquals("Tile & line · 10 min", time.getString());
            assertTrue(preview.getString().startsWith("Prey card preview · Full card · 25/25 sealed\n"));
            assertTrue(preview.getString().endsWith("600 s remaining"));

            Language.inject(language("zh_cn", initial));
            assertEquals("猎物 Alex · 13 方块 ↑", tracking.getString());
            assertEquals("出生维度不存在：example:cave", error.getString());
            assertEquals("单格与整线 · 10 分钟", time.getString());
            assertTrue(preview.getString().startsWith("猎物棋盘预览 · 整盘 · 已封印 25/25\n"));
            assertTrue(preview.getString().endsWith("剩余 600 秒"));
        } finally {
            Language.inject(initial);
        }
    }
}
