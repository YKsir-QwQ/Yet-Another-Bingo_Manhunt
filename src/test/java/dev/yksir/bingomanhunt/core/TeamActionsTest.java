package dev.yksir.bingomanhunt.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.yksir.bingomanhunt.core.ManhuntMatch.*;

final class TeamActionsTest {
    final UUID h1 = UUID.randomUUID(), h2 = UUID.randomUUID(), p1 = UUID.randomUUID(), p2 = UUID.randomUUID();
    ManhuntMatch match() { return new ManhuntMatch(Set.of(h1, h2), Set.of(p1, p2)); }
    @Test void freeRespawnKeepsPreyInGameAndHuntersCanWinOnlyAtTimeout() {
        var match = match(); match.configurePreyRespawn(true); match.select(h1, p1);
        for (int i = 0; i < 3; i++) { assertFalse(match.die(p1)); assertFalse(match.die(p2)); }
        assertEquals(Set.of(p1, p2), match.livingPrey()); assertTrue(match.eliminated().isEmpty());
        assertEquals(p1, match.target(h1)); assertEquals(Winner.NONE, match.winner());
        match.timeout(false); assertEquals(Winner.HUNTERS, match.winner()); assertTrue(match.timedOut());
        var normal = match(); normal.die(p1); normal.die(p2); assertEquals(Winner.HUNTERS, normal.winner());
    }
    @Test void freeRespawnStillAllowsPreyBingoVictory() {
        var match = match(); match.configurePreyRespawn(true); match.die(p1);
        for (int i = 0; i < 5; i++) match.preyCapture(i);
        match.checkBingo(1); assertEquals(Winner.PREY, match.winner());
    }
    @Test void teamTeleportRejectsSelfEnemiesAndEliminatedMembers() {
        var match = match(); assertEquals(Role.HUNTER, match.teammateRole(h1, h2));
        assertEquals(Role.PREY, match.teammateRole(p1, p2));
        assertNull(match.teammateRole(h1, h1)); assertNull(match.teammateRole(h1, p1));
        match.die(p1); assertNull(match.teammateRole(p1, p2)); assertNull(match.teammateRole(p2, p1));
    }
    @Test void teleportPenaltySealsTheOwningFactionForTenMinutesAndSurvivesSaving() {
        var match = match(); match.hunterCapture(3); match.preyCapture(7);
        match.sealTeamSlot(Role.HUNTER, 3, 600); match.sealTeamSlot(Role.PREY, 7, 600);
        assertTrue(match.completed(Role.HUNTER, 3)); assertFalse(match.effective(Role.HUNTER, 3));
        assertFalse(match.hunterCapture(3)); assertFalse(match.effective(7));
        match.sealTeamSlot(Role.HUNTER, 4, 600); assertFalse(match.hunterCapture(4));
        assertFalse(match.hunterCapture(3)); assertFalse(match.sealed(Role.PREY, 3) && match.remainingTicks(3) > SEAL_TICKS);
        var restored = match(); restored.restore(match.snapshot());
        assertEquals(12000, restored.remainingTicks(Role.HUNTER, 3)); assertEquals(12000, restored.remainingTicks(7));
        for (int i = 0; i < 11999; i++) restored.tick(); assertTrue(restored.sealed(Role.HUNTER, 3));
        restored.tick(); assertFalse(restored.sealed(Role.HUNTER, 3)); assertTrue(restored.effective(Role.HUNTER, 3)); assertTrue(restored.effective(7));
    }
    @Test void hunterCaptureNeverShortensTheTenMinutePreyPenalty() {
        var match = match(); match.sealTeamSlot(Role.PREY, 0, 600); match.hunterCapture(0);
        assertEquals(12000, match.remainingTicks(0));
    }
    @Test void dizzyMovesBothFactionsOwnSealsAlongWithTheirTasks() {
        var match = match(); match.sealTeamSlot(Role.HUNTER, 0, 600); match.sealTeamSlot(Role.PREY, 1, 600);
        int[] order = java.util.stream.IntStream.range(0, 25).toArray(); order[0] = 1; order[1] = 0;
        match.permute(order, order); assertTrue(match.sealed(Role.HUNTER, 1)); assertFalse(match.sealed(Role.HUNTER, 0));
        assertTrue(match.sealed(0)); assertFalse(match.sealed(1));
    }
    @Test void eliminatedPreyCanWatchOnlyLivingTeammatesWhileOutsideSpectatorsCanWatchAll() {
        var match = match(); match.die(p1); UUID outside = UUID.randomUUID();
        assertTrue(match.spectatable(p1, p2)); assertFalse(match.spectatable(p1, h1)); assertFalse(match.spectatable(p1, p1));
        assertTrue(match.spectatable(outside, p2)); assertTrue(match.spectatable(outside, h1)); assertFalse(match.spectatable(outside, p1));
        var restored = match(); restored.restore(match.snapshot());
        assertTrue(restored.spectatable(p1, p2)); assertFalse(restored.spectatable(p1, h2));
    }
}
