package dev.yksir.bingomanhunt.client;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import com.google.gson.Gson;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.yksir.bingomanhunt.*;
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
        return YetAnotherConfigLib.createBuilder().title(text("config")).category(category()).category(roleCategory("hunter")).category(roleCategory("prey")).save(() -> {}).build().generateScreen(parent);
    }
    public static void onServerState() {
        availability.forEach((option, predicate) -> {
            option.setAvailable(predicate.getAsBoolean());
            if (!option.changed()) option.forgetPendingValue();
        });
    }
    public static ConfigCategory category() {
        var current = OptionGroup.createBuilder().name(text("current_world"))
                .description(OptionDescription.of(text("current_hint"))).collapsed(false);
        current.option(track(Option.<Boolean>createBuilder().name(text("mode"))
                .description(OptionDescription.of(text("enable_hint")))
                .binding(false, () -> ManhuntClient.view != null && ManhuntClient.view.enabled(),
                        value -> ManhuntClient.configure("enabled", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        current.option(track(Option.<Boolean>createBuilder().name(ManhuntUiText.dizzyLabel())
                .description(OptionDescription.of(text("dizzy.hint")))
                .binding(false, () -> ManhuntClient.view != null && ManhuntClient.view.dizzy(),
                        value -> ManhuntClient.configure("dizzy", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<Integer>createBuilder().name(text("shuffle_interval"))
                .description(OptionDescription.of(text("shuffle_interval.hint")))
                .binding(10, () -> ManhuntClient.view == null ? 10 : ManhuntClient.view.shuffleMinutes(),
                        value -> ManhuntClient.configure("shuffleMinutes", value.toString()))
                .controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(1440))
                .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        current.option(integer("seal_seconds", 300, () -> view() == null ? 300 : view().sealSeconds(), value -> ManhuntClient.configure("sealSeconds", value.toString()), 3600, ManhuntYaclConfig::canEdit));
        current.option(toggle("seal_single", () -> view() != null && view().sealSingle(), value -> ManhuntClient.configure("sealSingle", value.toString()), ManhuntYaclConfig::canEdit));
        current.option(toggle("seal_lines", () -> view() != null && view().sealLines(), value -> ManhuntClient.configure("sealLines", value.toString()), ManhuntYaclConfig::canEdit));
        current.option(toggle("team_tp", false, () -> view() != null && view().teamTeleport(), value -> ManhuntClient.configure("teamTeleport", value.toString()), ManhuntYaclConfig::canConfigure));
        current.option(toggle("hardcore", false, () -> view() != null && view().hardcore(), value -> ManhuntClient.configure("hardcore", value.toString()), ManhuntYaclConfig::canConfigure));
        current.option(integer("offline_death_minutes", 5, () -> view() == null ? 5 : view().offlineDeathMinutes(),
                value -> ManhuntClient.configure("offlineDeathMinutes", value.toString()), 1440, ManhuntYaclConfig::canConfigure));
        current.option(track(Option.<String>createBuilder().name(text("spectator_mode"))
                .description(OptionDescription.of(text("spectator_mode.hint"), text("attach_spectating.warning").copy().withColor(0xff5555)))
                .binding("normal", () -> view() == null ? "normal" : dev.yksir.bingomanhunt.core.SpectatorMode.resolve(view().spectatorMode(), view().attachSpectating()).id,
                        value -> ManhuntClient.configure("spectatorMode", value))
                .controller(option -> CyclingListControllerBuilder.create(option).values(List.of("normal", "attached", "hybrid"))
                        .formatValue(value -> text("spectator_mode." + value)))
                .available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        current.option(toggle("team_chest", false, () -> view() != null && view().teamChest(), value -> ManhuntClient.configure("teamChest", value.toString()), ManhuntYaclConfig::canConfigure));
        current.option(track(Option.<Integer>createBuilder().name(text("team_chest_size")).description(OptionDescription.of(text("team_chest_size.hint")))
                .binding(9, () -> view() == null ? 9 : view().teamChestSize(), value -> ManhuntClient.configure("teamChestSize", value.toString()))
                .controller(option -> CyclingListControllerBuilder.create(option).values(java.util.List.of(9, 18, 27))
                        .formatValue(value -> Component.translatable("bingo_manhunt.team_chest_slots", value)))
                .available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        current.option(integer("compass_slot", 9, () -> view() == null ? 9 : view().compassSlot(), value -> ManhuntClient.configure("compassSlot", value.toString()), 9, ManhuntYaclConfig::canEdit));
        current.option(spawnRange(() -> view() == null ? "200_400" : view().spawnRange(), value -> ManhuntClient.configure("spawnRange", value), ManhuntYaclConfig::canEdit));
        var defaults = OptionGroup.createBuilder().name(text("defaults")).description(OptionDescription.of(text("defaults_hint")))
                .option(Option.<Boolean>createBuilder().name(ManhuntUiText.dizzyLabel())
                        .description(OptionDescription.of(text("dizzy.hint")))
                        .binding(false, () -> ManhuntDefaults.get().dizzy, value -> { ManhuntDefaults.get().dizzy = value; ManhuntDefaults.save(); })
                        .controller(BooleanControllerBuilder::create).build())
                .option(Option.<Integer>createBuilder().name(text("shuffle_interval"))
                        .description(OptionDescription.of(text("shuffle_interval.hint")))
                        .binding(10, () -> ManhuntDefaults.get().shuffleMinutes, value -> { ManhuntDefaults.get().shuffleMinutes = value; ManhuntDefaults.save(); })
                        .controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(1440)).build())
                .option(integer("seal_seconds", 300, () -> ManhuntDefaults.get().sealSeconds, value -> { ManhuntDefaults.get().sealSeconds = value; ManhuntDefaults.save(); }, 3600, () -> true))
                .option(toggle("seal_single", () -> ManhuntDefaults.get().sealSingle, value -> { ManhuntDefaults.get().sealSingle = value; ManhuntDefaults.save(); }, () -> true))
                .option(toggle("seal_lines", () -> ManhuntDefaults.get().sealLines, value -> { ManhuntDefaults.get().sealLines = value; ManhuntDefaults.save(); }, () -> true))
                .option(integer("compass_slot", 9, () -> ManhuntDefaults.get().compassSlot, value -> { ManhuntDefaults.get().compassSlot = value; ManhuntDefaults.save(); }, 9, () -> true))
                .option(spawnRange(() -> ManhuntDefaults.get().spawnRange, value -> { ManhuntDefaults.get().spawnRange = value; ManhuntDefaults.save(); }, () -> true)).build();
        return ConfigCategory.createBuilder().name(text("mode")).group(current.build()).group(defaults)
                .group(OptionGroup.createBuilder().name(text("spectator_display.local"))
                        .option(Option.<SpectatorDisplay>createBuilder().name(text("spectator_display"))
                                .description(OptionDescription.of(text("spectator_display.hint")))
                                .binding(SpectatorDisplay.HANDS_HUD, SpectatorPreferences::display, SpectatorPreferences::set)
                                .controller(option -> CyclingListControllerBuilder.create(option).values(List.of(SpectatorDisplay.values()))
                                        .formatValue(value -> text("spectator_display." + value.name().toLowerCase(Locale.ROOT))))
                                .build()).build())
                .group(OptionGroup.createBuilder().name(text("rules")).option(LabelOption.create(text("rules.hint"))).build()).build();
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
        return track(Option.<Boolean>createBuilder().name(text(name)).description(name.equals("attach_spectating")
                        ? OptionDescription.of(text(name + ".hint"), text(name + ".warning").copy().withColor(0xff5555))
                        : OptionDescription.of(text(name + ".hint")))
                .binding(defaultValue, get, set).controller(BooleanControllerBuilder::create).available(allowed.getAsBoolean()).build(), allowed);
    }
    public static ConfigCategory roleCategory(String role) {
        boolean hunter = role.equals("hunter");
        var current = OptionGroup.createBuilder().name(text(role + "_config")).description(OptionDescription.of(text("role_hint"))).collapsed(false);
        current.option(track(Option.<String>createBuilder().name(text("goal")).description(OptionDescription.of(text(role + "_goal.hint")))
                .binding(hunter ? ManhuntGoals.HUNTER : ManhuntGoals.PREY,
                        () -> view() == null ? hunter ? ManhuntGoals.HUNTER : ManhuntGoals.PREY : hunter ? view().hunterGoal() : view().preyGoal(),
                        value -> ManhuntClient.configure(role + "Goal", value))
                .controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntGoals.choices()).formatValue(ManhuntUiText::goalLabel))
                .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<Integer>createBuilder().name(text("card_count")).description(OptionDescription.of(text(role + "_card_count_hint")))
                .binding(hunter ? 2 : 1, () -> view() == null ? hunter ? 2 : 1 : hunter ? view().hunterCards() : view().preyCards(),
                        value -> ManhuntClient.configure(role + "Cards", value.toString()))
                .controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(Integer.MAX_VALUE))
                .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<Boolean>createBuilder().name(text(hunter ? "hunter_near_respawn" : "prey_free_respawn"))
                .description(OptionDescription.of(text((hunter ? "hunter_near_respawn" : "prey_free_respawn") + ".hint")))
                .binding(false, () -> view() != null && (hunter ? view().hunterRespawnNearPrey() : view().preyFreeRespawn()),
                        value -> ManhuntClient.configure(hunter ? "hunterRespawnNearPrey" : "preyFreeRespawn", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<String>createBuilder().name(text(role + "_difficulty"))
                .description(OptionDescription.of(text("difficulty_hint")))
                .binding("easy", () -> view() == null ? "easy" : hunter ? view().hunterDifficulty() : view().preyDifficulty(), value -> ManhuntClient.configure(role, value))
                .controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntDefaults.DIFFICULTIES)
                        .formatValue(value -> Component.translatable("bingo.card_difficulty." + value))).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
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
