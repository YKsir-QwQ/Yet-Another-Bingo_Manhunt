package dev.yksir.bingomanhunt.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RulesAndSpawnsTest {
    private ManhuntMatch match() { return new ManhuntMatch(Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID())); }
    @Test void configurableDurationAndIndependentTaskAndLineRules() {
        var single = match(); single.configureSeals(7, true, false); single.hunterCapture(0);
        assertEquals(140, single.remainingTicks(0)); for (int i = 0; i < 140; i++) single.tick(); assertFalse(single.sealed(0));
        var lines = match(); lines.configureSeals(11, false, true);
        for (int i = 0; i < 4; i++) lines.hunterCapture(i);
        for (int i = 0; i < 5; i++) assertFalse(lines.sealed(i));
        lines.hunterCapture(4); for (int i = 0; i < 5; i++) assertEquals(220, lines.remainingTicks(i));
        var noSeals = match(); noSeals.configureSeals(120, false, false);
        for (int i = 0; i < 5; i++) noSeals.hunterCapture(i);
        for (int i = 0; i < 5; i++) assertFalse(noSeals.sealed(i));
        assertThrows(IllegalArgumentException.class, () -> noSeals.configureSeals(0, true, true));
    }
    @Test void replacedTaskResetsOnlyItsOwnCompletionAndSeal() {
        var match = match(); match.preyCapture(0); match.preyCapture(1); match.hunterCapture(0); match.hunterCapture(1);
        match.resetSlot(ManhuntMatch.Role.PREY, 0);
        assertFalse(match.completed(ManhuntMatch.Role.PREY, 0)); assertFalse(match.sealed(0));
        assertTrue(match.completed(ManhuntMatch.Role.PREY, 1)); assertTrue(match.sealed(1));
        assertTrue(match.completed(ManhuntMatch.Role.HUNTER, 0));
    }
    @Test void ringChunksAreUniqueInRangeForNegativeAndLargeCoordinates() {
        for (int x : new int[]{0, -12345, 5000000}) {
            int z = -x - 47; var chunks = SpawnRing.candidates(x, z, 92);
            assertTrue(chunks.size() > 500); assertEquals(chunks.size(), new HashSet<>(chunks).size());
            for (var chunk : chunks) assertTrue(SpawnRing.safeDistance(x, z, chunk.x() * 16 + 8, chunk.z() * 16 + 8));
            assertEquals(chunks, SpawnRing.candidates(x, z, 92));
        }
        assertFalse(SpawnRing.safeDistance(0, 0, 199, 0)); assertFalse(SpawnRing.safeDistance(0, 0, 401, 0));
        for (var point : SpawnRing.exactPoints(-12, 91, 5)) assertEquals(500, Math.hypot(point.x() + 12, point.z() - 91));
        assertEquals(200, SpawnRing.Preset.NORMAL.min); assertEquals(400, SpawnRing.Preset.NORMAL.max);
    }
}
