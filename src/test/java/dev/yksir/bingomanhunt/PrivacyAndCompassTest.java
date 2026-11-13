package dev.yksir.bingomanhunt;

import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

final class PrivacyAndCompassTest {
    private ManhuntRuntime previous;
    private Field current;
    private final UUID hunter = UUID.randomUUID(), prey = UUID.randomUUID();
    @BeforeEach void setRuntime() throws Exception {
        current = ManhuntRuntime.class.getDeclaredField("current"); current.setAccessible(true);
        previous = ManhuntRuntime.current();
        var runtime = new GsonBuilder().setExclusionStrategies(new ExclusionStrategy() {
            public boolean shouldSkipClass(Class<?> type) { return false; }
            public boolean shouldSkipField(FieldAttributes field) {
                return field.getDeclaringClass() == ManhuntRuntime.class && !field.getName().equals("data");
            }
        }).create().fromJson("{\"data\":{\"enabled\":true}}", ManhuntRuntime.class);
        runtime.match = new ManhuntMatch(Set.of(hunter), Set.of(prey)); current.set(null, runtime);
    }
    @AfterEach void restoreRuntime() throws Exception { current.set(null, previous); }
    public record Player(UUID id) { public UUID getUuid() { return id; } }
    public record Team(String id) { public String getId() { return id; } }
    public record Message(String team) { public String getTeam() { return team; } }
    @Test void preyIncludingEliminatedPlayersCannotViewHunterCardsOrHistory() {
        var player = new Player(prey); var hunterTeam = new Team(BingoBridge.HUNTERS);
        assertTrue(BingoPrivacy.hideCard(player, hunterTeam));
        assertTrue(BingoPrivacy.hideCard(player, null), "Preview is the first, hunter card");
        assertFalse(BingoPrivacy.hideCard(player, new Team(BingoBridge.PREY)));
        assertTrue(BingoPrivacy.hideMessage(player, new Message(BingoBridge.HUNTERS)));
        assertFalse(BingoPrivacy.hideMessage(player, new Message(BingoBridge.PREY)));
        assertFalse(BingoPrivacy.hideCard(new Player(hunter), hunterTeam));
        assertTrue(BingoPrivacy.hunterCanSeePrey(new Player(hunter), new Team(BingoBridge.PREY)));
        assertFalse(BingoPrivacy.hunterCanSeePrey(player, hunterTeam));
        assertFalse(BingoPrivacy.hideCard(new Player(UUID.randomUUID()), hunterTeam));
        ManhuntRuntime.current().match.die(prey);
        assertTrue(BingoPrivacy.hideCard(player, hunterTeam), "Eliminated prey retain privacy restrictions");
        assertTrue(BingoPrivacy.hideMessage(player, new Message(BingoBridge.HUNTERS)));
        ManhuntRuntime.current().data.enabled = false;
        assertFalse(BingoPrivacy.hideCard(player, hunterTeam));
        assertFalse(BingoPrivacy.hideMessage(player, new Message(BingoBridge.HUNTERS)));
        assertFalse(BingoPrivacy.hunterCanSeePrey(new Player(hunter), new Team(BingoBridge.PREY)));
    }
    @Test void needleUsesExactlyTheVanillaLodestoneAngleMapping() throws Exception {
        JsonObject vanilla = json("assets/minecraft/items/compass.json").getAsJsonObject("model").getAsJsonObject("on_true");
        JsonObject tracker = json("assets/bingo_manhunt/items/tracking_compass.json").getAsJsonObject("model");
        assertEquals(vanilla, tracker, "Frame rotation and half-frame thresholds must match the game");
        assertEquals("lodestone", tracker.get("target").getAsString());
        assertEquals("minecraft:item/compass_16", tracker.getAsJsonArray("entries").get(0).getAsJsonObject().getAsJsonObject("model").get("model").getAsString());
    }
    private JsonObject json(String name) throws IOException {
        try (var input = getClass().getClassLoader().getResourceAsStream(name)) {
            assertNotNull(input, name);
            return JsonParser.parseReader(new InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
