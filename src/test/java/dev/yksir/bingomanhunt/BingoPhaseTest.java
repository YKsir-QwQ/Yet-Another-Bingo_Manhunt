package dev.yksir.bingomanhunt;

import java.net.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class BingoPhaseTest {
    @TempDir Path temp;
    @Test
    void actualBingoIdentifiersAreNormalizedForEveryLifecycleGate() throws Exception {
        URL source = getClass().getClassLoader().getResource("me/jfenn/bingo/common/state/BingoState.class");
        assertNotNull(source);
        var connection = (JarURLConnection) source.openConnection();
        Path api = temp.resolve("bingo-api.jar");
        try (var jar = connection.getJarFile(); var input = jar.getInputStream(jar.getJarEntry("META-INF/jars/bingo-api-2.15.1.jar"))) {
            Files.copy(input, api);
        }
        try (var loader = new URLClassLoader(new URL[]{api.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> type = Class.forName("me.jfenn.bingo.api.state.GameState", true, loader);
            for (String phase : List.of("PREGAME", "STARTING", "PRELOADING", "LOADING", "COUNTDOWN", "PLAYING", "POSTGAME", "LOBBY_EDITOR")) {
                Object actual = type.getField(phase).get(null);
                assertEquals(phase.toLowerCase(Locale.ROOT), actual.toString(), "Upstream uses lowercase identifiers");
                assertEquals(phase, BingoBridge.phaseOf(actual), "Lifecycle gate must accept the real Bingo state");
            }
        }
    }
}
