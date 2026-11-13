package dev.yksir.bingomanhunt;

import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ManhuntRuntime {
    private static ManhuntRuntime current;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static ManhuntRuntime current() { return current; }
    public static final class Saved {
        int schema = 1;
        public boolean enabled;
        public boolean showTrackingBar = true;
        public String hunterDifficulty = "easy", preyDifficulty = "easy";
        UUID game;
        Set<UUID> hunters, prey;
        ManhuntMatch.Snapshot snapshot;
    }
    public record Target(String id, String name, boolean online) {}
    public record View(boolean enabled, boolean showTrackingBar, String phase, String role, String tracking, List<Target> targets,
                       long[] seals, boolean[] completed, boolean openSelector, boolean openLobby) {}
    public final MinecraftServer server;
    public Saved data;
    public ManhuntMatch match;
    private final Path path;
    private final Map<UUID, Integer> requestTicks = new HashMap<>();
    private boolean ending;
    private int lastSave;
    private ManhuntRuntime(MinecraftServer server) {
        this.server = server;
        path = server.getWorldPath(LevelResource.ROOT).resolve("bingo-manhunt.json");
        data = new Saved();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                data = Objects.requireNonNull(GSON.fromJson(reader, Saved.class));
                if (data.schema != 1) throw new IOException("Unsupported Manhunt save version");
            } catch (IOException | RuntimeException e) { throw new IllegalStateException("Cannot read " + path, e); }
        }
    }
    public static void start(MinecraftServer server) { current = new ManhuntRuntime(server); }
    public static void stop() { if (current != null) current.save(); current = null; BingoBridge.detach(); LobbyTrackingOption.detach(); }
    public boolean enabled() { return data.enabled; }
    public void enable() {
        if (!BingoBridge.lobby()) throw new IllegalStateException("请先进入 Bingo 大厅");
        if (data.enabled) return;
        data.enabled = true;
        BingoBridge.configureCards();
        LobbyTrackingOption.refreshExistingMenu();
        BingoBridge.optionsChanged();
        save();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, false);
    }
    public void openLobby(ServerPlayer player) {
        if (!enabled() || !BingoBridge.lobby()) throw new IllegalStateException("请先进入猎人游戏大厅");
        send(player, false, true);
    }
    public void tick() {
        if (!enabled() || !BingoBridge.available()) return;
        String phase = BingoBridge.phase();
        if (phase.equals("PREGAME")) {
            if (match != null) { match = null; data.snapshot = null; data.game = null; ending = false; }
            // Restore the selected mode when reopening a saved Bingo lobby.
            if (BingoBridge.cards().size() != 2) BingoBridge.configureCards();
        } else if (phase.equals("PLAYING")) {
            ensureMatch();
            if (match.winner() == ManhuntMatch.Winner.HUNTERS && !ending) {
                ending = true; BingoBridge.huntersWin(); return;
            }
            // Handle deaths before the next objective tick; disconnected players remain alive.
            for (UUID id : match.livingPrey()) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && !p.isAlive()) died(p);
            }
            if (!ending) match.tick();
            for (UUID id : match.eliminated()) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && p.isAlive()) p.setGameMode(GameType.SPECTATOR);
            }
            for (UUID id : match.hunters()) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && p.isAlive()) { ensureCompass(p); updateCompass(p); }
            }
        } else if (phase.equals("POSTGAME")) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) removeCompass(p);
        }
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false);
        }
        if (server.getTickCount() - lastSave >= 100) { save(); lastSave = server.getTickCount(); }
    }
    public void ensureMatch() {
        if (match != null && BingoBridge.gameId().equals(data.game)) return;
        Set<UUID> hunters = BingoBridge.players(BingoBridge.HUNTERS), prey = BingoBridge.players(BingoBridge.PREY);
        match = new ManhuntMatch(hunters, prey);
        if (BingoBridge.gameId().equals(data.game) && data.snapshot != null
                && hunters.equals(data.hunters) && prey.equals(data.prey)) match.restore(data.snapshot);
        data.game = BingoBridge.gameId(); data.hunters = hunters; data.prey = prey; ending = false;
        BingoBridge.assignCards();
    }
    public void died(ServerPlayer player) {
        if (!enabled() || !BingoBridge.phase().equals("PLAYING")) return;
        ensureMatch();
        if (!match.die(player.getUUID())) return;
        player.setGameMode(GameType.SPECTATOR);
        server.getPlayerList().broadcastSystemMessage(Component.literal(player.getScoreboardName() + " 已被淘汰，剩余猎物：" + match.livingPrey().size()), false);
        save();
        if (match.winner() == ManhuntMatch.Winner.HUNTERS && !ending) {
            ending = true;
            BingoBridge.huntersWin();
        }
    }
    public boolean hunter(ServerPlayer p) { return enabled() && match != null && BingoBridge.phase().equals("PLAYING") && match.hunters().contains(p.getUUID()); }
    public void useCompass(ServerPlayer player) { if (hunter(player)) send(player, true); }
    public void request(ServerPlayer player, String json) {
        int now = server.getTickCount();
        if (now - requestTicks.getOrDefault(player.getUUID(), -100) < 4) return;
        requestTicks.put(player.getUUID(), now);
        try {
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            String action = obj.get("action").getAsString();
            if (action.equals("select") && hunter(player)) {
                UUID id = UUID.fromString(obj.get("target").getAsString());
                if (match.select(player.getUUID(), id)) { updateCompass(player); send(player, false); }
            } else if (action.equals("join") && BingoBridge.lobby() && enabled()) {
                String role = obj.get("role").getAsString();
                if (role.equals("hunter") || role.equals("prey")) join(player, role);
            }
        } catch (IllegalArgumentException | IllegalStateException | NullPointerException e) {
            ManhuntMod.LOG.debug("Rejected malformed Manhunt request from {}", player.getUUID());
        }
    }
    public void join(ServerPlayer player, String role) {
        if (!enabled() || !BingoBridge.lobby()) throw new IllegalStateException("只能在猎人游戏大厅选择阵营");
        String command = "join " + (role.equals("hunter") ? "red" : "blue") + " " + player.getUUID();
        // The server validates the requested role above; no client-supplied command text is executed.
        var parsed = server.getCommands().getDispatcher().parse(command, server.createCommandSourceStack());
        server.getCommands().performCommand(parsed, command);
        player.sendSystemMessage(Component.literal(role.equals("hunter") ? "已选择猎人（红队）" : "已选择猎物（蓝队）"));
    }
    public void ensureCompass(ServerPlayer player) {
        var inv = player.getInventory();
        // Offhand swaps and creative packets can bypass ordinary container clicks. Reconcile
        // the server inventory before granting a tracker, so they cannot duplicate this item.
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (i != 8 && isCompass(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        if (isCompass(inv.getItem(8))) return;
        // Do not overwrite or drop the displaced stack when all inventory slots are occupied.
        ItemStack displaced = inv.getItem(8);
        int free = -1;
        for (int i = 0; i < 36; i++) if (i != 8 && inv.getItem(i).isEmpty()) { free = i; break; }
        if (!displaced.isEmpty() && free < 0) {
            if (server.getTickCount() % 100 == 0) player.sendSystemMessage(Component.literal("请空出一个物品栏格子，以便恢复第九格追踪指南针"));
            return;
        }
        if (!displaced.isEmpty()) inv.setItem(free, displaced);
        inv.setItem(8, new ItemStack(ManhuntMod.TRACKER));
        player.inventoryMenu.broadcastChanges();
    }
    public static boolean isCompass(ItemStack stack) { return stack.is(ManhuntMod.TRACKER); }
    public static void removeCompass(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (isCompass(player.getInventory().getItem(i))) player.getInventory().setItem(i, ItemStack.EMPTY);
    }
    private void updateCompass(ServerPlayer hunter) {
        ItemStack stack = hunter.getInventory().getItem(8); if (!isCompass(stack)) return;
        UUID id = match.target(hunter.getUUID());
        ServerPlayer target = id == null ? null : server.getPlayerList().getPlayer(id);
        if (target == null || !match.livingPrey().contains(id)) { stack.remove(DataComponents.LODESTONE_TRACKER); return; }
        stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
                Optional.of(GlobalPos.of(target.level().dimension(), target.blockPosition())), false));
    }
    public void send(ServerPlayer player, boolean openSelector) {
        send(player, openSelector, false);
    }
    private void send(ServerPlayer player, boolean openSelector, boolean openLobby) {
        if (!ServerPlayNetworking.canSend(player, ManhuntPayload.TYPE)) return;
        String role = "spectator", tracking = "";
        var targets = new ArrayList<Target>(); long[] seals = new long[25]; boolean[] completed = new boolean[25];
        if (match != null) {
            role = match.hunters().contains(player.getUUID()) ? "hunter" : match.eliminated().contains(player.getUUID()) ? "eliminated" : match.prey().contains(player.getUUID()) ? "prey" : "spectator";
            if (role.equals("hunter")) {
                for (UUID id : match.livingPrey().stream().sorted().toList()) {
                    ServerPlayer target = server.getPlayerList().getPlayer(id);
                    targets.add(new Target(id.toString(), target == null ? id.toString().substring(0, 8) : target.getScoreboardName(), target != null));
                }
                UUID id = match.target(player.getUUID());
                ServerPlayer target = id == null ? null : server.getPlayerList().getPlayer(id);
                tracking = id == null ? "右键指南针选择猎物" : target == null ? "目标离线" : !target.level().dimension().equals(player.level().dimension())
                        ? target.getScoreboardName() + " · 不同维度" : target.getScoreboardName() + " · " + Math.round(player.distanceTo(target)) + " m";
            }
            for (int i = 0; i < 25; i++) { seals[i] = (match.remainingTicks(i) + 19) / 20; completed[i] = match.completed(ManhuntMatch.Role.PREY, i); }
        }
        ServerPlayNetworking.send(player, new ManhuntPayload(GSON.toJson(new View(enabled(), data.showTrackingBar, BingoBridge.phase(), role, tracking, targets, seals, completed, openSelector, openLobby))));
    }
    public void setTrackingBar(boolean visible) {
        if (!enabled() || !BingoBridge.lobby()) throw new IllegalStateException("只能在猎人游戏大厅修改定位栏选项");
        data.showTrackingBar = visible;
        save();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, false);
    }
    public void save() {
        if (match != null) data.snapshot = match.snapshot();
        try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling("bingo-manhunt.json.tmp");
            Files.writeString(temp, GSON.toJson(data));
            try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { throw new UncheckedIOException("Could not save Manhunt state", e); }
    }
}
