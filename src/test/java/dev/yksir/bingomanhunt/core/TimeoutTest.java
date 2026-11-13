package dev.yksir.bingomanhunt.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TimeoutTest {
    private ManhuntMatch match() { return new ManhuntMatch(Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID())); }
    @Test void survivingPreyStillLoseWhenTheLimitExpiresWithoutBingo() {
        var match = match(); assertTrue(match.timeout(false));
        assertEquals(ManhuntMatch.Winner.HUNTERS, match.winner());
        assertTrue(match.timedOut()); assertFalse(match.livingPrey().isEmpty());
        assertFalse(match.timeout(true), "An ended match cannot change its winner");
    }
    @Test void aPreyGoalAlreadyReachedWinsAtTheDeadline() {
        var match = match(); assertTrue(match.timeout(true));
        assertEquals(ManhuntMatch.Winner.PREY, match.winner()); assertFalse(match.timedOut());
        var alreadyWon = match(); for (int i = 0; i < 5; i++) alreadyWon.preyCapture(i);
        alreadyWon.checkBingo(1); alreadyWon.timeout(false);
        assertEquals(ManhuntMatch.Winner.PREY, alreadyWon.winner());
    }
    @Test void sealedCompletionDoesNotCountAndTimeoutPersistsAcrossRestart() {
        var match = match(); for (int i = 0; i < 5; i++) match.preyCapture(i);
        match.hunterCapture(0); match.checkBingo(1); match.timeout(false);
        var restored = new ManhuntMatch(match.hunters(), match.prey()); restored.restore(match.snapshot());
        assertEquals(ManhuntMatch.Winner.HUNTERS, restored.winner()); assertTrue(restored.timedOut());
        assertTrue(restored.completed(ManhuntMatch.Role.PREY, 0)); assertTrue(restored.sealed(0));
    }
}
