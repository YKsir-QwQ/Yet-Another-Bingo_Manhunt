package dev.yksir.bingomanhunt;

import java.util.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Restore a sealed tile after upstream detection, optionally for just one team on a shared card. */
final class ObjectiveSnapshot {
    // Bingo 2 stores fractions on the base class. Bingo 3 uses a count, a fraction or neither,
    // depending on the objective. Some maps are final and must be updated in place.
    private static final ClassValue<List<String>> GETTERS = new ClassValue<>() {
        @Override protected List<String> computeValue(Class<?> type) {
            var getters = new ArrayList<>(List.of("getPlayers", "getPlayersHolding", "getTeamsAchieved", "getTeamsLost"));
            for (var method : type.getMethods()) {
                if (method.getParameterCount() == 0 && (method.getName().equals("getTeamsCount")
                        || method.getName().equals("getTeamsProgress"))) getters.add(method.getName());
            }
            return List.copyOf(getters);
        }
    };
    private final String team;
    private final Set<UUID> players;
    private final Map<String, Map<Object, Object>> values = new HashMap<>();
    private final Set<Object> once, seen;

    ObjectiveSnapshot(Object objective, String team) {
        this.team = team;
        players = team == null ? Set.of() : BingoBridge.players(team);
        for (String getter : GETTERS.get(objective.getClass())) {
            Map<Object, Object> selected = new HashMap<>();
            map(objective, getter).forEach((key, value) -> {
                if (matches(getter, key)) selected.put(key, value);
            });
            values.put(getter, selected);
        }
        once = snapshotTeams(objective, "getTeamsOnceAchieved");
        // Hidden objectives are revealed on partial progress, before scoring.
        seen = snapshotTeams(objective, "getTeamsSeen");
    }
    private boolean matchesTeam(Object key) { return team == null || team.equals(teamKeyId(key)); }
    private boolean matches(String getter, Object key) {
        return team == null || (getter.startsWith("getPlayers") ? players.contains(key) : matchesTeam(key));
    }
    private Set<Object> snapshotTeams(Object objective, String getter) {
        var selected = new HashSet<Object>();
        for (Object key : (Set<?>) call(objective, getter)) if (matchesTeam(key)) selected.add(key);
        return selected;
    }
    @SuppressWarnings("unchecked")
    private void restoreTeams(Object objective, String getter, Set<Object> selected) {
        var current = (Set<Object>) call(objective, getter);
        current.removeIf(this::matchesTeam);
        current.addAll(selected);
    }
    void restore(Object objective) {
        values.forEach((getter, old) -> {
            var current = map(objective, getter);
            current.keySet().removeIf(key -> matches(getter, key));
            current.putAll(old);
        });
        restoreTeams(objective, "getTeamsOnceAchieved", once);
        restoreTeams(objective, "getTeamsSeen", seen);
    }
}
