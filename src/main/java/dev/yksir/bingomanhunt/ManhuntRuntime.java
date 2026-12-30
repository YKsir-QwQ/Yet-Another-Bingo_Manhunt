package dev.yksir.bingomanhunt;

import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.OfflineDeathClock;
import dev.yksir.bingomanhunt.core.BingoDifficulty;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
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
        public boolean hunterRespawnNearPrey;
        public boolean teamTeleport;
        public boolean hardcore;
        boolean hardcoreAllOut;
        String hardcoreAllOutWinner;
        public int offlineDeathMinutes = OfflineDeathClock.DEFAULT_MINUTES;
        public int offlineDefaultsVersion;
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
        public int preyCards = 1;
        public String preyGoal = ManhuntGoals.PREY;
        public int shuffleMinutes = 10;
        public int sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS, compassSlot = 9;
        public int fullSealSeconds = ManhuntMatch.FULL_BOARD_SEAL_SECONDS;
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
        public int sealDefaultsVersion;
        void upgradeDefaultLoadout() {
            offlineDeathMinutes = OfflineDeathClock.savedMinutes(offlineDeathMinutes, offlineDefaultsVersion < 1);
            offlineDefaultsVersion = 1;
            if (fullSealSeconds < 1 || fullSealSeconds > 3600) fullSealSeconds = ManhuntMatch.FULL_BOARD_SEAL_SECONDS;
            if (sealDefaultsVersion < 1) {
                if (sealSeconds == 300) sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS;
                sealDefaultsVersion = 1;
            }
            if (loadoutDefaultsVersion >= 3) return;
            if (hunterItems == null || (loadoutDefaultsVersion < 1 && hunterItems.isEmpty())) hunterItems = new ArrayList<>(ManhuntLoadout.DEFAULT_HUNTER_ITEMS);
            preyItems = new ArrayList<>(ManhuntLoadout.upgradePreyDefaults(preyItems, loadoutDefaultsVersion));
            if (sealSeconds == 120) sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS;
            loadoutDefaultsVersion = 3;
        }
    }
    public record Target(String id, String name, boolean online) {}
    public record View(boolean enabled, boolean showTrackingBar, boolean lobby, boolean mayConfigure, String phase,
                       String hunterDifficulty, String preyDifficulty, String role, List<Target> targets,
                       long[] seals, boolean[] completed, boolean openSelector, boolean openOptions, String configTab,
                       String hunterDimension, String preyDimension, List<String> hunterItems, List<String> preyItems, List<String> dimensions, List<Integer> hunterCounts, List<Integer> preyCounts, boolean dizzy, int shuffleMinutes,
                       int sealSeconds, int fullSealSeconds, boolean sealSingle, boolean sealLines, int compassSlot, String spawnRange, int preyCompletedCount, int preyLineCount, boolean hunterRespawnNearPrey,
                       boolean teamTeleport, List<Target> teammates, long[] hunterSeals, int preyCards,
                       boolean teamChest, int teamChestSize, boolean chestAvailable, String preyGoal,
                       Map<String, long[]> teamSeals, boolean hardcore, int offlineDeathMinutes, int teamTeleportCooldownSeconds) {}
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
        data.hunterRespawnNearPrey = ManhuntDefaults.get().hunterRespawnNearPrey;
        data.teamTeleport = ManhuntDefaults.get().teamTeleport;
        data.hardcore = ManhuntDefaults.get().hardcore;
        data.offlineDeathMinutes = ManhuntDefaults.get().offlineDeathMinutes;
        data.offlineDefaultsVersion = ManhuntDefaults.get().offlineDefaultsVersion;
        data.teamChest = ManhuntDefaults.get().teamChest; data.teamChestSize = ManhuntDefaults.get().teamChestSize;
        data.preyCards = ManhuntDefaults.get().preyCards;
        data.preyGoal = ManhuntDefaults.get().preyGoal;
        data.shuffleMinutes = ManhuntDefaults.get().shuffleMinutes;
        data.loadoutDefaultsVersion = ManhuntDefaults.get().loadoutDefaultsVersion;
        data.sealDefaultsVersion = ManhuntDefaults.get().sealDefaultsVersion;
        data.fullSealSeconds = ManhuntDefaults.get().fullSealSeconds;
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
                if (data.sealSeconds < 1 || data.sealSeconds > 3600) data.sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS;
                if (data.compassSlot < 1 || data.compassSlot > 9) data.compassSlot = 9;
                if (data.spawnRange == null || java.util.Arrays.stream(dev.yksir.bingomanhunt.core.SpawnRing.Preset.values()).noneMatch(p -> p.id.equals(data.spawnRange))) data.spawnRange = "200_400";
            } catch (IOException | RuntimeException e) { throw new IllegalStateException("Cannot read " + path, e); }
        }
        data.upgradeDefaultLoadout();
        if (!Set.of(9, 18, 27).contains(data.teamChestSize)) data.teamChestSize = 9;
        if (data.chestContents == null) data.chestContents = new HashMap<>();
        if (data.teamSeals == null) data.teamSeals = new HashMap<>();
        if (data.teamTeleportReadyAt == null) data.teamTeleportReadyAt = new HashMap<>();
        data.preyCards = Math.max(1, data.preyCards);
    }
    public static void start(MinecraftServer server) { current = new ManhuntRuntime(server); }
    // Bingo deletes disposable saves during SERVER_STOPPED. Writing here would recreate their directory.
    public static void stop() { current = null; ManhuntRespawn.clear(); BingoBridge.detach(); }
    public boolean isParticipant(UUID player) { return data.participants != null && data.participants.contains(player); }
    /** Both modes can settle a hardcore round, even when no ManhuntMatch is created. */
    void resetRoundState() {
        ending = false;
        data.hardcoreAllOut = false;
        data.hardcoreAllOutWinner = null;
        data.eliminatedPlayers.clear();
        data.offlineTicks.clear();
        data.pendingOfflineDeaths.clear();
        data.participantNames.clear();
    }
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
        lobbyTab = "root"; tierDrafts.clear();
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
        lobbyTab = Set.of("options", "hunter", "prey", "hunter_tiers", "prey_tiers").contains(tab) ? tab : "root";
        BingoAccess.call(BingoBridge.state(), "setMenu", BingoAccess.singleton("me.jfenn.bingo.common.menu.MenuState$Root"));
        BingoBridge.optionsChanged(); broadcast();
    }
    public void setDifficulty(String role, String difficulty) {
        configure(Map.of(role, difficulty));
    }
    public void configure(Map<String, String> changes) {
        BingoBridge.requireLobby();
        if (!enabled() && !changes.containsKey("enabled") && !Set.of("offlineDeathMinutes", "hardcore", "teamTeleport", "teamChest", "teamChestSize").containsAll(changes.keySet())) throw new IllegalStateException("bingo_manhunt.error.enable");
        for (var entry : changes.entrySet()) {
            if (entry.getKey().equals("offlineDeathMinutes")) {
                OfflineDeathClock.limit(Integer.parseInt(entry.getValue()));
            } else if (entry.getKey().equals("preyGoal")) {
                ManhuntGoals.validate(entry.getValue());
            } else if (entry.getKey().equals("teamChestSize")) {
                if (!Set.of(9, 18, 27).contains(Integer.parseInt(entry.getValue()))) throw new IllegalArgumentException("bingo_manhunt.error.chest_size");
            } else if (entry.getKey().equals("spawnRange")) {
                dev.yksir.bingomanhunt.core.SpawnRing.Preset.from(entry.getValue());
            } else if (entry.getKey().equals("preyCards")) {
                if (Integer.parseInt(entry.getValue()) < 1) throw new IllegalArgumentException("bingo_manhunt.error.card_count");
            } else if (entry.getKey().equals("shuffleMinutes")) {
                ManhuntMatch.shuffleIntervalTicks(Integer.parseInt(entry.getValue()));
            } else if (Set.of("sealSeconds", "fullSealSeconds", "compassSlot").contains(entry.getKey())) {
                int value = Integer.parseInt(entry.getValue()), maximum = entry.getKey().equals("compassSlot") ? 9 : 3600;
                if (value < 1 || value > maximum) throw new IllegalArgumentException("bingo_manhunt.error.seal_slot");
            } else if (Set.of("hunterCounts", "preyCounts").contains(entry.getKey())) {
                BingoDifficulty.validate(parseCounts(entry.getValue()));
            } else if (Set.of("hunterDimension", "preyDimension").contains(entry.getKey())) {
                if (!ManhuntSpawns.dimensions().contains(entry.getValue())) throw new ManhuntText.InvalidDimension(entry.getValue());
            } else if (Set.of("hunterItems", "preyItems").contains(entry.getKey())) {
                ManhuntLoadout.validate(server, parseItems(entry.getValue()));
            } else if (Set.of("hardcore", "dizzy", "enabled", "sealSingle", "sealLines", "hunterRespawnNearPrey", "teamTeleport", "teamChest").contains(entry.getKey())) {
                if (!Set.of("true", "false").contains(entry.getValue())) throw new IllegalArgumentException("bingo_manhunt.error.toggle");
            } else if (!Set.of("hunter", "prey").contains(entry.getKey()) || !ManhuntDefaults.DIFFICULTIES.contains(entry.getValue()))
                throw new IllegalArgumentException("bingo_manhunt.error.difficulty");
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
        if (changes.containsKey("hunterRespawnNearPrey")) data.hunterRespawnNearPrey = Boolean.parseBoolean(changes.get("hunterRespawnNearPrey"));
        if (changes.containsKey("teamTeleport")) data.teamTeleport = Boolean.parseBoolean(changes.get("teamTeleport"));
        if (changes.containsKey("hardcore")) data.hardcore = Boolean.parseBoolean(changes.get("hardcore"));
        if (changes.containsKey("offlineDeathMinutes")) data.offlineDeathMinutes = Integer.parseInt(changes.get("offlineDeathMinutes"));
        if (changes.containsKey("teamChest")) data.teamChest = Boolean.parseBoolean(changes.get("teamChest"));
        if (changes.containsKey("teamChestSize")) data.teamChestSize = Integer.parseInt(changes.get("teamChestSize"));
        if (changes.containsKey("preyCards")) data.preyCards = Integer.parseInt(changes.get("preyCards"));
        if (changes.containsKey("preyGoal")) data.preyGoal = ManhuntGoals.validate(changes.get("preyGoal"));
        if (changes.containsKey("shuffleMinutes")) data.shuffleMinutes = Integer.parseInt(changes.get("shuffleMinutes"));
        if (changes.containsKey("sealSeconds")) data.sealSeconds = Integer.parseInt(changes.get("sealSeconds"));
        if (changes.containsKey("fullSealSeconds")) data.fullSealSeconds = Integer.parseInt(changes.get("fullSealSeconds"));
        if (changes.containsKey("compassSlot")) data.compassSlot = Integer.parseInt(changes.get("compassSlot"));
        if (changes.containsKey("sealSingle")) data.sealSingle = Boolean.parseBoolean(changes.get("sealSingle"));
        if (changes.containsKey("sealLines")) data.sealLines = Boolean.parseBoolean(changes.get("sealLines"));
        boolean modeChanged = changes.containsKey("enabled") && Boolean.parseBoolean(changes.get("enabled")) != enabled();
        if (modeChanged) setEnabled(Boolean.parseBoolean(changes.get("enabled")));
        else if (regenerate && enabled()) { BingoBridge.configureCards(); BingoBridge.refreshCards(); }
        if (enabled() && changes.containsKey("preyCards")) BingoBridge.useFactionCards();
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
    private static List<String> parseItems(String json) {
        List<String> items = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonArray().forEach(item -> items.add(item.getAsString()));
        return items;
    }
    public Component validateRoleSettings() {
        try {
            var worlds = ManhuntSpawns.dimensions();
            if (!worlds.contains(data.preyDimension)) return Component.translatable("bingo_manhunt.error.dimension_id", data.preyDimension);
            if (!"same".equals(data.spawnRange) && !worlds.contains(data.hunterDimension))
                return Component.translatable("bingo_manhunt.error.dimension_id", data.hunterDimension);
            ManhuntLoadout.validate(server, data.hunterItems); ManhuntLoadout.validate(server, data.preyItems);
            return null;
        } catch (IllegalArgumentException e) { return ManhuntText.problem(e); }
    }
    public void broadcast() {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, false);
    }
    public void tick() {
        if (!BingoBridge.available()) return;
        if (BingoBridge.phase().equals("PLAYING") && (!BingoBridge.gameId().equals(data.participantsGame) || !data.participantsLocked))
            BingoBridge.rememberParticipants();
        if (!joinedPlayers.isEmpty()) {
            for (UUID id : new HashSet<>(joinedPlayers)) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null && BingoBridge.phase().equals("PLAYING") && isParticipant(id)
                        && data.pendingOfflineDeaths.remove(id) && !eliminated(id)) player.kill(player.level());
            }
            joinedPlayers.clear();
        }
        chests.checkRound();
        teamSeals.tick();
        if (BingoBridge.phase().equals("PLAYING")) tickOfflinePlayers();
        if (BingoBridge.phase().equals("PLAYING")) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() && isParticipant(player.getUUID())) died(player);
                if (player.isAlive()) switch (roundStatus(player.getUUID())) {
                    case ELIMINATED -> ManhuntRespawn.observeRound(server, player, false);
                    case UNASSIGNED -> ManhuntRespawn.waitInLobby(server, player);
                    case ACTIVE -> {}
                }
            }
        }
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
                if (p != null && p.isAlive() && hunter(p)) {
                    ensureCompass(p); updateCompass(p);
                    if (server.getTickCount() % 20 == 0 && !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("coords-hud"))
                        p.sendOverlayMessage(ManhuntTracking.text(p));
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
        match.configureFullSeal(data.fullSealSeconds);
        if (BingoBridge.gameId().equals(data.game) && data.snapshot != null
                && hunters.equals(data.hunters) && prey.equals(data.prey)) match.restore(data.snapshot);
        data.game = BingoBridge.gameId(); data.hunters = hunters; data.prey = prey; ending = false;
        BingoBridge.assignCards();
        BingoBridge.applyFactionGoals();
    }
    public void died(ServerPlayer player) {
        if (!BingoBridge.phase().equals("PLAYING") || (!enabled() && !data.hardcore)) return;
        if (!registerDeath(player.getUUID())) return;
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
        var expired = OfflineDeathClock.tick(data.offlineTicks, data.participants, online, eliminated, data.offlineDeathMinutes);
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
        if (data.eliminatedPlayers.contains(id)) return true;
        if (!enabled() || !BingoBridge.available() || !BingoBridge.gameId().equals(data.game)) return false;
        // On world reload, Bingo may update a reconnecting player's game mode before our first tick.
        return match != null ? match.eliminated().contains(id) : data.snapshot != null && data.snapshot.dead().contains(id);
    }
    public enum RoundStatus { ACTIVE, UNASSIGNED, ELIMINATED }
    /** Only override Bingo's mode while Manhunt or hardcore owns the current round's roster. */
    public RoundStatus roundStatus(UUID id) {
        if ((!enabled() && !data.hardcore) || !BingoBridge.phase().equals("PLAYING")) return RoundStatus.ACTIVE;
        // PLAYING callbacks run before the first server tick locks the final countdown roster.
        if (!data.participantsLocked || !BingoBridge.gameId().equals(data.participantsGame))
            return BingoBridge.teams().stream().anyMatch(team -> BingoBridge.players(BingoBridge.teamId(team)).contains(id))
                    ? RoundStatus.ACTIVE : RoundStatus.UNASSIGNED;
        if (!isParticipant(id)) return RoundStatus.UNASSIGNED;
        return eliminated(id) ? RoundStatus.ELIMINATED : RoundStatus.ACTIVE;
    }
    public boolean outOfPlay(UUID id) { return roundStatus(id) != RoundStatus.ACTIVE; }
    public boolean teamEliminated(String team) { var members = BingoBridge.players(team); return !members.isEmpty() && members.stream().allMatch(this::eliminated); }
    public boolean hunter(ServerPlayer p) {
        return enabled() && match != null && BingoBridge.phase().equals("PLAYING") && !p.isSpectator()
                && !outOfPlay(p.getUUID()) && match.hunters().contains(p.getUUID());
    }
    public void useCompass(ServerPlayer player) { if (hunter(player)) send(player, true); }
    public static final long TEAM_TP_COOLDOWN_TICKS = 5 * 60 * 20;
    private static final class TeamTeleportCooldown extends IllegalStateException {
        final int seconds;
        TeamTeleportCooldown(int seconds) { super("bingo_manhunt.team_tp.cooldown"); this.seconds = seconds; }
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
        if (!teleport.getAsBoolean()) throw new IllegalStateException("bingo_manhunt.error.tp_failed");
        data.teamTeleportReadyAt.put(team, data.utilityTicks + TEAM_TP_COOLDOWN_TICKS);
        seal.run();
    }
    public void teleportToTeammate(ServerPlayer player, UUID targetId) {
        if (!data.teamTeleport || !BingoBridge.phase().equals("PLAYING")) throw new IllegalStateException("bingo_manhunt.error.tp_disabled");
        if (enabled()) ensureMatch();
        String team = teammateTeam(player.getUUID(), targetId);
        ServerPlayer target = server.getPlayerList().getPlayer(targetId);
        Object card = team == null ? null : BingoBridge.activeCard(team);
        if (card == null || target == null || !target.isAlive() || target.isSpectator() || !player.isAlive() || player.isSpectator())
            throw new IllegalArgumentException("bingo_manhunt.error.teammate");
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
        if (outOfPlay(source) || outOfPlay(target)) return null;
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
            if (!Set.of("select", "join", "open_options", "enable", "set_enabled", "configure", "team_tp", "open_team_chest").contains(action)) return;
            var requestKey = new RequestKey(player.getUUID(), action);
            if (now - requestTicks.getOrDefault(requestKey, -100) < (action.equals("select") ? 1 : action.equals("team_tp") ? 20 : 4)) return;
            requestTicks.put(requestKey, now);
            if (action.equals("open_team_chest")) {
                chests.open(player);
            } else if (action.equals("team_tp")) {
                teleportToTeammate(player, UUID.fromString(obj.get("target").getAsString()));
            } else if (action.equals("select") && hunter(player)) {
                UUID id = UUID.fromString(obj.get("target").getAsString());
                if (match.select(player.getUUID(), id)) {
                    updateCompass(player); send(player, false); save();
                    player.sendSystemMessage(ManhuntTracking.text(player));
                }
            } else if (action.equals("join") && BingoBridge.lobby() && enabled()) {
                String role = obj.get("role").getAsString();
                if (role.equals("hunter") || role.equals("prey")) join(player, role);
            } else if (action.equals("open_options") || action.equals("enable") || action.equals("set_enabled") || action.equals("configure")) {
                if (!BingoBridge.mayConfigure(player.getUUID())) {
                    player.sendSystemMessage(Component.translatable("bingo_manhunt.error.lobby_rights")); return;
                }
                if (action.equals("open_options")) { openOptions(player); return; }
                if (action.equals("enable")) { setEnabled(true); return; }
                if (action.equals("set_enabled")) {
                    String value = obj.get("enabled").getAsString();
                    if (!Set.of("true", "false").contains(value)) throw new IllegalArgumentException("bingo_manhunt.error.mode");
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
            else if (action.equals("team_tp")) player.sendOverlayMessage(Component.translatable("bingo_manhunt.message.target", ManhuntText.problem(e)));
            else player.sendSystemMessage(Component.translatable("bingo_manhunt.message.options", ManhuntText.problem(e)));
        }
    }
    public void join(ServerPlayer player, String role) {
        if (!enabled() || !BingoBridge.lobby()) throw new IllegalStateException("bingo_manhunt.error.join_lobby");
        if (!BingoBridge.mayJoin(player.getUUID())) throw new IllegalStateException("bingo_manhunt.error.join_rights");
        if (!Set.of("hunter", "prey").contains(role)) throw new IllegalArgumentException("bingo_manhunt.error.role");
        BingoBridge.join(player.getUUID(), role.equals("hunter") ? BingoBridge.HUNTERS : BingoBridge.PREY);
        broadcast();
        player.sendSystemMessage(Component.translatable("bingo_manhunt.team." + role));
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
            if (server.getTickCount() % 100 == 0) player.sendSystemMessage(Component.translatable("bingo_manhunt.message.inventory", data.compassSlot));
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
        LodestoneTracker tracker = target == null || !match.livingPrey().contains(id) ? null :
                compassBearing(hunter.blockPosition(), hunter.level().dimension().equals(target.level().dimension()),
                        GlobalPos.of(target.level().dimension(), target.blockPosition()));
        if (!Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), tracker)) {
            if (tracker == null) stack.remove(DataComponents.LODESTONE_TRACKER);
            else stack.set(DataComponents.LODESTONE_TRACKER, tracker);
            hunter.inventoryMenu.broadcastChanges();
        }
    }
    // The needle only needs a horizontal bearing. Height is displayed separately by the HUD.
    static LodestoneTracker compassBearing(BlockPos origin, boolean sameDimension, GlobalPos target) {
        BlockPos pos = target.pos();
        if (!sameDimension || (origin.getX() == pos.getX() && origin.getZ() == pos.getZ())) return null;
        return new LodestoneTracker(Optional.of(GlobalPos.of(target.dimension(), pos.atY(0))), false);
    }
    public void send(ServerPlayer player, boolean openSelector) {
        send(player, openSelector, false);
    }
    private void send(ServerPlayer player, boolean openSelector, boolean openOptions) { send(player, openSelector, openOptions, "mode"); }
    private String playerRole(ServerPlayer player) {
        UUID id = player.getUUID();
        if (BingoBridge.phase().equals("PLAYING") && eliminated(id)) return "eliminated";
        if (player.isSpectator() || outOfPlay(id)) return "unassigned";
        if (!enabled()) return BingoBridge.playerTeam(id) == null ? "unassigned" : "player";
        if (BingoBridge.lobby()) {
            if (BingoBridge.players(BingoBridge.HUNTERS).contains(id)) return "hunter";
            if (BingoBridge.players(BingoBridge.PREY).contains(id)) return "prey";
        } else if (match != null) {
            if (match.hunters().contains(id)) return "hunter";
            if (match.prey().contains(id)) return "prey";
        }
        return "unassigned";
    }
    private void send(ServerPlayer player, boolean openSelector, boolean openOptions, String configTab) {
        if (!ServerPlayNetworking.canSend(player, ManhuntPayload.TYPE)) return;
        String role = playerRole(player);
        boolean active = !role.equals("unassigned") && !role.equals("eliminated");
        var targets = new ArrayList<Target>(); long[] seals = new long[25]; boolean[] completed = new boolean[25];
        var teammates = new ArrayList<Target>(); long[] hunterSeals = new long[25];
        int preyCompletedCount = 0, preyLineCount = 0;
        if (active && match != null) {
            if (role.equals("hunter")) {
                for (UUID id : match.livingPrey().stream().sorted().toList()) {
                    ServerPlayer target = server.getPlayerList().getPlayer(id);
                    targets.add(new Target(id.toString(), target == null ? id.toString().substring(0, 8) : target.getScoreboardName(), target != null));
                }
            }
            for (int i = 0; i < 25; i++) { seals[i] = (match.remainingTicks(i) + 19) / 20; completed[i] = match.completed(ManhuntMatch.Role.PREY, i); if (completed[i]) preyCompletedCount++; }
            preyLineCount = match.lines();
            if (role.equals("hunter")) for (int i = 0; i < 25; i++) hunterSeals[i] = (match.remainingTicks(ManhuntMatch.Role.HUNTER, i) + 19) / 20;
        }
        boolean showTeleport = active && data.teamTeleport && BingoBridge.phase().equals("PLAYING") && player.isAlive();
        if (showTeleport)
            for (ServerPlayer other : server.getPlayerList().getPlayers())
                if (other.isAlive() && !other.isSpectator() && teammateTeam(player.getUUID(), other.getUUID()) != null)
                    teammates.add(new Target(other.getUUID().toString(), other.getScoreboardName(), true));
        ServerPlayNetworking.send(player, new ManhuntPayload(GSON.toJson(new View(enabled(), true,
                BingoBridge.lobby(), BingoBridge.mayConfigure(player.getUUID()), BingoBridge.phase(), data.hunterDifficulty,
                data.preyDifficulty, role, targets, seals, completed, openSelector, openOptions, configTab,
                data.hunterDimension, data.preyDimension, data.hunterItems, data.preyItems, ManhuntSpawns.dimensions(), counts("hunter"), counts("prey"), data.dizzy, data.shuffleMinutes,
                data.sealSeconds, data.fullSealSeconds, data.sealSingle, data.sealLines, data.compassSlot, data.spawnRange, preyCompletedCount, preyLineCount, data.hunterRespawnNearPrey,
                data.teamTeleport, teammates, hunterSeals, data.preyCards, data.teamChest, data.teamChestSize, chests.available(player),
                data.preyGoal, active && !enabled() ? teamSeals.view() : Map.of(), data.hardcore, data.offlineDeathMinutes,
                showTeleport ? teamTeleportCooldownFor(player.getUUID()) : 0))));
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
        BingoBridge.repairDeathGoals();
        if (enabled()) { BingoBridge.syncCardRequirement(); data.rulesOptions = BingoBridge.snapshotOptions(); }
        String profile = GSON.toJson(ManhuntRules.capture(data));
        if (!profile.equals(rememberedProfile)) { ManhuntRules.save(data); rememberedProfile = profile; }
    }
    public void restoreRules() {
        if (!enabled()) return;
        if (data.rulesOptions != null) BingoBridge.applyRules(data.rulesOptions);
        BingoBridge.enterHuntLobby();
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
