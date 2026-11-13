package dev.yksir.bingomanhunt.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DizzyModeTest {
    private final UUID hunter = UUID.randomUUID(), prey = UUID.randomUUID();
    private ManhuntMatch match() { return new ManhuntMatch(Set.of(hunter), Set.of(prey)); }
    private int[] identity() { return java.util.stream.IntStream.range(0, 25).toArray(); }
    @Test void shuffleIntervalIsConfigurableAndValidated() {
        assertEquals(12000, ManhuntMatch.shuffleIntervalTicks(10));
        assertEquals(1200, ManhuntMatch.shuffleIntervalTicks(1));
        assertEquals(36000, ManhuntMatch.shuffleIntervalTicks(30));
        assertThrows(IllegalArgumentException.class, () -> ManhuntMatch.shuffleIntervalTicks(0));
        assertThrows(IllegalArgumentException.class, () -> ManhuntMatch.shuffleIntervalTicks(1441));
    }
    @Test void everyShuffleMovesAll25TasksExactlyOnce() {
        var random = new Random(42);
        for (int n = 0; n < 100; n++) {
            int[] order = ManhuntMatch.shuffleOrder(random);
            ManhuntMatch.validatePermutation(order);
            for (int i = 0; i < 25; i++) assertNotEquals(i, order[i]);
        }
        assertThrows(IllegalArgumentException.class, () -> ManhuntMatch.validatePermutation(new int[25]));
        assertThrows(IllegalArgumentException.class, () -> ManhuntMatch.validatePermutation(new int[24]));
    }
    @Test void completionsAndSealDeadlinesFollowTheSameObjectivesAndSurviveRestart() {
        var match = match(); match.select(hunter, prey);
        match.preyCapture(2); match.preyCapture(8); match.hunterCapture(2);
        for (int i = 0; i < 107; i++) match.tick();
        int[] hunterOrder = ManhuntMatch.shuffleOrder(new Random(1)), preyOrder = ManhuntMatch.shuffleOrder(new Random(2));
        var before = match.snapshot(); match.permute(hunterOrder, preyOrder);
        for (int i = 0; i < 25; i++) {
            assertEquals(before.hunters()[hunterOrder[i]], match.completed(ManhuntMatch.Role.HUNTER, i));
            assertEquals(before.prey()[preyOrder[i]], match.completed(ManhuntMatch.Role.PREY, i));
            assertEquals(Math.max(0, before.sealedUntil()[preyOrder[i]] - 107), match.remainingTicks(i));
        }
        var restored = match(); restored.restore(match.snapshot());
        assertEquals(107, restored.ticks()); assertEquals(prey, restored.target(hunter));
        assertArrayEquals(match.snapshot().sealedUntil(), restored.snapshot().sealedUntil());
        assertArrayEquals(match.snapshot().prey(), restored.snapshot().prey());
        assertEquals(ManhuntMatch.Winner.NONE, restored.winner());
    }
    @Test void newHunterLineSealsItsNewPositionsAndDoesNotAwardHunterVictory() {
        var match = match();
        for (int i : new int[]{0, 7, 14, 16, 23}) match.hunterCapture(i);
        for (int n = 0; n < 2401; n++) match.tick();
        int[] order = identity();
        for (int i = 1; i < 5; i++) { int from = new int[]{0, 7, 14, 16, 23}[i]; int old = order[i]; order[i] = order[from]; order[from] = old; }
        match.permute(order, identity());
        assertEquals(1, match.hunterLines());
        for (int i = 0; i < 5; i++) assertEquals(ManhuntMatch.SEAL_TICKS, match.remainingTicks(i));
        assertEquals(ManhuntMatch.Winner.NONE, match.winner());
    }
    @Test void tenMinuteClockUsesActiveTicksAndResumesAtTheSavedBoundary() {
        var match = match();
        for (int i = 0; i < ManhuntMatch.SHUFFLE_TICKS - 1; i++) match.tick();
        var restored = match(); restored.restore(match.snapshot()); restored.tick();
        assertEquals(0, restored.ticks() % ManhuntMatch.SHUFFLE_TICKS);
        restored.tick(); assertNotEquals(0, restored.ticks() % ManhuntMatch.SHUFFLE_TICKS);
        restored.die(prey); long end = restored.ticks(); restored.tick(); assertEquals(end, restored.ticks());
    }
}
