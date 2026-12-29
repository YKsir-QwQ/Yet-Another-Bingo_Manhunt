package dev.yksir.bingomanhunt;

import com.google.gson.GsonBuilder;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static dev.yksir.bingomanhunt.BingoAccess.*;
import static dev.yksir.bingomanhunt.ManhuntRuntime.RoundStatus.*;
import static org.junit.jupiter.api.Assertions.*;

final class ObserverRespawnTest {
    private record Fixture(Object state) {}
    private final UUID hunter = UUID.randomUUID(), prey = UUID.randomUUID();
    private ManhuntRuntime runtime;
    private Object state;

    @BeforeEach void startMatch() {
        state = call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "decodeFromString",
                call(staticField("me.jfenn.bingo.common.state.BingoState", "Companion"), "serializer"),
                "{\"options\":{},\"isLobbyMode\":true}");
        phase("PLAYING");
        BingoBridge.attach(new Fixture(state));
        // Construct just the round data, without starting a dedicated Minecraft server.
        runtime = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create().fromJson("{}", ManhuntRuntime.class);
        runtime.data = new ManhuntRuntime.Saved();
        runtime.data.enabled = true;
        runtime.data.game = runtime.data.participantsGame = BingoBridge.gameId();
        runtime.data.participantsLocked = true;
        runtime.data.participants = Set.of(hunter, prey);
        runtime.match = new ManhuntMatch(Set.of(hunter), Set.of(prey));
    }
    private void phase(String phase) {
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", phase));
    }
    @AfterEach void detach() { BingoBridge.detach(); }

    @Test void finalPreyCanRespawnAndReconnectAfterTheResultButReturnToLobbyNormally() {
        assertTrue(runtime.registerDeath(prey));
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner());
        assertEquals(ELIMINATED, ManhuntRespawn.respawnStatus(runtime, prey));
        phase("POSTGAME");
        assertEquals(ACTIVE, runtime.roundStatus(prey), "Gameplay has ended");
        assertEquals(ELIMINATED, ManhuntRespawn.respawnStatus(runtime, prey));
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, hunter));
        runtime.data.snapshot = runtime.match.snapshot();
        runtime.match = null;
        assertEquals(ELIMINATED, ManhuntRespawn.respawnStatus(runtime, prey), "Reconnect before first tick");
        phase("PREGAME");
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, prey));
    }

    @Test void hardcoreEliminationIsScopedToParticipantsOfThatRound() {
        runtime.data.enabled = false;
        runtime.data.hardcore = true;
        assertTrue(runtime.registerDeath(hunter));
        UUID outside = UUID.randomUUID();
        assertEquals(UNASSIGNED, ManhuntRespawn.respawnStatus(runtime, outside));
        phase("POSTGAME");
        assertEquals(ELIMINATED, ManhuntRespawn.respawnStatus(runtime, hunter));
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, outside));
        call(state, "setGameId", UUID.randomUUID());
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, hunter));
    }

    @Test void respawnablePlayersNeverBecomeObservers() {
        runtime.match.configurePreyRespawn(true);
        assertFalse(runtime.registerDeath(prey));
        assertFalse(runtime.registerDeath(hunter));
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, prey));
        assertEquals(ACTIVE, ManhuntRespawn.respawnStatus(runtime, hunter));
    }
}
