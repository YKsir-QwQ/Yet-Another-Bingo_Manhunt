package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Keeps Bingo's safe-spawn search and chunk tickets, selecting a dimension for each faction. */
public final class ManhuntSpawns {
    private static Object attached;
    private ManhuntSpawns() {}
    public static void attach(Object service) { attached = service; }
    public static void detach() { attached = null; }
    public static boolean active() { return ManhuntRuntime.current() != null && ManhuntRuntime.current().enabled(); }
    public static Object service() {
        if (attached == null) throw new IllegalStateException("Bingo 出生服务尚未初始化");
        return attached;
    }
    public static List<String> dimensions() {
        if (!BingoBridge.available() || attached == null) return List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");
        return ((Collection<?>) call(field(service(), "serverWorldFactory"), "listWorlds")).stream()
                .map(w -> call(w, "getIdentifier").toString()).filter(id -> !id.equals(BingoAccess.staticCall("me.jfenn.bingo.common.ConstantsKt", "getLOBBY_WORLD_IDENTIFIER"))).sorted().toList();
    }
    public static void resetTeam(String id) {
        Object team = BingoBridge.team(id);
        if (team == null) return;
        Object ticket = call(team, "getSpawnpointTicket");
        if (ticket != null) call(ticket, "close");
        call(team, "setSpawnpointTicket", (Object) null);
        call(team, "setSpawnpointFuture", (Object) null);
        call(team, "setSpawnpoint", (Object) null);
    }
    public static Object worldForTeam(Object service, Object team) {
        if (!active() || team == null) return call(service, "getSpawnDimension");
        return configuredWorld(service, team, ManhuntRuntime.current().data);
    }
    static Object configuredWorld(Object service, Object team, ManhuntRuntime.Saved data) {
        String id = BingoBridge.teamId(team).equals(BingoBridge.HUNTERS) ? data.hunterDimension : data.preyDimension;
        for (Object world : (Collection<?>) call(field(service, "serverWorldFactory"), "listWorlds"))
            if (id.equals(call(world, "getIdentifier"))) return world;
        throw new IllegalStateException("出生维度不存在：" + id);
    }
    public static Object worldForPlayer(Object service, Object player) {
        return worldForTeam(service, call(field(service, "teamService"), "getPlayerTeam", player));
    }
    @SuppressWarnings("unchecked")
    public static CompletableFuture<Void> createSpawnpoints(Object service) {
        return createSpawnpoints(service, ManhuntRuntime.current().data);
    }
    @SuppressWarnings("unchecked")
    static CompletableFuture<Void> createSpawnpoints(Object service, ManhuntRuntime.Saved settings) {
        Object factory = field(service, "serverWorldFactory");
        Executor executor = (Executor) field(service, "serverTaskExecutor");
        int distance = (int) call(field(service, "options"), "getSpawnDistance");
        Map<String, List<Object>> groups = new LinkedHashMap<>();
        for (Object team : BingoBridge.teams()) if (!((Collection<?>) call(team, "getPlayers")).isEmpty()) {
            String id = call(configuredWorld(service, team, settings), "getIdentifier").toString();
            groups.computeIfAbsent(id, key -> new ArrayList<>()).add(team);
        }
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (List<Object> teams : groups.values()) {
            Object world = configuredWorld(service, teams.getFirst(), settings);
            Object spread = call(field(service, "spreadPlayersFactory"), "forWorld", world, call(factory, "getSeed"));
            // SpreadPlayers already owns timeout handling and per-team futures. A zero distance shares one spawn.
            CompletableFuture<Map<Object, Object>> future;
            if (distance <= 0) {
                Object chunk = construct("me.jfenn.bingo.platform.block.ChunkPosition", new Class<?>[]{int.class, int.class}, 0, 0);
                var single = (CompletableFuture<Object>) call(spread, "findSpawnPosAsync", chunk);
                for (Object team : teams) call(team, "setSpawnpointFuture", single);
                future = single.thenApply(pos -> {
                    Map<Object, Object> positions = new HashMap<>();
                    for (Object team : teams) positions.put(call(team, "getKey"), pos);
                    return positions;
                });
            } else future = (CompletableFuture<Map<Object, Object>>) call(spread, "spreadAsync", teams, distance);
            futures.add(future.thenAcceptAsync(positions -> positions.forEach((key, pos) -> {
                Object team = BingoBridge.team(key instanceof String id ? id : call(key, "getId").toString());
                if (team != null) call(service, "onSpawnpointUpdated", team, pos);
            }), executor));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }
    /** Preload the required chunk in both selected dimensions before native loading completes. */
    public static Object preloadWorld(Object service) {
        Object original = call(service, "getSpawnDimension");
        if (!active()) return original;
        Map<String, Object> worlds = new LinkedHashMap<>();
        for (String id : List.of(BingoBridge.HUNTERS, BingoBridge.PREY)) {
            Object team = BingoBridge.team(id);
            if (team != null) { Object world = worldForTeam(service, team); worlds.put(call(world, "getIdentifier").toString(), world); }
        }
        if (worlds.size() <= 1) return worlds.isEmpty() ? original : worlds.values().iterator().next();
        try {
            Class<?> type = Class.forName("me.jfenn.bingo.platform.IServerWorld");
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
                if (method.getName().equals("getChunkAsync")) {
                    var futures = worlds.values().stream().map(w -> (CompletableFuture<?>) call(w, "getChunkAsync", args[0])).toList();
                    return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenApply(v -> futures.getFirst().join());
                }
                try { return method.invoke(original, args); }
                catch (InvocationTargetException e) { throw e.getCause(); }
            });
        } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }
}
