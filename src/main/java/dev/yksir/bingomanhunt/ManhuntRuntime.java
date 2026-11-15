package dev.yksir.bingomanhunt;

import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.BingoDifficulty;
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
    private static int clientCompassIndex = 8;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static ManhuntRuntime current() { return current; }
    public static final class Saved {
        int schema = 1;
        public boolean enabled;
        String normalOptions;
        String rulesOptions;
        Boolean locatorBar;
        public boolean dizzy;
        public boolean preyFreeRespawn;
        public boolean hunterRespawnNearPrey;
        public boolean teamTeleport;
        public boolean hardcore;
        boolean hardcoreAllOut;
        String hardcoreAllOutWinner;
        public boolean attachSpectating;
        public String spectatorMode;
        public int offlineDeathMinutes = 5;
        Map<UUID, Long> offlineTicks = new HashMap<>();
        Map<UUID, String> participantNames = new HashMap<>();
        Set<UUID> pendingOfflineDeaths = new HashSet<>();
        Set<UUID> eliminatedPlayers = new HashSet<>();
        public boolean teamChest;
        public int teamChestSize = 9;
        UUID utilityGame;
        long utilityTicks;
        Map<String, Long> teamTeleportReadyAt = new HashMap<>();
        Map<String, Map<String, Long>> teamSeals = new HashMap<>();
        UUID chestGame;
        public Map<String, List<String>> chestContents = new HashMap<>();
        UUID participantsGame;
        boolean participantsLocked;
        Set<UUID> participants = new HashSet<>();
        public int hunterCards = 2, preyCards = 1;
        public String hunterGoal = ManhuntGoals.HUNTER, preyGoal = ManhuntGoals.PREY;
        public int shuffleMinutes = 10;
        public int sealSeconds = 300, compassSlot = 9;
        public boolean sealSingle = true, sealLines = true;
        public String spawnRange = "200_400";
        public String hunterDifficulty = "easy", preyDifficulty = "easy";
        public String hunterDimension = "minecraft:overworld", preyDimension = "minecraft:overworld";
        public List<String> hunterItems = new ArrayList<>(ManhuntLoadout.DEFAULT_HUNTER_ITEMS), preyItems = new ArrayList<>(ManhuntLoadout.DEFAULT_PREY_ITEMS);
        public int loadoutDefaultsVersion;
        public List<Integer> hunterCounts, preyCounts;
        List<String> hunterObjectives, preyObjectives;
        UUID hunterCard, preyCard;
        UUID game;
        UUID kitGame;
        Set<UUID> kitGranted = new HashSet<>();
        Set<UUID> hunters, prey;
        ManhuntMatch.Snapshot snapshot;
        void upgradeDefaultLoadout() {
            if (loadoutDefaultsVersion >= 3) return;
            if (hunterItems == null || (loadoutDefaultsVersion < 1 && hunterItems.isEmpty())) hunterItems = new ArrayList<>(ManhuntLoadout.DEFAULT_HUNTER_ITEMS);
            preyItems = new ArrayList<>(ManhuntLoadout.upgradePreyDefaults(preyItems, loadoutDefaultsVersion));
            if (sealSeconds == 120) sealSeconds = 300;
            loadoutDefaultsVersion = 3;
        }
    }
    public record Target(String id, String name, boolean online) {}
    public record View(boolean enabled, boolean showTrackingBar, boolean lobby, boolean mayConfigure, String phase,
                       String hunterDifficulty, String preyDifficulty, String role, String tracking, List<Target> targets,
                       long[] seals, boolean[] completed, boolean openSelector, boolean openOptions, String configTab,
                       String hunterDimension, String preyDimension, List<String> hunterItems, List<String> preyItems, List<String> dimensions, List<Integer> hunterCounts, List<Integer> preyCounts, boolean dizzy, int shuffleMinutes,
                       int sealSeconds, boolean sealSingle, boolean sealLines, int compassSlot, String spawnRange, int preyCompletedCount, int preyLineCount, boolean preyFreeRespawn, boolean hunterRespawnNearPrey,
                       boolean teamTeleport, List<Target> teammates, long[] hunterSeals, int hunterCards, int preyCards,
                       boolean teamChest, int teamChestSize, boolean chestAvailable, List<Target> spectatorTargets, String cameraTarget,
                       String hunterGoal, String preyGoal, Map<String, long[]> teamSeals, boolean hardcore, boolean cameraLocked,
                       boolean attachSpectating, boolean spectator, String spectatorMode, int offlineDeathMinutes, int teamTeleportCooldownSeconds) {}
    public final MinecraftServer server;
    public Saved data;
    public ManhuntMatch match;
    public final ManhuntTeamChests chests;
    public final BingoTeamSeals teamSeals;
    private final Path path;
    private record RequestKey(UUID player, String action) {}
    private final Map<RequestKey, Integer> requestTicks = new HashMap<>();
    public String lobbyTab = "root";
    public final Map<String, List<Integer>> tierDrafts = new HashMap<>();
    public final Map<String, Integer> cardDrafts = new HashMap<>();
    private boolean ending;
    private int lastSave;
    private String rememberedProfile;
    public final Set<UUID> joinedPlayers = new HashSet<>();
    private ManhuntRuntime(MinecraftServer server) {
        this.server = server;
        chests = new ManhuntTeamChests(this);
        teamSeals = new BingoTeamSeals(this);
        path = server.getWorldPath(LevelResource.ROOT).resolve("bingo-manhunt.json");
        data = new Saved();
        data.hunterDifficulty = ManhuntDefaults.get().hunterDifficulty;
        data.preyDifficulty = ManhuntDefaults.get().preyDifficulty;
        data.dizzy = ManhuntDefaults.get().dizzy;
        data.preyFreeRespawn = ManhuntDefaults.get().preyFreeRespawn;
        data.hunterRespawnNearPrey = ManhuntDefaults.get().hunterRespawnNearPrey;
        data.teamTeleport = ManhuntDefaults.get().teamTeleport;
        data.hardcore = ManhuntDefaults.get().hardcore;
        data.attachSpectating = ManhuntDefaults.get().attachSpectating;
        data.spectatorMode = ManhuntDefaults.get().spectatorMode;
        data.offlineDeathMinutes = ManhuntDefaults.get().offlineDeathMinutes;
        data.teamChest = ManhuntDefaults.get().teamChest; data.teamChestSize = ManhuntDefaults.get().teamChestSize;
        data.hunterCards = ManhuntDefaults.get().hunterCards; data.preyCards = ManhuntDefaults.get().preyCards;
        data.hunterGoal = ManhuntDefaults.get().hunterGoal; data.preyGoal = ManhuntDefaults.get().preyGoal;
        data.shuffleMinutes = ManhuntDefaults.get().shuffleMinutes;
        data.sealSeconds = ManhuntDefaults.get().sealSeconds; data.compassSlot = ManhuntDefaults.get().compassSlot;
        data.sealSingle = ManhuntDefaults.get().sealSingle; data.sealLines = ManhuntDefaults.get().sealLines;
        data.spawnRange = ManhuntDefaults.get().spawnRange;
        data.hunterDimension = ManhuntDefaults.get().hunterDimension; data.preyDimension = ManhuntDefaults.get().preyDimension;
        data.hunterItems = new ArrayList<>(ManhuntDefaults.get().hunterItems); data.preyItems = new ArrayList<>(ManhuntDefaults.get().preyItems);
        var remembered = ManhuntRules.load();
        if (remembered != null) remembered.apply(data);
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                data = Objects.requireNonNull(GSON.fromJson(reader, Saved.class));
                if (data.schema != 1) throw new IOException("Unsupported Manhunt save version");
                if (data.shuffleMinutes < 1 || data.shuffleMinutes > 1440) data.shuffleMinutes = 10;
                if (data.sealSeconds < 1 || data.sealSeconds > 3600) data.sealSeconds = 300;
                if (data.compassSlot < 1 || data.compassSlot > 9) data.compassSlot = 9;
                if (data.spawnRange == null || java.util.Arrays.stream(dev.yksir.bingomanhunt.core.SpawnRing.Preset.values()).noneMatch(p -> p.id.equals(data.spawnRange))) data.spawnRange = "200_400";
            } catch (IOException | RuntimeException e) { throw new IllegalStateException("Cannot read " + path, e); }
        }
        data.upgradeDefaultLoadout();
        if (data.offlineDeathMinutes < 1 || data.offlineDeathMinutes > 1440) data.offlineDeathMinutes = 5;
        if (!Set.of(9, 18, 27).contains(data.teamChestSize)) data.teamChestSize = 9;
        if (data.chestContents == null) data.chestContents = new HashMap<>();
        if (data.teamSeals == null) data.teamSeals = new HashMap<>();
        if (data.teamTeleportReadyAt == null) data.teamTeleportReadyAt = new HashMap<>();
        data.hunterCards = Math.max(1, data.hunterCards); data.preyCards = Math.max(1, data.preyCards);
    }
    public static void start(MinecraftServer server) { current = new ManhuntRuntime(server); }
    // Bingo deletes disposable saves during SERVER_STOPPED. Writing here would recreate their directory.
    public static void stop() { ManhuntVoiceChat.end(); current = null; ManhuntRespawn.clear(); BingoBridge.detach(); }
    public boolean isParticipant(UUID player) { return data.participants != null && data.participants.contains(player); }
    public boolean enabled() { return data.enabled; }
    public void enable() {
        BingoBridge.requireLobby();
        if (data.enabled) return;
        data.normalOptions = BingoBridge.snapshotOptions();
        data.enabled = true;
        try { restoreRules(); BingoBridge.configureCards(); }
        catch (RuntimeException e) {
            data.enabled = false;
            BingoBridge.restoreOptions(data.normalOptions);
            data.normalOptions = null;
            throw e;
        }
        rememberRules(); save();
    }
    public void setEnabled(boolean enabled) {
        BingoBridge.requireLobby();
        if (enabled == data.enabled) return;
        if (enabled) enable();
        else {
            rememberRules();
            data.enabled = false;
            try { BingoBridge.restoreOptions(data.normalOptions); }
            catch (RuntimeException e) { data.enabled = true; throw e; }
            data.normalOptions = null;
            ManhuntSpawns.resetTeam(BingoBridge.HUNTERS); ManhuntSpawns.resetTeam(BingoBridge.PREY);
            match = null; data.snapshot = null; data.game = null; ending = false;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) removeCompass(player);
            save();
        }
        lobbyTab = "root"; tierDrafts.clear(); cardDrafts.clear();
        if (enabled()) BingoBridge.refreshCards();
        BingoBridge.optionsChanged(); broadcast();
    }
    public void toggleMode(ServerPlayer player) {
        setEnabled(!enabled());
    }
    public void openOptions(ServerPlayer player) { openOptions(player, "mode"); }
    public void openOptions(ServerPlayer player, String tab) {
        BingoBridge.requireLobby();
        enable();
        lobbyTab = Set.of("hunter", "prey", "hunter_tiers", "prey_tiers", "hunter_cards", "prey_cards").contains(tab) ? tab : "root";
        BingoAccess.call(BingoBridge.state(), "setMenu", BingoAccess.singleton("me.jfenn.bingo.common.menu.MenuState$Root"));
        BingoBridge.optionsChanged(); broadcast();
    }
    public void setDifficulty(String role, String difficulty) {
        configure(Map.of(role, difficulty));
    }
    public void configure(Map<String, String> changes) {
        BingoBridge.requireLobby();
        if (!enabled() && !changes.containsKey("enabled") && !Set.of("offlineDeathMinutes", "spectatorMode", "attachSpectating", "hardcore", "teamTeleport", "teamChest", "teamChestSize").containsAll(changes.keySet())) throw new IllegalStateException("请先在大厅选择猎人游戏");
        for (var entry : changes.entrySet()) {
            if (entry.getKey().equals("offlineDeathMinutes")) {
                dev.yksir.bingomanhunt.core.OfflineDeathClock.limit(Integer.parseInt(entry.getValue()));
            } else if (entry.getKey().equals("spectatorMode")) {
                dev.yksir.bingomanhunt.core.SpectatorMode.parse(entry.getValue());
            } else if (Set.of("hunterGoal", "preyGoal").contains(entry.getKey())) {
                ManhuntGoals.validate(entry.getValue());
            } else if (entry.getKey().equals("teamChestSize")) {
                if (!Set.of(9, 18, 27).contains(Integer.parseInt(entry.getValue()))) throw new IllegalArgumentException("团队宝箱只能使用 9、18 或 27 格");
            } else if (entry.getKey().equals("spawnRange")) {
                dev.yksir.bingomanhunt.core.SpawnRing.Preset.from(entry.getValue());
            } else if (Set.of("hunterCards", "preyCards").contains(entry.getKey())) {
                if (Integer.parseInt(entry.getValue()) < 1) throw new IllegalArgumentException("棋盘数量至少为 1");
            } else if (entry.getKey().equals("shuffleMinutes")) {
                ManhuntMatch.shuffleIntervalTicks(Integer.parseInt(entry.getValue()));
            } else if (Set.of("sealSeconds", "compassSlot").contains(entry.getKey())) {
                int value = Integer.parseInt(entry.getValue()), maximum = entry.getKey().equals("sealSeconds") ? 3600 : 9;
                if (value < 1 || value > maximum) throw new IllegalArgumentException("无效的封印时长或快捷栏槽位");
            } else if (Set.of("hunterCounts", "preyCounts").contains(entry.getKey())) {
                BingoDifficulty.validate(parseCounts(entry.getValue()));
            } else if (Set.of("hunterDimension", "preyDimension").contains(entry.getKey())) {
                if (!ManhuntSpawns.dimensions().contains(entry.getValue())) throw new IllegalArgumentException("出生维度不存在：" + entry.getValue());
            } else if (Set.of("hunterItems", "preyItems").contains(entry.getKey())) {
                ManhuntLoadout.validate(server, parseItems(entry.getValue()));
            } else if (Set.of("attachSpectating", "hardcore", "dizzy", "enabled", "sealSingle", "sealLines", "preyFreeRespawn", "hunterRespawnNearPrey", "teamTeleport", "teamChest").contains(entry.getKey())) {
                if (!Set.of("true", "false").contains(entry.getValue())) throw new IllegalArgumentException("无效的开关设置");
            } else if (!Set.of("hunter", "prey").contains(entry.getKey()) || !ManhuntDefaults.DIFFICULTIES.contains(entry.getValue()))
                throw new IllegalArgumentException("无效的猎人游戏难度设置");
        }
        String hunter = changes.getOrDefault("hunter", data.hunterDifficulty), prey = changes.getOrDefault("prey", data.preyDifficulty);
        boolean regenerate = changes.keySet().stream().anyMatch(Set.of("hunter", "prey", "hunterCounts", "preyCounts")::contains);
        if (changes.containsKey("hunter") && data.hunterCounts != null) { data.hunterCounts = null; regenerate = true; }
        if (changes.containsKey("prey") && data.preyCounts != null) { data.preyCounts = null; regenerate = true; }
        if (changes.containsKey("hunterCounts")) {
            var counts = BingoDifficulty.validate(parseCounts(changes.get("hunterCounts")));
            regenerate |= !Objects.equals(counts, data.hunterCounts); data.hunterCounts = counts;
        }
        if (changes.containsKey("preyCounts")) {
            var counts = BingoDifficulty.validate(parseCounts(changes.get("preyCounts")));
            regenerate |= !Objects.equals(counts, data.preyCounts); data.preyCounts = counts;
        }
        data.hunterDifficulty = hunter; data.preyDifficulty = prey;
        if (changes.containsKey("spawnRange") && !data.spawnRange.equals(changes.get("spawnRange"))) {
            ManhuntSpawns.resetTeam(BingoBridge.HUNTERS); ManhuntSpawns.resetTeam(BingoBridge.PREY); data.spawnRange = changes.get("spawnRange");
        }
        if (changes.containsKey("hunterDimension") && !data.hunterDimension.equals(changes.get("hunterDimension"))) {
            ManhuntSpawns.resetTeam(BingoBridge.HUNTERS); data.hunterDimension = changes.get("hunterDimension");
        }
        if (changes.containsKey("preyDimension") && !data.preyDimension.equals(changes.get("preyDimension"))) {
            if (data.spawnRange.equals("same")) ManhuntSpawns.resetTeam(BingoBridge.HUNTERS);
            ManhuntSpawns.resetTeam(BingoBridge.PREY); data.preyDimension = changes.get("preyDimension");
        }
        if (changes.containsKey("hunterItems")) data.hunterItems = ManhuntLoadout.validate(server, parseItems(changes.get("hunterItems")));
        if (changes.containsKey("preyItems")) data.preyItems = ManhuntLoadout.validate(server, parseItems(changes.get("preyItems")));
        if (changes.containsKey("dizzy")) data.dizzy = Boolean.parseBoolean(changes.get("dizzy"));
        if (changes.containsKey("preyFreeRespawn")) data.preyFreeRespawn = Boolean.parseBoolean(changes.get("preyFreeRespawn"));
        if (changes.containsKey("hunterRespawnNearPrey")) data.hunterRespawnNearPrey = Boolean.parseBoolean(changes.get("hunterRespawnNearPrey"));
        if (changes.containsKey("teamTeleport")) data.teamTeleport = Boolean.parseBoolean(changes.get("teamTeleport"));
        if (changes.containsKey("hardcore")) data.hardcore = Boolean.parseBoolean(changes.get("hardcore"));
        if (changes.containsKey("offlineDeathMinutes")) data.offlineDeathMinutes = Integer.parseInt(changes.get("offlineDeathMinutes"));
        if (changes.containsKey("attachSpectating")) {
            data.attachSpectating = Boolean.parseBoolean(changes.get("attachSpectating"));
            data.spectatorMode = data.attachSpectating ? "attached" : "normal";
        }
        if (changes.containsKey("spectatorMode")) {
            var mode = dev.yksir.bingomanhunt.core.SpectatorMode.parse(changes.get("spectatorMode"));
            data.spectatorMode = mode.id; data.attachSpectating = mode.attachment();
        }
        if (changes.containsKey("teamChest")) data.teamChest = Boolean.parseBoolean(changes.get("teamChest"));
        if (changes.containsKey("teamChestSize")) data.teamChestSize = Integer.parseInt(changes.get("teamChestSize"));
        if (changes.containsKey("hunterCards")) data.hunterCards = Integer.parseInt(changes.get("hunterCards"));
        if (changes.containsKey("preyCards")) data.preyCards = Integer.parseInt(changes.get("preyCards"));
        if (changes.containsKey("hunterGoal")) data.hunterGoal = ManhuntGoals.validate(changes.get("hunterGoal"));
        if (changes.containsKey("preyGoal")) data.preyGoal = ManhuntGoals.validate(changes.get("preyGoal"));
        if (changes.containsKey("shuffleMinutes")) data.shuffleMinutes = Integer.parseInt(changes.get("shuffleMinutes"));
        if (changes.containsKey("sealSeconds")) data.sealSeconds = Integer.parseInt(changes.get("sealSeconds"));
        if (changes.containsKey("compassSlot")) data.compassSlot = Integer.parseInt(changes.get("compassSlot"));
        if (changes.containsKey("sealSingle")) data.sealSingle = Boolean.parseBoolean(changes.get("sealSingle"));
        if (changes.containsKey("sealLines")) data.sealLines = Boolean.parseBoolean(changes.get("sealLines"));
        boolean modeChanged = changes.containsKey("enabled") && Boolean.parseBoolean(changes.get("enabled")) != enabled();
        if (modeChanged) setEnabled(Boolean.parseBoolean(changes.get("enabled")));
        else if (regenerate && enabled()) { BingoBridge.configureCards(); BingoBridge.refreshCards(); }
        if (enabled() && (changes.containsKey("hunterCards") || changes.containsKey("preyCards"))) BingoBridge.useFactionCards();
        if (enabled()) BingoBridge.applyFactionGoals();
        rememberRules();
        save();
        if (!modeChanged) { BingoBridge.optionsChanged(); broadcast(); }
    }
    private static List<Integer> parseCounts(String json) {
        List<Integer> counts = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonArray().forEach(n -> counts.add(n.getAsBigDecimal().intValueExact()));
        return counts;
    }
    public List<Integer> counts(String role) {
        return role.equals("hunter") ? BingoDifficulty.effective(data.hunterDifficulty, data.hunterCounts)
                : BingoDifficulty.effective(data.preyDifficulty, data.preyCounts);
    }
    public void setCounts(String role, List<Integer> counts) { configure(Map.of(role + "Counts", GSON.toJson(BingoDifficulty.validate(counts)))); }
    public void beginTiers(ServerPlayer player, String role) {
        tierDrafts.put(role, new ArrayList<>(counts(role))); openOptions(player, role + "_tiers");
    }
    public void beginCards(ServerPlayer player, String role) {
        cardDrafts.put(role, role.equals("hunter") ? data.hunterCards : data.preyCards); openOptions(player, role + "_cards");
    }
    private static List<String> parseItems(String json) {
        List<String> items = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonArray().forEach(item -> items.add(item.getAsString()));
        return items;
    }
    public String validateRoleSettings() {
        try {
            for (String dimension : List.of(data.hunterDimension, data.preyDimension))
                if (!ManhuntSpawns.dimensions().contains(dimension)) return "出生维度不存在：" + dimension;
            ManhuntLoadout.validate(server, data.hunterItems); ManhuntLoadout.validate(server, data.preyItems);
            return null;
        } catch (IllegalArgumentException e) { return e.getMessage(); }
    }
    public void broadcast() {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, false);
    }
    public void tick() {
        if (!BingoBridge.available()) return;
        if (BingoBridge.phase().equals("PLAYING") && (!BingoBridge.gameId().equals(data.participantsGame) || !data.participantsLocked)) {
            BingoBridge.rememberParticipants();
            for (ServerPlayer player : server.getPlayerList().getPlayers())
                if (!data.participants.contains(player.getUUID())) { BingoBridge.joinSpectator(player.getUUID()); player.setGameMode(GameType.SPECTATOR); }
        }
        if (!joinedPlayers.isEmpty()) {
            for (UUID id : new HashSet<>(joinedPlayers)) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null && BingoBridge.phase().equals("PLAYING")) {
                    if (!BingoBridge.gameId().equals(data.participantsGame)) BingoBridge.rememberParticipants();
                    if (!data.participants.contains(id)) { BingoBridge.joinSpectator(id); player.setGameMode(GameType.SPECTATOR); }
                    else if (data.pendingOfflineDeaths.remove(id) && !eliminated(id)) player.kill(player.level());
                }
            }
            joinedPlayers.clear();
        }
        chests.checkRound();
        teamSeals.tick();
        if (BingoBridge.phase().equals("PLAYING")) tickOfflinePlayers();
        if (BingoBridge.phase().equals("PLAYING")) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() && isParticipant(player.getUUID())) died(player);
                if (spectator(player.getUUID()) && player.isAlive()) {
                    player.setGameMode(GameType.SPECTATOR);
                }
                if (player.isSpectator()) ManhuntSpectating.update(player);
                if (spectatorMode().attachment() && player.isSpectator() && player.getCamera() != player && server.getTickCount() % 20 == 0)
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCameraPacket(player.getCamera()));
            }
        }
        if (server.getTickCount() % 20 == 0) ManhuntVoiceChat.tick();
        if (!enabled()) {
            if (server.getTickCount() % 20 == 0 && BingoBridge.lobby()) rememberRules();
            if (server.getTickCount() % 20 == 0) broadcast();
            if ((data.teamChest || data.teamTeleport) && server.getTickCount() - lastSave >= 100) { save(); lastSave = server.getTickCount(); }
            return;
        }
        String phase = BingoBridge.phase();
        if (phase.equals("PREGAME")) {
            if (match != null) { match = null; data.snapshot = null; data.game = null; data.hunterObjectives = null; data.preyObjectives = null; ending = false; }
            // Restore the selected mode when reopening a saved Bingo lobby.
            if (BingoBridge.cards().size() != 2) BingoBridge.configureCards();
            if (server.getTickCount() % 20 == 0) rememberRules();
        } else if (phase.equals("PLAYING")) {
            ensureMatch();
            for (ServerPlayer participant : server.getPlayerList().getPlayers())
                if (match.hunters().contains(participant.getUUID()) || match.prey().contains(participant.getUUID()))
                    ManhuntKeepItems.enforceScoringExclusion(participant.getInventory());
            if (match.winner() == ManhuntMatch.Winner.HUNTERS && !ending) {
                ending = true; BingoBridge.huntersWin(); return;
            }
            // Handle deaths before the next objective tick; disconnected players remain alive.
            for (UUID id : match.livingPrey()) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && !p.isAlive()) died(p);
            }
            if (!ending) {
                match.tick();
                if (data.dizzy && match.winner() == ManhuntMatch.Winner.NONE
                        && match.ticks() > 0 && match.ticks() % ManhuntMatch.shuffleIntervalTicks(data.shuffleMinutes) == 0) {
                    BingoBridge.shuffleCards(match); save(); broadcast();
                }
            }
            for (UUID id : match.hunters()) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && p.isAlive() && !eliminated(id)) {
                    ensureCompass(p); updateCompass(p);
                    if (server.getTickCount() % 20 == 0 && !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("coords-hud"))
                        p.sendOverlayMessage(Component.literal(ManhuntTracking.text(p)));
                }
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
        if (!BingoBridge.gameId().equals(data.game)) { data.hunterObjectives = null; data.preyObjectives = null; }
        Set<UUID> hunters = BingoBridge.players(BingoBridge.HUNTERS), prey = BingoBridge.players(BingoBridge.PREY);
        match = new ManhuntMatch(hunters, prey);
        match.configureSeals(data.sealSeconds, data.sealSingle, data.sealLines);
        match.configurePreyRespawn(data.preyFreeRespawn && !data.hardcore);
        if (BingoBridge.gameId().equals(data.game) && data.snapshot != null
                && hunters.equals(data.hunters) && prey.equals(data.prey)) match.restore(data.snapshot);
        data.game = BingoBridge.gameId(); data.hunters = hunters; data.prey = prey; ending = false;
        BingoBridge.assignCards();
    }
    public void died(ServerPlayer player) {
        if (!BingoBridge.phase().equals("PLAYING") || (!enabled() && !data.hardcore)) return;
        if (!registerDeath(player.getUUID())) return;
        player.setGameMode(GameType.SPECTATOR);
        if (player.isAlive()) ManhuntSpectating.update(player);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("bingo_manhunt.eliminated", player.getScoreboardName()), false);
        save();
        if (data.hardcore) { settleHardcoreAllOut(); return; }
        if (enabled() && match.winner() == ManhuntMatch.Winner.HUNTERS && !ending) {
            ending = true;
            BingoBridge.huntersWin();
        }
    }
    boolean registerDeath(UUID id) {
        if (enabled()) ensureMatch();
        boolean newlyEliminated = data.hardcore && isParticipant(id) && data.eliminatedPlayers.add(id);
        boolean preyDeath = enabled() && match.die(id);
        return newlyEliminated || preyDeath;
    }
    private void tickOfflinePlayers() {
        Set<UUID> online = new HashSet<>(), eliminated = new HashSet<>(data.eliminatedPlayers);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            if (isParticipant(player.getUUID())) data.participantNames.put(player.getUUID(), player.getScoreboardName());
        }
        if (enabled()) { ensureMatch(); eliminated.addAll(match.eliminated()); }
        var expired = dev.yksir.bingomanhunt.core.OfflineDeathClock.tick(data.offlineTicks, data.participants, online, eliminated, data.offlineDeathMinutes);
        for (UUID id : expired) {
            data.pendingOfflineDeaths.add(id); registerDeath(id);
            if (eliminated(id)) data.pendingOfflineDeaths.remove(id);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("bingo_manhunt.offline_death", data.participantNames.getOrDefault(id, id.toString())), false);
        }
        if (!expired.isEmpty()) { save(); settleHardcoreAllOut(); }
    }
    public boolean settleHardcoreAllOut() {
        if (!data.hardcore || ending || !BingoBridge.phase().equals("PLAYING") || !data.participantsLocked
                || !BingoBridge.gameId().equals(data.participantsGame) || data.participants.isEmpty()
                || !data.eliminatedPlayers.containsAll(data.participants)) return false;
        ending = true; data.hardcoreAllOut = true;
        BingoBridge.finishHardcoreAllOut(); save(); return true;
    }
    public void settleDeaths() {
        if (!BingoBridge.available() || !BingoBridge.phase().equals("PLAYING") || settleHardcoreAllOut()) return;
        if (data.hardcore && enabled() && match != null && match.winner() == ManhuntMatch.Winner.HUNTERS && !ending) {
            ending = true; BingoBridge.huntersWin();
        }
    }
    public boolean eliminated(UUID id) {
        return data.eliminatedPlayers.contains(id) || enabled() && match != null && BingoBridge.available()
                && BingoBridge.gameId().equals(data.game) && match.eliminated().contains(id);
    }
    public boolean spectator(UUID id) {
        if (!BingoBridge.phase().equals("PLAYING")) return false;
        if (BingoBridge.selectedSpectator(id)) return true;
        // PLAYING callbacks run before the first server tick locks the final countdown roster.
        if (!data.participantsLocked || !BingoBridge.gameId().equals(data.participantsGame)) return !participantTeams().containsKey(id);
        return eliminated(id) || !isParticipant(id);
    }
    public Map<UUID, String> participantTeams() {
        Map<UUID, String> teams = new HashMap<>();
        for (Object team : BingoBridge.teams()) for (UUID player : BingoBridge.players(BingoBridge.teamId(team))) teams.put(player, BingoBridge.teamId(team));
        return teams;
    }
    public Set<UUID> eliminatedPlayers() {
        Set<UUID> result = new HashSet<>(data.eliminatedPlayers); if (enabled() && match != null) result.addAll(match.eliminated()); return result;
    }
    public boolean teamEliminated(String team) { var members = BingoBridge.players(team); return !members.isEmpty() && members.stream().allMatch(this::eliminated); }
    public boolean spectatable(UUID viewer, UUID target) {
        var player = server.getPlayerList().getPlayer(viewer);
        return dev.yksir.bingomanhunt.core.SpectatorPolicy.allowed(viewer, target, participantTeams(), eliminatedPlayers(), player != null && player.isSpectator());
    }
    public boolean hunter(ServerPlayer p) { return enabled() && match != null && BingoBridge.phase().equals("PLAYING") && !eliminated(p.getUUID()) && match.hunters().contains(p.getUUID()); }
    public void useCompass(ServerPlayer player) { if (hunter(player)) send(player, true); }
    public static final long TEAM_TP_COOLDOWN_TICKS = 5 * 60 * 20;
    private static final class TeamTeleportCooldown extends IllegalStateException {
        final int seconds;
        TeamTeleportCooldown(int seconds) { super("团队TP冷却中，剩余 " + seconds + " 秒"); this.seconds = seconds; }
    }
    int teamTeleportCooldownSeconds(String team) {
        if (team == null || !BingoBridge.gameId().equals(data.utilityGame)) return 0;
        long remaining = Math.max(0, data.teamTeleportReadyAt.getOrDefault(team, 0L) - data.utilityTicks);
        return (int) ((remaining + 19) / 20);
    }
    int teamTeleportCooldownFor(UUID player) {
        Object team = BingoBridge.playerTeam(player);
        return team == null ? 0 : teamTeleportCooldownSeconds(BingoBridge.teamId(team));
    }
    /** Called on the server thread after validating the participants and their current team. */
    void performTeamTeleport(String team, java.util.function.BooleanSupplier teleport, Runnable seal) {
        teamSeals.checkRound();
        int remaining = teamTeleportCooldownSeconds(team);
        if (remaining > 0) throw new TeamTeleportCooldown(remaining);
        if (!teleport.getAsBoolean()) throw new IllegalStateException("传送未成功，未产生封印或冷却");
        data.teamTeleportReadyAt.put(team, data.utilityTicks + TEAM_TP_COOLDOWN_TICKS);
        seal.run();
    }
    public void teleportToTeammate(ServerPlayer player, UUID targetId) {
        if (!data.teamTeleport || !BingoBridge.phase().equals("PLAYING")) throw new IllegalStateException("当前未启用团队TP");
        if (enabled()) ensureMatch();
        String team = teammateTeam(player.getUUID(), targetId);
        ServerPlayer target = server.getPlayerList().getPlayer(targetId);
        Object card = team == null ? null : BingoBridge.activeCard(team);
        if (card == null || target == null || !target.isAlive() || target.isSpectator() || !player.isAlive() || player.isSpectator())
            throw new IllegalArgumentException("只能传送至在线且存活的同阵营队友");
        performTeamTeleport(team,
                () -> player.teleportTo(target.level(), target.getX(), target.getY(), target.getZ(), Set.of(), target.getYRot(), target.getXRot(), true),
                () -> {
                    int slot = java.util.concurrent.ThreadLocalRandom.current().nextInt(25);
                    if (enabled()) match.sealTeamSlot(match.teammateRole(player.getUUID(), targetId), slot, 600);
                    else teamSeals.seal(team, card, slot, 600);
                });
        save(); broadcast();
    }
    String teammateTeam(UUID source, UUID target) {
        if (source.equals(target) || eliminated(source) || eliminated(target)) return null;
        if (enabled() && (match == null || match.teammateRole(source, target) == null)) return null;
        Object team = BingoBridge.playerTeam(source), other = BingoBridge.playerTeam(target);
        return team != null && other != null && BingoBridge.teamId(team).equals(BingoBridge.teamId(other)) ? BingoBridge.teamId(team) : null;
    }
    public void request(ServerPlayer player, String json) {
        int now = server.getTickCount();
        String action = "";
        try {
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            action = obj.get("action").getAsString();
            if (!Set.of("select", "join", "open_options", "enable", "set_enabled", "configure", "team_tp", "open_team_chest", "spectate").contains(action)) return;
            var requestKey = new RequestKey(player.getUUID(), action);
            if (now - requestTicks.getOrDefault(requestKey, -100) < (action.equals("select") ? 1 : action.equals("team_tp") ? 20 : 4)) return;
            requestTicks.put(requestKey, now);
            if (action.equals("spectate")) {
                if (spectator(player.getUUID())) player.setGameMode(GameType.SPECTATOR);
                if (!BingoBridge.phase().equals("PLAYING") || !player.isSpectator()) return;
                UUID id = UUID.fromString(obj.get("target").getAsString());
                ServerPlayer target = server.getPlayerList().getPlayer(id);
                if (target == null || !target.isAlive() || target.isSpectator() || !spectatable(player.getUUID(), id)) return;
                if (ManhuntSpectating.choose(player, target)) send(player, false);
            } else if (action.equals("open_team_chest")) {
                chests.open(player);
            } else if (action.equals("team_tp")) {
                teleportToTeammate(player, UUID.fromString(obj.get("target").getAsString()));
            } else if (action.equals("select") && hunter(player)) {
                UUID id = UUID.fromString(obj.get("target").getAsString());
                if (match.select(player.getUUID(), id)) {
                    updateCompass(player); send(player, false); save();
                    player.sendSystemMessage(Component.literal(ManhuntTracking.text(player)));
                }
            } else if (action.equals("join") && BingoBridge.lobby() && enabled()) {
                String role = obj.get("role").getAsString();
                if (role.equals("hunter") || role.equals("prey")) join(player, role);
            } else if (action.equals("open_options") || action.equals("enable") || action.equals("set_enabled") || action.equals("configure")) {
                if (!BingoBridge.mayConfigure(player.getUUID())) {
                    player.sendSystemMessage(Component.literal("你没有修改 Bingo 大厅选项的权限")); return;
                }
                if (action.equals("open_options")) { openOptions(player); return; }
                if (action.equals("enable")) { setEnabled(true); return; }
                if (action.equals("set_enabled")) {
                    String value = obj.get("enabled").getAsString();
                    if (!Set.of("true", "false").contains(value)) throw new IllegalArgumentException("无效的模式设置");
                    setEnabled(Boolean.parseBoolean(value)); return;
                }
                BingoBridge.requireLobby();
                Map<String, String> changes = new HashMap<>();
                obj.getAsJsonObject("changes").entrySet().forEach(entry -> changes.put(entry.getKey(), entry.getValue().getAsString()));
                configure(changes);
            }
        } catch (IllegalArgumentException | IllegalStateException | NullPointerException | JsonParseException | ArithmeticException e) {
            ManhuntMod.LOG.debug("Rejected malformed Manhunt request from {}", player.getUUID());
            if (e instanceof TeamTeleportCooldown cooldown) player.sendOverlayMessage(Component.translatable("bingo_manhunt.team_tp.cooldown", cooldown.seconds));
            else if (action.equals("team_tp") || action.equals("spectate")) player.sendOverlayMessage(Component.literal("无法选择目标：" + e.getMessage()));
            else player.sendSystemMessage(Component.literal("无法修改猎人游戏选项：" + e.getMessage()));
        }
    }
    public void join(ServerPlayer player, String role) {
        if (!enabled() || !BingoBridge.lobby()) throw new IllegalStateException("只能在原 Bingo 赛前大厅选择阵营");
        if (!BingoBridge.mayJoin(player.getUUID())) throw new IllegalStateException("你没有加入 Bingo 阵营的权限");
        if (!Set.of("hunter", "prey").contains(role)) throw new IllegalArgumentException("阵营只能是 hunter 或 prey");
        BingoBridge.join(player.getUUID(), role.equals("hunter") ? BingoBridge.HUNTERS : BingoBridge.PREY);
        broadcast();
        player.sendSystemMessage(Component.literal(role.equals("hunter") ? "已选择猎人（红队）" : "已选择猎物（蓝队）"));
    }
    public void ensureCompass(ServerPlayer player) {
        var inv = player.getInventory();
        int reserved = compassIndex();
        // Offhand swaps and creative packets can bypass ordinary container clicks. Reconcile
        // the server inventory before granting a tracker, so they cannot duplicate this item.
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (i != reserved && isCompass(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        if (isCompass(inv.getItem(reserved))) { ManhuntKeepItems.ignore(inv.getItem(reserved)); return; }
        // Do not overwrite or drop the displaced stack when all inventory slots are occupied.
        ItemStack displaced = inv.getItem(reserved);
        int free = -1;
        for (int i = 0; i < 36; i++) if (i != reserved && inv.getItem(i).isEmpty()) { free = i; break; }
        if (!displaced.isEmpty() && free < 0) {
            if (server.getTickCount() % 100 == 0) player.sendSystemMessage(Component.literal("请空出一个物品栏格子，以便恢复第 " + data.compassSlot + " 格追踪指南针"));
            return;
        }
        if (!displaced.isEmpty()) inv.setItem(free, displaced);
        var compass = new ItemStack(ManhuntMod.TRACKER); ManhuntKeepItems.ignore(compass);
        inv.setItem(reserved, compass);
        player.inventoryMenu.broadcastChanges();
    }
    public static boolean isCompass(ItemStack stack) { return stack.is(ManhuntMod.TRACKER); }
    public static int compassIndex() { return current == null ? clientCompassIndex : current.data.compassSlot - 1; }
    public static void clientCompassSlot(int slot) { clientCompassIndex = slot >= 1 && slot <= 9 ? slot - 1 : 8; }
    public static void removeCompass(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (isCompass(player.getInventory().getItem(i))) player.getInventory().setItem(i, ItemStack.EMPTY);
    }
    private void updateCompass(ServerPlayer hunter) {
        ItemStack stack = hunter.getInventory().getItem(compassIndex()); if (!isCompass(stack)) return;
        UUID id = match.target(hunter.getUUID());
        ServerPlayer target = id == null ? null : server.getPlayerList().getPlayer(id);
        LodestoneTracker tracker = target == null || !match.livingPrey().contains(id) ? null : new LodestoneTracker(
                Optional.of(GlobalPos.of(target.level().dimension(), target.blockPosition())), false);
        if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), tracker)) {
            if (tracker == null) stack.remove(DataComponents.LODESTONE_TRACKER);
            else stack.set(DataComponents.LODESTONE_TRACKER, tracker);
            hunter.inventoryMenu.broadcastChanges();
        }
    }
    public void send(ServerPlayer player, boolean openSelector) {
        send(player, openSelector, false);
    }
    private void send(ServerPlayer player, boolean openSelector, boolean openOptions) { send(player, openSelector, openOptions, "mode"); }
    private void send(ServerPlayer player, boolean openSelector, boolean openOptions, String configTab) {
        if (!ServerPlayNetworking.canSend(player, ManhuntPayload.TYPE)) return;
        String role = "spectator", tracking = "";
        if (!enabled() && BingoBridge.playerTeam(player.getUUID()) != null && !player.isSpectator()) role = "player";
        var targets = new ArrayList<Target>(); long[] seals = new long[25]; boolean[] completed = new boolean[25];
        var teammates = new ArrayList<Target>(); long[] hunterSeals = new long[25];
        var spectatorTargets = new ArrayList<Target>();
        int preyCompletedCount = 0, preyLineCount = 0;
        if (enabled() && BingoBridge.lobby()) {
            role = BingoBridge.players(BingoBridge.HUNTERS).contains(player.getUUID()) ? "hunter"
                    : BingoBridge.players(BingoBridge.PREY).contains(player.getUUID()) ? "prey" : "spectator";
        }
        if (match != null) {
            role = match.hunters().contains(player.getUUID()) ? "hunter" : match.eliminated().contains(player.getUUID()) ? "eliminated" : match.prey().contains(player.getUUID()) ? "prey" : "spectator";
            if (role.equals("hunter")) {
                for (UUID id : match.livingPrey().stream().sorted().toList()) {
                    ServerPlayer target = server.getPlayerList().getPlayer(id);
                    targets.add(new Target(id.toString(), target == null ? id.toString().substring(0, 8) : target.getScoreboardName(), target != null));
                }
                tracking = ManhuntTracking.text(player);
            }
            for (int i = 0; i < 25; i++) { seals[i] = (match.remainingTicks(i) + 19) / 20; completed[i] = match.completed(ManhuntMatch.Role.PREY, i); if (completed[i]) preyCompletedCount++; }
            preyLineCount = match.lines();
            if (role.equals("hunter")) for (int i = 0; i < 25; i++) hunterSeals[i] = (match.remainingTicks(ManhuntMatch.Role.HUNTER, i) + 19) / 20;
        }
        if (eliminated(player.getUUID())) role = "eliminated";
        else if (spectator(player.getUUID()) || player.isSpectator()) role = "spectator";
        boolean spectator = spectator(player.getUUID()) || player.isSpectator();
        if (spectator && BingoBridge.phase().equals("PLAYING"))
            for (ServerPlayer other : server.getPlayerList().getPlayers())
                if (other.isAlive() && !other.isSpectator() && spectatable(player.getUUID(), other.getUUID()))
                    spectatorTargets.add(new Target(other.getUUID().toString(), other.getScoreboardName(), true));
        if (data.teamTeleport && BingoBridge.phase().equals("PLAYING") && player.isAlive() && !player.isSpectator())
            for (ServerPlayer other : server.getPlayerList().getPlayers())
                if (other.isAlive() && !other.isSpectator() && teammateTeam(player.getUUID(), other.getUUID()) != null)
                    teammates.add(new Target(other.getUUID().toString(), other.getScoreboardName(), true));
        ServerPlayNetworking.send(player, new ManhuntPayload(GSON.toJson(new View(enabled(), true,
                BingoBridge.lobby(), BingoBridge.mayConfigure(player.getUUID()), BingoBridge.phase(), data.hunterDifficulty,
                data.preyDifficulty, role, tracking, targets, seals, completed, openSelector, openOptions, configTab,
                data.hunterDimension, data.preyDimension, data.hunterItems, data.preyItems, ManhuntSpawns.dimensions(), counts("hunter"), counts("prey"), data.dizzy, data.shuffleMinutes,
                data.sealSeconds, data.sealSingle, data.sealLines, data.compassSlot, data.spawnRange, preyCompletedCount, preyLineCount, data.preyFreeRespawn, data.hunterRespawnNearPrey,
                data.teamTeleport, teammates, hunterSeals, data.hunterCards, data.preyCards, data.teamChest, data.teamChestSize, chests.available(player), spectatorTargets,
                ManhuntSpectating.locked(player) && player.getCamera() != player ? player.getCamera().getUUID().toString() : null, data.hunterGoal, data.preyGoal,
                !enabled() ? teamSeals.view() : Map.of(), data.hardcore, ManhuntSpectating.locked(player), spectatorMode().attachment(), spectator, spectatorMode().id, data.offlineDeathMinutes,
                data.teamTeleport && !spectator && BingoBridge.phase().equals("PLAYING") ? teamTeleportCooldownFor(player.getUUID()) : 0))));
    }
    public dev.yksir.bingomanhunt.core.SpectatorMode spectatorMode() {
        return dev.yksir.bingomanhunt.core.SpectatorMode.resolve(data.spectatorMode, data.attachSpectating);
    }
    public boolean locatorBarEnabled() {
        return server.overworld() == null || server.overworld().getGameRules().get(
                net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR);
    }
    public void toggleLocatorBar() {
        BingoBridge.requireLobby();
        boolean visible = !locatorBarEnabled();
        for (var level : server.getAllLevels()) level.getGameRules().set(
                net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR, visible, server);
        data.locatorBar = visible;
        rememberRules(); save();
        BingoBridge.optionsChanged();
    }
    public void rememberRules() {
        if (!BingoBridge.available() || !BingoBridge.phase().equals("PREGAME")) return;
        if (enabled()) { BingoBridge.syncCardRequirement(); data.rulesOptions = BingoBridge.snapshotOptions(); }
        String profile = GSON.toJson(ManhuntRules.capture(data));
        if (!profile.equals(rememberedProfile)) { ManhuntRules.save(data); rememberedProfile = profile; }
    }
    public void restoreRules() {
        if (!enabled()) return;
        if (data.rulesOptions != null) BingoBridge.applyRules(data.rulesOptions);
        if (data.locatorBar != null && server != null)
            for (var level : server.getAllLevels()) level.getGameRules().set(
                    net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR, data.locatorBar, server);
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
