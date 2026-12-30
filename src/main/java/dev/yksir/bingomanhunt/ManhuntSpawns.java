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
        if (attached == null) throw new IllegalStateException("bingo_manhunt.error.spawn_service");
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
        String id = BingoBridge.teamId(team).equals(BingoBridge.HUNTERS) && !data.spawnRange.equals("same") ? data.hunterDimension : data.preyDimension;
        for (Object world : (Collection<?>) call(field(service, "serverWorldFactory"), "listWorlds"))
            if (id.equals(call(world, "getIdentifier"))) return world;
        throw new IllegalStateException("bingo_manhunt.error.dimension");
    }
    public static Object worldForPlayer(Object service, Object player) {
        return worldForTeam(service, call(field(service, "teamService"), "getPlayerTeam", player));
    }
    @SuppressWarnings("unchecked")
    public static CompletableFuture<Void> createSpawnpoints(Object service) {
        return createSpawnpoints(service, ManhuntRuntime.current().data).whenCompleteAsync((v, error) -> {
            if (error != null) BingoBridge.abortSpawn(error);
        }, (Executor) field(service, "serverTaskExecutor"));
    }
    @SuppressWarnings("unchecked")
    static CompletableFuture<Void> createSpawnpoints(Object service, ManhuntRuntime.Saved settings) {
        Object factory = field(service, "serverWorldFactory");
        Executor executor = (Executor) field(service, "serverTaskExecutor");
        Object prey = BingoBridge.team(BingoBridge.PREY), hunters = BingoBridge.team(BingoBridge.HUNTERS);
        if (prey == null || hunters == null) return CompletableFuture.failedFuture(new IllegalStateException("bingo_manhunt.error.spawn_teams"));
        long seed = (long) call(factory, "getSeed");
        Object preyWorld = configuredWorld(service, prey, settings), hunterWorld = configuredWorld(service, hunters, settings);
        Object preySearch = call(field(service, "spreadPlayersFactory"), "forWorld", preyWorld, seed);
        Object hunterSearch = call(field(service, "spreadPlayersFactory"), "forWorld", hunterWorld, seed + 31);
        Object origin = construct("me.jfenn.bingo.platform.block.ChunkPosition", new Class<?>[]{int.class, int.class}, 0, 0);
        CompletableFuture<Object> preyFuture = ((CompletableFuture<Object>) call(preySearch, "findSpawnPosAsync", origin)).orTimeout(60, TimeUnit.SECONDS);
        var range = dev.yksir.bingomanhunt.core.SpawnRing.Preset.from(settings.spawnRange);
        CompletableFuture<Object> hunterFuture = preyFuture.thenComposeAsync(pos -> range == dev.yksir.bingomanhunt.core.SpawnRing.Preset.SAME
                ? CompletableFuture.completedFuture(pos) : hunterSpawn(hunterSearch, hunterWorld, pos, seed, executor, range), executor);
        call(prey, "setSpawnpointFuture", preyFuture); call(hunters, "setSpawnpointFuture", hunterFuture);
        return preyFuture.thenAcceptAsync(pos -> call(service, "onSpawnpointUpdated", prey, pos), executor)
                .thenCombine(hunterFuture.thenAcceptAsync(pos -> call(service, "onSpawnpointUpdated", hunters, pos), executor), (a, b) -> null);
    }
    @SuppressWarnings("unchecked")
    private static CompletableFuture<Object> hunterSpawn(Object search, Object world, Object prey, long seed, Executor executor, dev.yksir.bingomanhunt.core.SpawnRing.Preset range) {
        return searchRing(search, world, prey, seed, executor, range.min, range.max);
    }
    static CompletableFuture<Object> respawnPoint(Object service, Object world, Object center, long seed) {
        Object search = call(field(service, "spreadPlayersFactory"), "forWorld", world, seed);
        return searchRing(search, world, center, seed, (Executor) field(service, "serverTaskExecutor"),
                dev.yksir.bingomanhunt.core.SpawnRing.RESPAWN_MIN, dev.yksir.bingomanhunt.core.SpawnRing.RESPAWN_MAX);
    }
    @SuppressWarnings("unchecked")
    private static CompletableFuture<Object> searchRing(Object search, Object world, Object prey, long seed, Executor executor, int min, int max) {
        int x = (int) call(prey, "getX"), z = (int) call(prey, "getZ");
        boolean exact = min == max;
        var chunks = (exact ? dev.yksir.bingomanhunt.core.SpawnRing.exactPoints(x, z, seed)
                : dev.yksir.bingomanhunt.core.SpawnRing.candidates(x, z, seed, min, max).stream()
                    .map(chunk -> new dev.yksir.bingomanhunt.core.SpawnRing.Point(chunk.x() * 16 + 8, chunk.z() * 16 + 8)).toList()).iterator();
        CompletableFuture<Object> result = new CompletableFuture<>();
        class Search implements Runnable {
            boolean accept(Object chunk, Object loaded, dev.yksir.bingomanhunt.core.SpawnRing.Point requested) {
                Object pos;
                if (exact) pos = exactSpawn(search, world, loaded, requested.x(), requested.z());
                else {
                    Object attempt = call(search, "processChunk", chunk, loaded);
                    if (!attempt.getClass().getSimpleName().equals("Success")) return false;
                    pos = call(attempt, "getResult");
                }
                if (pos == null || !dev.yksir.bingomanhunt.core.SpawnRing.safeDistance(x, z, (int) call(pos, "getX"), (int) call(pos, "getZ"), min, max)) return false;
                result.complete(pos); return true;
            }
            public void run() {
                try {
                    while (!result.isDone() && chunks.hasNext()) {
                        var candidate = chunks.next();
                        Object chunk = construct("me.jfenn.bingo.platform.block.ChunkPosition", new Class<?>[]{int.class, int.class}, Math.floorDiv(candidate.x(), 16), Math.floorDiv(candidate.z(), 16));
                        if (!call(search, "processChunkCoords", chunk).getClass().getSimpleName().equals("Success")) continue;
                        CompletableFuture<Object> loaded = (CompletableFuture<Object>) call(world, "getChunkAsync", chunk);
                        if (loaded.isDone()) { if (accept(chunk, loaded.join(), candidate)) return; }
                        else {
                            loaded.whenCompleteAsync((value, error) -> {
                                try {
                                    if (error != null) result.completeExceptionally(error);
                                    else if (!result.isDone() && !accept(chunk, value, candidate)) run();
                                } catch (RuntimeException e) { result.completeExceptionally(e); }
                            }, executor);
                            return;
                        }
                    }
                    if (!result.isDone()) result.completeExceptionally(new IllegalStateException("bingo_manhunt.error.spawn_safe"));
                } catch (RuntimeException e) { result.completeExceptionally(e); }
            }
        }
        executor.execute(new Search());
        return result.orTimeout(60, TimeUnit.SECONDS);
    }
    private static Object exactSpawn(Object search, Object world, Object chunk, int x, int z) {
        if (chunk == null) return null;
        if (Math.floorMod(x, 16) == 0 || Math.floorMod(x, 16) == 15 || Math.floorMod(z, 16) == 0 || Math.floorMod(z, 16) == 15) return null;
        boolean ceiling = (boolean) call(world, "getHasCeiling");
        int top;
        if (ceiling) top = (int) field(search, "logicalHeight") - 3;
        else {
            Object type = staticField("me.jfenn.bingo.platform.world.IChunkHeightmap$Type", "MOTION_BLOCKING_NO_LEAVES");
            top = (int) call(call(chunk, "getHeightmap", type), "get", Math.floorMod(x, 16), Math.floorMod(z, 16)) - 1;
        }
        int bottom = ceiling ? Math.max((int) field(search, "bottomY"), (int) field(search, "seaLevel")) : top;
        for (int y = top; y >= bottom; y--) {
            Object ground = construct("me.jfenn.bingo.platform.block.BlockPosition", new Class<?>[]{int.class, int.class, int.class}, x, y, z);
            if (!(boolean) call(search, "isValidSpawn", chunk, ground)) continue;
            boolean safe = true;
            for (int dx = -1; dx <= 1 && safe; dx++) for (int dz = -1; dz <= 1 && safe; dz++)
                safe = (boolean) call(search, "isValidSpawn", chunk, call(ground, "move", dx, 0, dz));
            if (!safe) continue;
            Object feet = call(ground, "up");
            if (!(boolean) call(field(search, "invalidSpawnBiomes"), "contains", call(world, "getBiome", feet))) return feet;
        }
        return null;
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
