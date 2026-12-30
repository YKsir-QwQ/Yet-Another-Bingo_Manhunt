package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Advances only while the match runs. Pauses, lobbies and server shutdown do not consume grace time. */
public final class OfflineDeathClock {
    public static final int DEFAULT_MINUTES = 15;
    private OfflineDeathClock() {}
    public static int savedMinutes(int minutes, boolean legacy) {
        if (minutes < 1 || minutes > 1440 || (legacy && minutes == 5)) return DEFAULT_MINUTES;
        return minutes;
    }
    public static long limit(int minutes) {
        if (minutes < 1 || minutes > 1440) throw new IllegalArgumentException("bingo_manhunt.error.disconnect");
        return minutes * 1200L;
    }
    public static Set<UUID> tick(Map<UUID, Long> ticks, Set<UUID> participants, Set<UUID> online, Set<UUID> eliminated, int minutes) {
        long limit = limit(minutes); Set<UUID> expired = new HashSet<>();
        ticks.keySet().removeIf(id -> !participants.contains(id) || online.contains(id) || eliminated.contains(id));
        for (UUID id : participants) {
            if (online.contains(id) || eliminated.contains(id)) continue;
            long previous = ticks.getOrDefault(id, 0L);
            if (previous >= limit) continue;
            long next = previous + 1; ticks.put(id, next);
            if (next >= limit) expired.add(id);
        }
        return expired;
    }
}
