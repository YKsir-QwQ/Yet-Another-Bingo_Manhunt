package dev.yksir.bingomanhunt;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BingoPhaseTest {
    @Test
    void actualBingoIdentifiersAreNormalizedForEveryLifecycleGate() throws Exception {
        Class<?> type = Class.forName("me.jfenn.bingo.api.state.GameState", true, getClass().getClassLoader());
        for (String phase : List.of("PREGAME", "STARTING", "PRELOADING", "LOADING", "COUNTDOWN", "PLAYING", "POSTGAME", "LOBBY_EDITOR")) {
            Object actual = type.getField(phase).get(null);
            assertEquals(phase.toLowerCase(Locale.ROOT), actual.toString(), "Upstream uses lowercase identifiers");
            assertEquals(phase, BingoBridge.phaseOf(actual), "Lifecycle gate must accept the real Bingo state");
        }
    }
}
