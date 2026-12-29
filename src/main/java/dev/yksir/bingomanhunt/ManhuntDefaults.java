package dev.yksir.bingomanhunt;

import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.OfflineDeathClock;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;

/** Process-level defaults. Existing worlds retain their own saved settings. */
public final class ManhuntDefaults {
    public static final List<String> DIFFICULTIES = List.of("easy", "medium", "hard", "extreme", "impossible");
    public static final class Settings {
        public String hunterDifficulty = "easy", preyDifficulty = "easy";
        public boolean dizzy;
        public boolean hunterRespawnNearPrey;
        public boolean teamTeleport;
        public boolean hardcore;
        public int offlineDeathMinutes = OfflineDeathClock.DEFAULT_MINUTES;
        public int offlineDefaultsVersion;
        public boolean teamChest;
        public int teamChestSize = 9;
        public int preyCards = 1;
        public String preyGoal = ManhuntGoals.PREY;
        public int shuffleMinutes = 10;
        public int sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS, compassSlot = 9;
        public int fullSealSeconds = ManhuntMatch.FULL_BOARD_SEAL_SECONDS;
        public boolean sealSingle = true, sealLines = true;
        public String spawnRange = "200_400";
        public String hunterDimension = "minecraft:overworld", preyDimension = "minecraft:overworld";
        public List<String> hunterItems = ManhuntLoadout.DEFAULT_HUNTER_ITEMS, preyItems = ManhuntLoadout.DEFAULT_PREY_ITEMS;
        public int loadoutDefaultsVersion;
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
            if (hunterItems == null || (loadoutDefaultsVersion < 1 && hunterItems.isEmpty())) hunterItems = ManhuntLoadout.DEFAULT_HUNTER_ITEMS;
            preyItems = ManhuntLoadout.upgradePreyDefaults(preyItems, loadoutDefaultsVersion);
            if (sealSeconds == 120) sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS;
            loadoutDefaultsVersion = 3;
        }
    }
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("bingo-manhunt.json");
    private static Settings settings = new Settings();
    private ManhuntDefaults() {}
    public static Settings get() { return settings; }
    public static Editor newWorldEditor() { return new Editor(settings, ManhuntDefaults::save); }
    /** A remembered lobby takes precedence over the base settings when a new world starts. */
    public static final class Editor {
        private final Settings defaults;
        private final Runnable saveDefaults;
        private final ManhuntRules.Profile remembered;
        Editor(Settings defaults, Runnable saveDefaults) {
            this.defaults = defaults;
            this.saveDefaults = saveDefaults;
            this.remembered = ManhuntRules.load();
        }
        public Settings values() { return remembered == null ? defaults : remembered.settings(); }
        public void update(Consumer<Settings> change) {
            // Apply just the edited option, keeping kits, custom tiers and Bingo's native options.
            change.accept(defaults);
            saveDefaults.run();
            if (remembered != null) {
                change.accept(remembered.settings());
                ManhuntRules.save(remembered);
            }
        }
    }
    public static String next(String difficulty) {
        return DIFFICULTIES.get((DIFFICULTIES.indexOf(difficulty) + 1) % DIFFICULTIES.size());
    }
    public static void load() {
        if (!Files.exists(FILE)) { settings.upgradeDefaultLoadout(); return; }
        try (Reader reader = Files.newBufferedReader(FILE)) {
            Settings loaded = GSON.fromJson(reader, Settings.class);
            if (loaded != null) {
                if (loaded.shuffleMinutes < 1 || loaded.shuffleMinutes > 1440) loaded.shuffleMinutes = 10;
                if (loaded.sealSeconds < 1 || loaded.sealSeconds > 3600) loaded.sealSeconds = ManhuntMatch.DEFAULT_SEAL_SECONDS;
                if (loaded.compassSlot < 1 || loaded.compassSlot > 9) loaded.compassSlot = 9;
                if (loaded.spawnRange == null || java.util.Arrays.stream(dev.yksir.bingomanhunt.core.SpawnRing.Preset.values()).noneMatch(p -> p.id.equals(loaded.spawnRange))) loaded.spawnRange = "200_400";
                if (loaded.hunterDifficulty == null || !DIFFICULTIES.contains(loaded.hunterDifficulty)) loaded.hunterDifficulty = "easy";
                if (loaded.preyDifficulty == null || !DIFFICULTIES.contains(loaded.preyDifficulty)) loaded.preyDifficulty = "easy";
                if (loaded.hunterDimension == null) loaded.hunterDimension = "minecraft:overworld";
                if (loaded.preyDimension == null) loaded.preyDimension = "minecraft:overworld";
                if (loaded.hunterItems == null) loaded.hunterItems = List.of();
                if (loaded.preyItems == null) loaded.preyItems = List.of();
                loaded.upgradeDefaultLoadout();
                settings = loaded;
            }
        } catch (IOException | JsonParseException e) { ManhuntMod.LOG.error("Cannot read Manhunt defaults", e); }
    }
    public static void save() {
        settings.upgradeDefaultLoadout();
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = FILE.resolveSibling("bingo-manhunt.json.tmp");
            Files.writeString(temp, GSON.toJson(settings));
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { throw new UncheckedIOException("Cannot save Manhunt defaults", e); }
    }
}
