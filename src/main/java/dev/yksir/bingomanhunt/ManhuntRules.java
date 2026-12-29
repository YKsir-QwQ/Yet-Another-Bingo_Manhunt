package dev.yksir.bingomanhunt;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

/** Last selected rules, independent of disposable Bingo saves and match progress. */
final class ManhuntRules {
    private static final Set<String> RULE_FIELDS = java.util.Arrays.stream(ManhuntDefaults.Settings.class.getFields())
            .map(java.lang.reflect.Field::getName).collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().addSerializationExclusionStrategy(new ExclusionStrategy() {
        public boolean shouldSkipClass(Class<?> type) { return false; }
        public boolean shouldSkipField(FieldAttributes field) {
            return field.getDeclaringClass() == ManhuntRuntime.Saved.class && !RULE_FIELDS.contains(field.getName());
        }
    }).create();
    static Path file;
    private static Path file() {
        return file == null ? FabricLoader.getInstance().getConfigDir().resolve("bingo-manhunt-rules.json") : file;
    }
    record Profile(ManhuntDefaults.Settings settings, List<Integer> hunterCounts, List<Integer> preyCounts,
                   String bingoOptions, Boolean locatorBar) {
        void apply(ManhuntRuntime.Saved data) {
            data.hunterDifficulty = settings.hunterDifficulty; data.preyDifficulty = settings.preyDifficulty;
            data.hunterDimension = settings.hunterDimension; data.preyDimension = settings.preyDimension;
            data.hunterItems = new ArrayList<>(settings.hunterItems); data.preyItems = new ArrayList<>(settings.preyItems);
            data.dizzy = settings.dizzy; data.shuffleMinutes = settings.shuffleMinutes;
            data.hunterRespawnNearPrey = settings.hunterRespawnNearPrey;
            data.teamTeleport = settings.teamTeleport;
            data.hardcore = settings.hardcore;
            data.offlineDeathMinutes = settings.offlineDeathMinutes;
            data.offlineDefaultsVersion = settings.offlineDefaultsVersion;
            data.teamChest = settings.teamChest; data.teamChestSize = settings.teamChestSize;
            data.preyCards = settings.preyCards;
            data.preyGoal = settings.preyGoal;
            data.sealDefaultsVersion = settings.sealDefaultsVersion;
            data.fullSealSeconds = settings.fullSealSeconds;
            data.sealSeconds = settings.sealSeconds; data.sealSingle = settings.sealSingle; data.sealLines = settings.sealLines;
            data.compassSlot = settings.compassSlot; data.spawnRange = settings.spawnRange;
            data.hunterCounts = hunterCounts == null ? null : new ArrayList<>(hunterCounts);
            data.preyCounts = preyCounts == null ? null : new ArrayList<>(preyCounts);
            data.rulesOptions = bingoOptions; data.locatorBar = locatorBar;
            data.loadoutDefaultsVersion = settings.loadoutDefaultsVersion;
        }
    }
    static Profile capture(ManhuntRuntime.Saved data) {
        // Settings contains only rules; Saved also contains players, seals and current card IDs.
        var settings = GSON.fromJson(GSON.toJson(data), ManhuntDefaults.Settings.class);
        return new Profile(settings, data.hunterCounts, data.preyCounts, data.rulesOptions, data.locatorBar);
    }
    static Profile load() {
        Path file = file();
        if (!Files.exists(file)) return null;
        try (var reader = Files.newBufferedReader(file)) {
            Profile profile = GSON.fromJson(reader, Profile.class);
            if (profile == null || profile.settings == null) throw new JsonParseException("Missing rules");
            profile.settings.upgradeDefaultLoadout();
            return profile;
        } catch (IOException | RuntimeException e) {
            ManhuntMod.LOG.error("Cannot read remembered Manhunt rules", e); return null;
        }
    }
    static void save(ManhuntRuntime.Saved data) {
        save(capture(data));
    }
    static void save(Profile profile) {
        Path file = file();
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, GSON.toJson(profile));
            try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { throw new UncheckedIOException("Cannot remember Manhunt rules", e); }
    }
}
