package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Offline teammates retain their life; only a fully eliminated team unlocks other teams. */
public final class SpectatorPolicy {
    private SpectatorPolicy() {}
    public static boolean allowed(UUID viewer, UUID target, Map<UUID, String> teams, Set<UUID> dead) {
        if (viewer.equals(target) || !teams.containsKey(target) || dead.contains(target)) return false;
        String team = teams.get(viewer);
        if (team == null) return true;
        if (!dead.contains(viewer)) return false;
        return team.equals(teams.get(target)) || teams.entrySet().stream().filter(entry -> team.equals(entry.getValue())).allMatch(entry -> dead.contains(entry.getKey()));
    }
}
