package dev.yksir.bingomanhunt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import dev.yksir.bingomanhunt.core.SpawnRing;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Individual death respawns; never changes either team's initial spawnpoint. */
public final class ManhuntRespawn {
    private static final Queue<Runnable> pending = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private ManhuntRespawn() {}
    public static void tick() {
        Runnable task;
        while ((task = pending.poll()) != null) task.run();
        // PLAYING is already covered by ManhuntRuntime.tick. A reconnect can also land in the
        // old lobby dimension while the results screen is open, before the next round starts.
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !BingoBridge.phase().equals("POSTGAME") || !ownsResults(runtime)) return;
        for (var player : runtime.server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (player.isAlive() && runtime.isParticipant(id) && runtime.eliminated(id))
                observeRound(runtime.server, player, false);
        }
    }
    public static void clear() { pending.clear(); }
    private static boolean ownsResults(ManhuntRuntime runtime) {
        return (runtime.enabled() || runtime.data.hardcore) && runtime.data.participantsLocked
                && BingoBridge.gameId().equals(runtime.data.participantsGame);
    }
    /** The last death may end the match before the client requests a respawn. Keep that
     * observer in the same world without extending any gameplay rules into the results. */
    public static ManhuntRuntime.RoundStatus respawnStatus(ManhuntRuntime runtime, UUID id) {
        if (BingoBridge.phase().equals("POSTGAME") && ownsResults(runtime)
                && runtime.isParticipant(id) && runtime.eliminated(id))
            return ManhuntRuntime.RoundStatus.ELIMINATED;
        return runtime.roundStatus(id);
    }
    /** Only unassigned players wait in the pregame area. */
    static void waitInLobby(MinecraftServer server, ServerPlayer player) {
        if (player.gameMode() != GameType.ADVENTURE) player.setGameMode(GameType.ADVENTURE);
        String lobby = me.jfenn.bingo.common.ConstantsKt.getLOBBY_WORLD_IDENTIFIER();
        if (player.level().dimension().identifier().toString().equals(lobby)) return;
        for (var level : server.getAllLevels()) {
            if (!level.dimension().identifier().toString().equals(lobby)) continue;
            Object state = BingoBridge.state();
            Object pos = call(state, "getLobbySpawnPos");
            if (pos == null) return;
            player.teleportTo(level, (int) call(pos, "getX") + 0.5, (int) call(pos, "getY"),
                    (int) call(pos, "getZ") + 0.5, Set.of(), (float) call(state, "getLobbySpawnYaw"), 0, true);
            return;
        }
    }
    /** Choose the game world before vanilla sends the respawn packet or spends a respawn anchor. */
    public static TeleportTransition observerSpawn(MinecraftServer server, ServerPlayer player,
                                                    TeleportTransition.PostTeleportTransition after) {
        String lobby = me.jfenn.bingo.common.ConstantsKt.getLOBBY_WORLD_IDENTIFIER();
        var death = player.getLastDeathLocation().filter(pos -> !pos.dimension().identifier().toString().equals(lobby)).orElse(null);
        var level = death == null ? null : server.getLevel(death.dimension());
        var pos = player.blockPosition();
        if (level != null) pos = death.pos();
        else if (player.level().dimension().identifier().toString().equals(lobby)) {
            // An older save may already be in the lobby with no recorded death position.
            level = server.overworld();
            pos = level.getRespawnData().pos();
        } else level = player.level();
        double y = Math.clamp(pos.getY(), level.getMinY(), level.getMaxY());
        return new TeleportTransition(level, new Vec3(pos.getX() + 0.5, y, pos.getZ() + 0.5), Vec3.ZERO,
                player.getYRot(), player.getXRot(), after);
    }
    /** Vanilla spectator flight. Place a new observer once, then preserve free movement across reconnects. */
    static void observeRound(MinecraftServer server, ServerPlayer player, boolean justRespawned) {
        if (!player.isSpectator() && !player.setGameMode(GameType.SPECTATOR)) return;
        String lobby = me.jfenn.bingo.common.ConstantsKt.getLOBBY_WORLD_IDENTIFIER();
        if (!justRespawned && !player.level().dimension().identifier().toString().equals(lobby)) return;
        var target = observerSpawn(server, player, TeleportTransition.DO_NOTHING);
        var pos = target.position();
        if (player.level() == target.newLevel() && player.position().equals(pos)) return;
        player.teleportTo(target.newLevel(), pos.x(), pos.y(), pos.z(), Set.of(), player.getYRot(), player.getXRot(), true);
    }
    public static void afterRespawn(ServerPlayer player, boolean alive) {
        var runtime = ManhuntRuntime.current();
        if (alive || runtime == null) return;
        if (respawnStatus(runtime, player.getUUID()) == ManhuntRuntime.RoundStatus.ELIMINATED) {
            observeRound(runtime.server, player, true);
            return;
        }
        if (!runtime.data.hunterRespawnNearPrey || !runtime.hunter(player)) return;
        UUID game = BingoBridge.gameId();
        // Run after the whole vanilla/Bingo respawn callback chain has finished.
        pending.add(() -> {
            if (!current(runtime, player, game)) return;
            player.sendOverlayMessage(Component.translatable("bingo_manhunt.respawn.searching"));
            try { find(runtime, player, game, 0); }
            catch (RuntimeException error) {
                ManhuntMod.LOG.warn("Cannot search for a hunter respawn near prey", error);
                player.sendOverlayMessage(Component.translatable("bingo_manhunt.respawn.no_safe_position"));
            }
        });
    }
    private static boolean current(ManhuntRuntime runtime, ServerPlayer player, UUID game) {
        return ManhuntRuntime.current() == runtime && runtime.hunter(player) && runtime.data.hunterRespawnNearPrey
                && game.equals(BingoBridge.gameId()) && player.isAlive()
                && runtime.server.getPlayerList().getPlayer(player.getUUID()) == player;
    }
    private static void find(ManhuntRuntime runtime, ServerPlayer player, UUID game, int attempt) {
        if (!current(runtime, player, game)) return;
        var prey = runtime.match.livingPrey().stream().map(id -> runtime.server.getPlayerList().getPlayer(id))
                .filter(Objects::nonNull).filter(ServerPlayer::isAlive).toList();
        if (prey.isEmpty()) { player.sendSystemMessage(Component.translatable("bingo_manhunt.respawn.no_target")); return; }
        ServerPlayer target = prey.get(ThreadLocalRandom.current().nextInt(prey.size()));
        var dimension = target.level().dimension();
        Object service = ManhuntSpawns.service();
        Object world = call(field(service, "serverWorldFactory"), "forWorld", target.level());
        Object center = construct("me.jfenn.bingo.platform.block.BlockPosition", new Class<?>[]{int.class, int.class, int.class},
                target.getBlockX(), target.getBlockY(), target.getBlockZ());
        ManhuntSpawns.respawnPoint(service, world, center, ThreadLocalRandom.current().nextLong())
                .whenCompleteAsync((pos, error) -> {
                    if (!current(runtime, player, game)) return;
                    ServerPlayer now = runtime.server.getPlayerList().getPlayer(target.getUUID());
                    if (error == null && now != null && now.isAlive() && runtime.match.livingPrey().contains(now.getUUID())
                            && now.level().dimension().equals(dimension)) {
                        double x = (int) call(pos, "getX") + 0.5, z = (int) call(pos, "getZ") + 0.5;
                        double distance = Math.hypot(x - now.getX(), z - now.getZ());
                        if (distance >= SpawnRing.RESPAWN_MIN && distance <= SpawnRing.RESPAWN_MAX) {
                            if (player.teleportTo(now.level(), x, (int) call(pos, "getY"), z, Set.of(), player.getYRot(), player.getXRot(), true)) return;
                        }
                    }
                    // Recheck a moving target after loading chunks; never teleport outside the requested ring.
                    if (attempt < 2) find(runtime, player, game, attempt + 1);
                    else {
                        if (error != null) ManhuntMod.LOG.warn("No safe hunter respawn near prey", error);
                        player.sendSystemMessage(Component.translatable("bingo_manhunt.respawn.no_safe_position"));
                    }
                }, runtime.server);
    }
}
