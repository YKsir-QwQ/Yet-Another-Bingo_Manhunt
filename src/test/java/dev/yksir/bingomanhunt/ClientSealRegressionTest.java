package dev.yksir.bingomanhunt;

import com.google.gson.Gson;
import dev.yksir.bingomanhunt.client.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Reproduces the uploaded String.getId crash without requiring a display or graphics context. */
final class ClientSealRegressionTest {
    final Object tile = new Object();
    final FakeCard prey = new FakeCard(BingoBridge.PREY, List.of(tile));
    @AfterEach void clear() { ManhuntClient.view = null; ManhuntCards.reset(); }
    private void state(long seconds) {
        String json = "{\"enabled\":true,\"phase\":\"PLAYING\",\"seals\":[" + seconds + ",0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]}";
        ManhuntClient.view = new Gson().fromJson(json, ManhuntRuntime.View.class);
    }
    @Test void actualBingoClientCardReturnsAnUnboxedStringAndBothFormsAreSupported() throws Exception {
        Class<?> actual = Class.forName("me.jfenn.bingo.client.common.state.ClientCard");
        var getter = Arrays.stream(actual.getMethods()).filter(m -> m.getName().startsWith("getTeamKey-")).findFirst().orElseThrow();
        assertEquals(String.class, getter.getReturnType(), "The crash report must be covered by the real JVM contract");
        assertEquals(BingoBridge.PREY, BingoAccess.teamKeyId(BingoBridge.PREY));
        Object boxed = Arrays.stream(Class.forName("me.jfenn.bingo.common.team.BingoTeamKey").getMethods())
                .filter(m -> m.getName().equals("box-impl")).findFirst().orElseThrow().invoke(null, BingoBridge.PREY);
        assertEquals(BingoBridge.PREY, BingoAccess.teamKeyId(boxed));
        state(120);
        assertDoesNotThrow(() -> ManhuntCards.background(new Draw(), prey, tile, 1, 1));
        assertEquals(120, ManhuntCards.remaining(prey, tile));
    }
    @Test void sealedBackgroundIsOpaqueRedAndOtherSlotsRemainUnchanged() {
        state(120); Draw draw = new Draw();
        ManhuntCards.background(draw, prey, tile, 1, 1);
        assertEquals(List.of(0, 0, 18, 18, ManhuntCards.SEALED_BACKGROUND), draw.lastFill);
        assertEquals(0xff, draw.lastFill.getLast() >>> 24);
        draw.lastFill = null;
        ManhuntCards.background(draw, new FakeCard(BingoBridge.HUNTERS, List.of(tile)), tile, 1, 1);
        assertNull(draw.lastFill);
        state(0); ManhuntCards.background(draw, prey, tile, 1, 1); assertNull(draw.lastFill);
    }
    @Test void hoverTimeUpdatesWithoutPollutingTheOriginalTooltipCache() {
        state(120); List<?> base = List.of("task");
        List<?> first = ManhuntCards.tooltip(base, prey, tile);
        assertEquals(2, first.size()); assertEquals(1, base.size());
        state(119); List<?> next = ManhuntCards.tooltip(base, prey, tile);
        assertNotEquals(first.getLast(), next.getLast());
        state(0); assertSame(base, ManhuntCards.tooltip(base, prey, tile));
    }
    @Test void sealingAndUnsealingInvalidateTheNativeFramebufferEvenWithoutObjectivePackets() {
        var manager = new Manager(new State(Map.of("prey", prey)));
        state(0); ManhuntCards.refresh(manager); prey.dirty = false;
        state(120); ManhuntCards.refresh(manager); assertTrue(prey.dirty); prey.dirty = false;
        state(119); ManhuntCards.refresh(manager); assertFalse(prey.dirty);
        state(0); ManhuntCards.refresh(manager); assertTrue(prey.dirty);
    }
    @Test void missingOrIncompleteNetworkStateDoesNotCrashCardOpening() {
        ManhuntClient.view = null; assertEquals(0, ManhuntCards.remaining(prey, tile));
        ManhuntClient.view = new Gson().fromJson("{\"enabled\":true,\"phase\":\"PLAYING\"}", ManhuntRuntime.View.class);
        assertDoesNotThrow(() -> ManhuntCards.background(new Draw(), prey, tile, 1, 1));
    }
    @Test void hunterPreySummaryRefreshesWithCountersAndReplacementDisplayPackets() {
        ManhuntClient.view = new Gson().fromJson("{\"enabled\":true,\"phase\":\"PLAYING\",\"role\":\"hunter\",\"preyCompletedCount\":7,\"preyLineCount\":1}", ManhuntRuntime.View.class);
        var manager = new Manager(new State(Map.of("prey", prey)));
        ManhuntCards.refresh(manager); assertNotNull(prey.display.clientTeamName);
        List<?> tooltip = ManhuntCards.tooltip(List.of("task"), prey, tile); assertEquals(2, tooltip.size());
        prey.dirty = false; ManhuntCards.refresh(manager); assertFalse(prey.dirty);
        prey.display = new Display(); ManhuntCards.refresh(manager);
        assertNotNull(prey.display.clientTeamName); assertTrue(prey.dirty, "A new native display packet must retain the hunter's prey summary");
        ManhuntClient.view = new Gson().fromJson("{\"enabled\":true,\"phase\":\"PLAYING\",\"role\":\"prey\"}", ManhuntRuntime.View.class);
        ManhuntCards.refresh(manager); assertNull(prey.display.clientTeamName);
    }
    public static final class Display {
        Object clientTeamName;
        public void setClientTeamName(Object text) { clientTeamName = text; }
    }
    public static final class FakeCard {
        final String team; final List<Object> tiles; boolean dirty;
        Display display = new Display();
        FakeCard(String team, List<Object> tiles) { this.team = team; this.tiles = tiles; }
        public String getTeamKey() { return team; }
        public List<Object> getTiles() { return tiles; }
        public void setDirty(boolean value) { dirty = value; }
        public boolean isGui() { return true; }
        public Display getDisplay() { return display; }
    }
    public static final class Draw {
        List<Integer> lastFill;
        public void fill(int x1, int y1, int x2, int y2, int color) { lastFill = List.of(x1, y1, x2, y2, color); }
    }
    public record State(Map<String, FakeCard> cards) { public Map<String, FakeCard> getCards() { return cards; } }
    public record Manager(State state) {}
}
