package dev.yksir.bingomanhunt.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineDeathClockTest {
    @Test void fifteenMinuteDefaultAndExplicitFiveMinutesExpireExactlyOnce() {
        assertEquals(18_000, OfflineDeathClock.limit(OfflineDeathClock.DEFAULT_MINUTES));
        for (int minutes : List.of(OfflineDeathClock.DEFAULT_MINUTES, 5)) {
            UUID player = UUID.randomUUID();
            Map<UUID, Long> ticks = new HashMap<>(Map.of(player, minutes * 1200L - 2));
            assertTrue(OfflineDeathClock.tick(ticks, Set.of(player), Set.of(), Set.of(), minutes).isEmpty());
            assertEquals(Set.of(player), OfflineDeathClock.tick(ticks, Set.of(player), Set.of(), Set.of(), minutes));
            assertTrue(OfflineDeathClock.tick(ticks, Set.of(player), Set.of(), Set.of(), minutes).isEmpty());
        }
    }
    @Test void reconnectResetsGraceAndExcludesNonparticipantsAndEliminatedPlayers() {
        UUID player = UUID.randomUUID(), outsider = UUID.randomUUID(), dead = UUID.randomUUID();
        Map<UUID, Long> ticks = new HashMap<>(Map.of(player, 5000L, outsider, 5999L, dead, 5999L));
        assertTrue(OfflineDeathClock.tick(ticks, Set.of(player, dead), Set.of(player), Set.of(dead), 5).isEmpty());
        assertTrue(ticks.isEmpty());
        assertTrue(OfflineDeathClock.tick(ticks, Set.of(player), Set.of(), Set.of(), 5).isEmpty());
        assertEquals(1L, ticks.get(player));
    }
    @Test void configurableMinutesHaveBoundedNonoverflowingDeadlines() {
        assertEquals(1200, OfflineDeathClock.limit(1)); assertEquals(1_728_000, OfflineDeathClock.limit(1440));
        assertThrows(IllegalArgumentException.class, () -> OfflineDeathClock.limit(0));
        assertThrows(IllegalArgumentException.class, () -> OfflineDeathClock.limit(1441));
    }
}
