package dev.yksir.bingospectator;

import dev.yksir.bingospectator.core.SpectatorPolicy;
import java.lang.reflect.Method;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

/** Optional, read-only adapter. Keep offline teammates in the roster until the game marks them dead. */
final class SpectatorRoster {
    private static final SpectatorRoster VANILLA = new SpectatorRoster(null, Set.of());
    private static final SpectatorRoster PASSIVE = new SpectatorRoster(Map.of(), Set.of());
    private static final boolean HAS_MANHUNT = FabricLoader.getInstance().isModLoaded("bingo_manhunt");
    private static int cachedTick;
    private static SpectatorRoster cached;
    private static boolean reported;
    private static Bridge bridge;
    private final Map<UUID, String> teams;
    private final Set<UUID> eliminated;

    private SpectatorRoster(Map<UUID, String> teams, Set<UUID> eliminated) {
        this.teams = teams;
        this.eliminated = eliminated;
    }
    boolean allows(UUID viewer, UUID target) {
        return teams == null || SpectatorPolicy.allowed(viewer, target, teams, eliminated, true);
    }
    boolean active() { return this != PASSIVE; }
    static void reset() { cached = null; reported = false; }
    private static void failure(Throwable ex) {
        if (!reported) SpectatorMod.LOG.warn("Cannot verify Manhunt roster, disabling spectator access", ex);
        reported = true;
    }
    static boolean waiting(UUID viewer) {
        if (!HAS_MANHUNT) return false;
        try {
            if (bridge == null) bridge = new Bridge();
            Object runtime = bridge.current.invoke(null);
            return runtime != null && (boolean) bridge.outOfPlay.invoke(runtime, viewer);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            failure(ex);
            return false;
        }
    }
    // Rebuild once on the server thread after each simulation tick before sending personal data.
    static void invalidate() { cached = null; }
    static SpectatorRoster current(MinecraftServer server) {
        if (!HAS_MANHUNT) return VANILLA;
        if (cached != null && cachedTick == server.getTickCount()) return cached;
        cachedTick = server.getTickCount();
        try {
            if (bridge == null) bridge = new Bridge();
            cached = bridge.read();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            failure(ex);
            cached = PASSIVE;
        }
        return cached;
    }
    private static final class Bridge {
        final Method current, outOfPlay, eliminated, phase, state, teams, teamId, players;
        Bridge() throws ReflectiveOperationException {
            var runtime = Class.forName("dev.yksir.bingomanhunt.ManhuntRuntime");
            var bingo = Class.forName("dev.yksir.bingomanhunt.BingoBridge");
            current = runtime.getMethod("current");
            outOfPlay = runtime.getMethod("outOfPlay", UUID.class);
            eliminated = runtime.getMethod("eliminated", UUID.class);
            phase = bingo.getMethod("phase");
            state = bingo.getMethod("state");
            teams = bingo.getMethod("teams");
            teamId = bingo.getMethod("teamId", Object.class);
            players = bingo.getMethod("players", String.class);
        }
        SpectatorRoster read() throws ReflectiveOperationException {
            Object runtime = current.invoke(null);
            String stage = (String) phase.invoke(null);
            if (runtime == null || "UNINITIALIZED".equals(stage)) return VANILLA;
            Object game = state.invoke(null);
            if (!(boolean) game.getClass().getMethod("isLobbyMode").invoke(game)) return VANILLA;
            // Lobby, countdown and results belong to Bingo. Do not lock cameras in these phases.
            if (!"PLAYING".equals(stage)) return PASSIVE;
            var roster = new HashMap<UUID, String>();
            var dead = new HashSet<UUID>();
            for (Object team : (Collection<?>) teams.invoke(null)) {
                String id = (String) teamId.invoke(null, team);
                for (Object item : (Collection<?>) players.invoke(null, id)) {
                    UUID player = (UUID) item;
                    roster.put(player, id);
                    if ((boolean) eliminated.invoke(runtime, player) || (boolean) outOfPlay.invoke(runtime, player))
                        dead.add(player);
                }
            }
            return new SpectatorRoster(roster, dead);
        }
    }
}
