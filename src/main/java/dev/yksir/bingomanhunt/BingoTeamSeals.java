package dev.yksir.bingomanhunt;

import java.util.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Normal Bingo's TP cost is scoped to one team's current card, even when teams share a card. */
public final class BingoTeamSeals {
    private final ManhuntRuntime runtime;
    private record Frozen(String team, Set<UUID> players, Map<String, Map<Object, Object>> values) {}
    private final Map<Object, List<Frozen>> frozen = new IdentityHashMap<>();
    public BingoTeamSeals(ManhuntRuntime runtime) { this.runtime = runtime; }
    public void checkRound() {
        if (!BingoBridge.gameId().equals(runtime.data.utilityGame)) {
            runtime.data.utilityGame = BingoBridge.gameId(); runtime.data.utilityTicks = 0; runtime.data.teamSeals.clear(); frozen.clear();
            runtime.data.teamTeleportReadyAt.clear();
            runtime.data.eliminatedPlayers.clear();
        }
    }
    public void tick() {
        checkRound();
        if (BingoBridge.phase().equals("PLAYING")) runtime.data.utilityTicks++;
        runtime.data.teamSeals.values().forEach(seals -> seals.values().removeIf(until -> until <= runtime.data.utilityTicks));
        runtime.data.teamTeleportReadyAt.values().removeIf(until -> until <= runtime.data.utilityTicks);
    }
    private static String key(Object card, Object objective) { return call(card, "getId") + "/" + call(objective, "getId"); }
    public long remaining(String team, Object card, Object objective) {
        String prefix = key(card, objective) + "/";
        long until = runtime.data.teamSeals.getOrDefault(team, Map.of()).entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix) && entry.getKey().indexOf('/', prefix.length()) < 0)
                .mapToLong(Map.Entry::getValue).max().orElse(0);
        return Math.max(0, until - runtime.data.utilityTicks);
    }
    private long remainingSlot(String team, Object card, Object objective, int slot) {
        return Math.max(0, runtime.data.teamSeals.getOrDefault(team, Map.of()).getOrDefault(key(card, objective) + "/" + slot, 0L) - runtime.data.utilityTicks);
    }
    public void seal(String team, Object card, int slot, int seconds) {
        Object objective = map(card, "getObjectives").get(call(list(card, "getEntries").get(slot), "getObjectiveId"));
        runtime.data.teamSeals.computeIfAbsent(team, ignored -> new HashMap<>()).merge(key(card, objective) + "/" + slot, runtime.data.utilityTicks + seconds * 20L, Math::max);
    }
    public boolean sealed(Object objective, String team) {
        Object card = BingoBridge.activeCard(team);
        return card != null && remaining(team, card, objective) > 0;
    }
    public void before(Object card) {
        frozen.clear();
        Set<String> teams = new HashSet<>(runtime.data.teamSeals.keySet());
        if (runtime.data.hardcore) for (Object team : BingoBridge.teams()) teams.add(BingoBridge.teamId(team));
        if (teams.isEmpty()) return;
        for (Object objective : map(card, "getObjectives").values()) {
            var snapshots = new ArrayList<Frozen>();
            for (String team : teams) {
                if (!(runtime.data.hardcore && runtime.teamEliminated(team)) && (runtime.enabled() || remaining(team, card, objective) <= 0)) continue;
                Set<UUID> players = BingoBridge.players(team);
                Map<String, Map<Object, Object>> values = new HashMap<>();
                for (String property : List.of("Players", "PlayersHolding", "TeamsAchieved", "TeamsLost", "TeamsProgress")) {
                    Map<Object, Object> selected = new HashMap<>();
                    map(objective, "get" + property).forEach((k, v) -> { if (matches(property, k, team, players)) selected.put(k, v); });
                    values.put(property, selected);
                }
                snapshots.add(new Frozen(team, players, values));
            }
            if (!snapshots.isEmpty()) frozen.put(objective, snapshots);
        }
    }
    private static boolean matches(String property, Object key, String team, Set<UUID> players) {
        return property.startsWith("Players") ? players.contains(key) : team.equals(teamKeyId(key));
    }
    public void after() {
        frozen.forEach((objective, snapshots) -> snapshots.forEach(snapshot -> snapshot.values.forEach((property, old) -> {
            Map<Object, Object> current = map(objective, "get" + property);
            current.keySet().removeIf(key -> matches(property, key, snapshot.team, snapshot.players)); current.putAll(old);
        })));
        frozen.clear();
    }
    public Object score(Object card, Object team) {
        String id = BingoBridge.teamId(team);
        if (runtime.data.teamSeals.getOrDefault(id, Map.of()).isEmpty()) return null;
        boolean[] achieved = new boolean[25]; boolean sealed = false;
        var entries = list(card, "getEntries"); var objectives = map(card, "getObjectives");
        for (int i = 0; i < 25; i++) {
            Object objective = objectives.get(call(entries.get(i), "getObjectiveId"));
            boolean locked = remainingSlot(id, card, objective, i) > 0; sealed |= locked;
            achieved[i] = !locked && (boolean) call(objective, "hasTeamAchieved", id);
        }
        if (!sealed) return null;
        int items = 0, lines = 0; for (boolean value : achieved) if (value) items++;
        if (call(call(card, "getOptions"), "getGoal").getClass().getSimpleName().equals("Lines"))
            for (int[] line : dev.yksir.bingomanhunt.core.ManhuntMatch.lineSlots()) if (Arrays.stream(line).allMatch(i -> achieved[i])) lines++;
        return construct("me.jfenn.bingo.common.team.TeamScore", new Class<?>[]{int.class, int.class, int.class}, items, lines, call(team, "countCards"));
    }
    public Map<String, long[]> view() {
        Map<String, long[]> result = new HashMap<>();
        for (String team : runtime.data.teamSeals.keySet()) {
            Object card = BingoBridge.activeCard(team); if (card == null) continue;
            long[] seconds = new long[25]; var entries = list(card, "getEntries"); var objectives = map(card, "getObjectives");
            for (int i = 0; i < 25; i++) seconds[i] = (remainingSlot(team, card, objectives.get(call(entries.get(i), "getObjectiveId")), i) + 19) / 20;
            result.put(team, seconds);
        }
        return result;
    }
}
