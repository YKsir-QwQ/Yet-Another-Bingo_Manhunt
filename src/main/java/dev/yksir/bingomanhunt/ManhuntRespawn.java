package dev.yksir.bingomanhunt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import dev.yksir.bingomanhunt.core.SpawnRing;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Individual death respawns; never changes either team's initial spawnpoint. */
public final class ManhuntRespawn {
    private static final Queue<Runnable> pending = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private ManhuntRespawn() {}
    public static void tick() { Runnable task; while ((task = pending.poll()) != null) task.run(); }
    public static void clear() { pending.clear(); }
    /** Use the same waiting area as the pregame. Recheck after delayed respawn and reconnect callbacks. */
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
    public static void afterRespawn(ServerPlayer player, boolean alive) {
        var runtime = ManhuntRuntime.current();
        if (alive || runtime == null || !runtime.data.hunterRespawnNearPrey || !runtime.hunter(player)) return;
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
