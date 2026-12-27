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
    private final Set<Object> once = new HashSet<>();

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
        for (Object key : onceAchieved(objective)) if (matchesTeam(key)) once.add(key);
    }
    private boolean matchesTeam(Object key) { return team == null || team.equals(teamKeyId(key)); }
    private boolean matches(String getter, Object key) {
        return team == null || (getter.startsWith("getPlayers") ? players.contains(key) : matchesTeam(key));
    }
    @SuppressWarnings("unchecked")
    private static Set<Object> onceAchieved(Object objective) { return (Set<Object>) call(objective, "getTeamsOnceAchieved"); }
    void restore(Object objective) {
        values.forEach((getter, old) -> {
            var current = map(objective, getter);
            current.keySet().removeIf(key -> matches(getter, key));
            current.putAll(old);
        });
        var current = onceAchieved(objective);
        current.removeIf(this::matchesTeam);
        current.addAll(once);
    }
}
