package dev.yksir.bingomanhunt.client;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import com.google.gson.Gson;
import dev.yksir.bingomanhunt.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.OfflineDeathClock;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;

/** Only add-on features; the original Bingo configuration remains its own screen. */
public final class ManhuntYaclConfig {
    private static final Map<Option<?>, BooleanSupplier> availability = new WeakHashMap<>();
    private ManhuntYaclConfig() {}
    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3"); }
    public static Screen open(Screen parent, String ignoredTab) {
        if (!installed()) return new AlertScreen(() -> Minecraft.getInstance().gui.setScreen(parent), text("config"), text("missing_yacl"));
        var config = YetAnotherConfigLib.createBuilder().title(text("config")).category(category());
        if (view() != null && view().enabled()) {
            config.category(roleCategory("hunter")).category(roleCategory("prey"));
        }
        return config.save(() -> {}).build().generateScreen(parent);
    }
    public static void onServerState() {
        availability.forEach((option, predicate) -> {
            option.setAvailable(predicate.getAsBoolean());
            if (!option.changed()) option.forgetPendingValue();
        });
    }
    public static ConfigCategory category() {
        var panel = ConfigCategory.createBuilder().name(text("mode"));
        if (view() == null) return panel.group(defaults()).build();
        // Build the list from the last saved rules when opening the screen. Hidden values
        // have no bindings here, so resetting visible options cannot overwrite them.
        panel.group(currentWorld());
        if (view().enabled()) panel.group(huntRules());
        return panel.build();
    }
    private static OptionGroup currentWorld() {
        var current = OptionGroup.createBuilder().name(text("current_world"))
                .description(OptionDescription.of(text("current_hint"))).collapsed(false);
        current.option(track(Option.<Boolean>createBuilder().name(text("mode"))
                .description(OptionDescription.of(text("enable_hint")))
                .binding(false, () -> ManhuntClient.view != null && ManhuntClient.view.enabled(),
                        value -> ManhuntClient.configure("enabled", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        current.option(toggle("team_tp", false, () -> view() != null && view().teamTeleport(), value -> ManhuntClient.configure("teamTeleport", value.toString()), ManhuntYaclConfig::canConfigure));
        current.option(toggle("hardcore", false, () -> view() != null && view().hardcore(), value -> ManhuntClient.configure("hardcore", value.toString()), ManhuntYaclConfig::canConfigure));
        current.option(integer("offline_death_minutes", OfflineDeathClock.DEFAULT_MINUTES, () -> view() == null ? OfflineDeathClock.DEFAULT_MINUTES : view().offlineDeathMinutes(),
                value -> ManhuntClient.configure("offlineDeathMinutes", value.toString()), 1440, ManhuntYaclConfig::canConfigure));
        current.option(toggle("team_chest", false, () -> view() != null && view().teamChest(), value -> ManhuntClient.configure("teamChest", value.toString()), ManhuntYaclConfig::canConfigure));
        if (view().teamChest()) {
            current.option(track(Option.<Integer>createBuilder().name(text("team_chest_size")).description(OptionDescription.of(text("team_chest_size.hint")))
                    .binding(9, () -> view() == null ? 9 : view().teamChestSize(), value -> ManhuntClient.configure("teamChestSize", value.toString()))
                    .controller(option -> CyclingListControllerBuilder.create(option).values(java.util.List.of(9, 18, 27))
                            .formatValue(value -> Component.translatable("bingo_manhunt.team_chest_slots", value)))
                    .available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        }
        return current.build();
    }
    private static OptionGroup huntRules() {
        var hunt = OptionGroup.createBuilder().name(text("hunt_rules")).collapsed(false);
        hunt.option(track(Option.<Boolean>createBuilder().name(ManhuntUiText.dizzyLabel())
                .description(OptionDescription.of(text("dizzy.hint")))
                .binding(false, () -> view() != null && view().dizzy(), value -> ManhuntClient.configure("dizzy", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        if (view().dizzy())
            hunt.option(integer("shuffle_interval", 10, () -> view() == null ? 10 : view().shuffleMinutes(),
                    value -> ManhuntClient.configure("shuffleMinutes", value.toString()), 1440, ManhuntYaclConfig::canEdit));
        hunt.option(toggle("seal_single", () -> view() != null && view().sealSingle(), value -> ManhuntClient.configure("sealSingle", value.toString()), ManhuntYaclConfig::canEdit));
        hunt.option(toggle("seal_lines", () -> view() != null && view().sealLines(), value -> ManhuntClient.configure("sealLines", value.toString()), ManhuntYaclConfig::canEdit));
        if (view().sealSingle() || view().sealLines())
            hunt.option(integer("seal_seconds", ManhuntMatch.DEFAULT_SEAL_SECONDS, () -> view() == null ? ManhuntMatch.DEFAULT_SEAL_SECONDS : view().sealSeconds(),
                    value -> ManhuntClient.configure("sealSeconds", value.toString()), 3600, ManhuntYaclConfig::canEdit));
        hunt.option(integer("full_seal_seconds", ManhuntMatch.FULL_BOARD_SEAL_SECONDS,
                () -> view() == null ? ManhuntMatch.FULL_BOARD_SEAL_SECONDS : view().fullSealSeconds(),
                value -> ManhuntClient.configure("fullSealSeconds", value.toString()), 3600, ManhuntYaclConfig::canEdit));
        hunt.option(integer("compass_slot", 9, () -> view() == null ? 9 : view().compassSlot(), value -> ManhuntClient.configure("compassSlot", value.toString()), 9, ManhuntYaclConfig::canEdit));
        hunt.option(spawnRange(() -> view() == null ? "200_400" : view().spawnRange(), value -> ManhuntClient.configure("spawnRange", value), ManhuntYaclConfig::canEdit));
        return hunt.build();
    }
    private static OptionGroup defaults() {
        var editor = ManhuntDefaults.newWorldEditor();
        var rules = editor.values();
        var group = OptionGroup.createBuilder().name(text("defaults")).collapsed(false).description(OptionDescription.of(text("defaults_hint")));
        group.option(integer("offline_death_minutes", OfflineDeathClock.DEFAULT_MINUTES, () -> rules.offlineDeathMinutes,
                value -> editor.update(s -> s.offlineDeathMinutes = value), 1440, () -> true));
        group.option(Option.<Boolean>createBuilder().name(ManhuntUiText.dizzyLabel())
                .description(OptionDescription.of(text("dizzy.hint")))
                .binding(false, () -> rules.dizzy, value -> editor.update(s -> s.dizzy = value))
                .controller(BooleanControllerBuilder::create).build());
        if (rules.dizzy)
            group.option(integer("shuffle_interval", 10, () -> rules.shuffleMinutes, value -> editor.update(s -> s.shuffleMinutes = value), 1440, () -> true));
        group.option(toggle("seal_single", () -> rules.sealSingle, value -> editor.update(s -> s.sealSingle = value), () -> true));
        group.option(toggle("seal_lines", () -> rules.sealLines, value -> editor.update(s -> s.sealLines = value), () -> true));
        if (rules.sealSingle || rules.sealLines)
            group.option(integer("seal_seconds", ManhuntMatch.DEFAULT_SEAL_SECONDS, () -> rules.sealSeconds, value -> editor.update(s -> s.sealSeconds = value), 3600, () -> true));
        group.option(integer("full_seal_seconds", ManhuntMatch.FULL_BOARD_SEAL_SECONDS, () -> rules.fullSealSeconds,
                value -> editor.update(s -> s.fullSealSeconds = value), 3600, () -> true));
        group.option(integer("compass_slot", 9, () -> rules.compassSlot, value -> editor.update(s -> s.compassSlot = value), 9, () -> true));
        group.option(spawnRange(() -> rules.spawnRange, value -> editor.update(s -> s.spawnRange = value), () -> true));
        return group.build();
    }
    private static ManhuntRuntime.View view() { return ManhuntClient.view; }
    private static Option<String> spawnRange(java.util.function.Supplier<String> get, java.util.function.Consumer<String> set, BooleanSupplier allowed) {
        return track(Option.<String>createBuilder().name(text("spawn_range")).description(OptionDescription.of(text("spawn_range.hint")))
                .binding("200_400", get, set).controller(option -> CyclingListControllerBuilder.create(option)
                        .values(java.util.Arrays.stream(dev.yksir.bingomanhunt.core.SpawnRing.Preset.values()).map(p -> p.id).toList())
                        .formatValue(value -> text("spawn_range." + value))).available(allowed.getAsBoolean()).build(), allowed);
    }
    private static Option<Integer> integer(String name, int defaultValue, java.util.function.Supplier<Integer> get, java.util.function.Consumer<Integer> set, int max, BooleanSupplier allowed) {
        return track(Option.<Integer>createBuilder().name(text(name)).description(OptionDescription.of(text(name + ".hint")))
                .binding(defaultValue, get, set).controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(max))
                .available(allowed.getAsBoolean()).build(), allowed);
    }
    private static Option<Boolean> toggle(String name, java.util.function.Supplier<Boolean> get, java.util.function.Consumer<Boolean> set, BooleanSupplier allowed) {
        return toggle(name, true, get, set, allowed);
    }
    private static Option<Boolean> toggle(String name, boolean defaultValue, java.util.function.Supplier<Boolean> get, java.util.function.Consumer<Boolean> set, BooleanSupplier allowed) {
        var label = name.equals("hardcore") ? ManhuntUiText.hardcoreLabel() : text(name);
        return track(Option.<Boolean>createBuilder().name(label).description(OptionDescription.of(text(name + ".hint")))
                .binding(defaultValue, get, set).controller(BooleanControllerBuilder::create).available(allowed.getAsBoolean()).build(), allowed);
    }
    public static ConfigCategory roleCategory(String role) {
        boolean hunter = role.equals("hunter");
        var current = OptionGroup.createBuilder().name(text(role + "_config"))
                .description(OptionDescription.of(text(hunter ? "hunter_goal.hint" : "role_hint"))).collapsed(false);
        if (!hunter) {
            current.option(track(Option.<String>createBuilder().name(text("goal")).description(OptionDescription.of(text("prey_goal.hint")))
                    .binding(ManhuntGoals.PREY, () -> view() == null ? ManhuntGoals.PREY : view().preyGoal(),
                            value -> ManhuntClient.configure("preyGoal", value))
                    .controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntGoals.choices()).formatValue(ManhuntUiText::goalLabel))
                    .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
            current.option(track(Option.<Integer>createBuilder().name(text("card_count")).description(OptionDescription.of(text("prey_card_count_hint")))
                    .binding(1, () -> view() == null ? 1 : view().preyCards(),
                            value -> ManhuntClient.configure("preyCards", value.toString()))
                    .controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(Integer.MAX_VALUE))
                    .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        } else if (view() == null || !view().hardcore()) {
            current.option(toggle("hunter_near_respawn", false,
                    () -> view() != null && view().hunterRespawnNearPrey(),
                    value -> ManhuntClient.configure("hunterRespawnNearPrey", value.toString()), ManhuntYaclConfig::canEdit));
        }
        current.option(track(Option.<String>createBuilder().name(text(role + "_difficulty"))
                .description(OptionDescription.of(text("difficulty_hint")))
                .binding("easy", () -> view() == null ? "easy" : hunter ? view().hunterDifficulty() : view().preyDifficulty(), value -> ManhuntClient.configure(role, value))
                .controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntDefaults.DIFFICULTIES)
                        .formatValue(value -> Component.translatable("bingo.card_difficulty." + value))).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        if (!hunter || view() == null || !"same".equals(view().spawnRange())) {
            current.option(track(Option.<String>createBuilder().name(text("spawn_dimension"))
                    .description(OptionDescription.of(text("spawn_dimension.hint")))
                    .binding("minecraft:overworld", () -> view() == null ? "minecraft:overworld" : hunter ? view().hunterDimension() : view().preyDimension(), value -> ManhuntClient.configure(role + "Dimension", value))
                    .controller(option -> CyclingListControllerBuilder.create(option).values(view() == null || view().dimensions() == null ? java.util.List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end") : view().dimensions())
                            .formatValue(value -> switch (value) {
                                case "minecraft:overworld" -> text("dimension.overworld");
                                case "minecraft:the_nether" -> text("dimension.nether");
                                case "minecraft:the_end" -> text("dimension.end");
                                default -> Component.literal(value);
                            }))
                    .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        }
        var counts = track(ListOption.<Integer>createBuilder().name(text("custom_tiers")).description(OptionDescription.of(text("custom_tiers_hint")))
                .binding(dev.yksir.bingomanhunt.core.BingoDifficulty.preset("easy"), () -> view() == null ? dev.yksir.bingomanhunt.core.BingoDifficulty.preset("easy") : hunter ? view().hunterCounts() : view().preyCounts(),
                        value -> ManhuntClient.configure(role + "Counts", new Gson().toJson(value)))
                .initial(0).controller(option -> IntegerFieldControllerBuilder.create(option).min(0).max(25))
                .minimumNumberOfEntries(5).maximumNumberOfEntries(5).available(canEdit()).build(), ManhuntYaclConfig::canEdit);
        var items = track(ListOption.<String>createBuilder().name(text("starting_items")).description(OptionDescription.of(text("items_hint")))
                .binding(hunter ? ManhuntLoadout.DEFAULT_HUNTER_ITEMS : ManhuntLoadout.DEFAULT_PREY_ITEMS,
                        () -> view() == null ? hunter ? ManhuntLoadout.DEFAULT_HUNTER_ITEMS : ManhuntLoadout.DEFAULT_PREY_ITEMS : hunter ? view().hunterItems() : view().preyItems(),
                        value -> ManhuntClient.configure(role + "Items", new Gson().toJson(value)))
                .initial("minecraft:bread 16").controller(StringControllerBuilder::create).maximumNumberOfEntries(ManhuntLoadout.MAX_ITEMS).available(canEdit()).build(), ManhuntYaclConfig::canEdit);
        return ConfigCategory.createBuilder().name(text(role + "_config")).group(current.build()).group(counts).group(items).build();
    }
    private static <T extends Option<?>> T track(T option, BooleanSupplier predicate) { availability.put(option, predicate); return option; }
    private static boolean canConfigure() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.mayConfigure(); }
    private static boolean canEdit() { return canConfigure() && ManhuntClient.view.enabled(); }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
}
