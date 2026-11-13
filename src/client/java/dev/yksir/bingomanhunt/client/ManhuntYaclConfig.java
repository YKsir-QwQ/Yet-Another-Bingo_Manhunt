package dev.yksir.bingomanhunt.client;

import com.google.gson.Gson;
import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.yksir.bingomanhunt.*;
import java.util.*;
import java.util.function.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;

/** Appends Manhunt and separate faction tabs to Bingo's existing YACL screen. */
public final class ManhuntYaclConfig {
    private static final Map<Screen, String> focus = new WeakHashMap<>();
    private static final Map<Option<?>, BooleanSupplier> availability = new WeakHashMap<>();
    private static final Gson GSON = new Gson();
    private ManhuntYaclConfig() {}
    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3"); }
    public static Screen open(Screen parent, String tab) {
        if (!installed()) return new AlertScreen(() -> Minecraft.getInstance().gui.setScreen(parent), text("config"), text("missing_yacl"));
        // The upstream Kotlin entrypoint rejects the null parent normally present in-game.
        Screen actualParent = parent == null ? new PauseScreen(true) : parent;
        Object helper = BingoAccess.singleton("me.jfenn.bingo.client.entrypoint.ModMenuEntrypointHelper");
        Screen screen = (Screen) BingoAccess.call(BingoAccess.call(helper, "getYaclIntegration"), "buildConfigScreen", actualParent);
        if (screen != null) focus.put(screen, Set.of("hunter", "prey").contains(tab == null ? "mode" : tab) ? tab + "_config" : "mode");
        return screen;
    }
    public static void focusIfRequested(Screen screen) {
        String requested = focus.get(screen);
        if (requested == null) return;
        if (screen instanceof YACLScreen yacl && yacl.tabNavigationBar != null) {
            var categories = yacl.config.categories();
            for (int i = 0; i < categories.size(); i++) if (categories.get(i).name().equals(text(requested))) {
                yacl.tabNavigationBar.selectTab(i, false); focus.remove(screen); return;
            }
            ManhuntMod.LOG.error("Bingo YACL screen is missing the requested Manhunt category: {}", requested);
            focus.remove(screen);
        }
    }
    public static void onServerState() {
        if (!installed()) return;
        availability.forEach((option, predicate) -> {
            option.setAvailable(predicate.getAsBoolean());
            if (!(option instanceof ButtonOption) && !option.changed()) option.forgetPendingValue();
        });
    }
    public static ConfigCategory category() {
        var current = OptionGroup.createBuilder().name(text("current_world")).description(OptionDescription.of(text("current_hint"))).collapsed(false);
        current.option(track(Option.<Boolean>createBuilder().name(text("enable_mode"))
                .description(OptionDescription.of(text("enable_hint")))
                .binding(false, () -> ManhuntClient.view != null && ManhuntClient.view.enabled(),
                        value -> ManhuntClient.configure("enabled", Boolean.toString(value)))
                .controller(BooleanControllerBuilder::create).available(canConfigure()).build(), ManhuntYaclConfig::canConfigure));
        current.option(track(Option.<Boolean>createBuilder().name(text("show_tracking_bar"))
                .description(OptionDescription.of(text("show_tracking_bar.hint")))
                .binding(true, () -> ManhuntClient.view != null && ManhuntClient.view.showTrackingBar(), value -> ManhuntClient.configure("tracking", value.toString()))
                .controller(BooleanControllerBuilder::create).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        for (String role : List.of("hunter", "prey")) current.option(track(ButtonOption.createBuilder().name(text("join_" + role)).text(text("join_" + role))
                .action(screen -> ManhuntClient.send("join", "role", role)).available(canJoin()).build(), ManhuntYaclConfig::canJoin));
        return ConfigCategory.createBuilder().name(text("mode")).group(current.build())
                .group(OptionGroup.createBuilder().name(text("defaults")).description(OptionDescription.of(text("defaults_hint")))
                        .option(Option.<Boolean>createBuilder().name(text("show_tracking_bar"))
                                .binding(true, () -> ManhuntDefaults.get().showTrackingBar, value -> { ManhuntDefaults.get().showTrackingBar = value; ManhuntDefaults.save(); })
                                .controller(BooleanControllerBuilder::create).build()).build()).build();
    }
    public static ConfigCategory roleCategory(String role) {
        boolean hunter = role.equals("hunter");
        var current = OptionGroup.createBuilder().name(text("current_world")).description(OptionDescription.of(text("role_hint"))).collapsed(false);
        current.option(difficulty(role, () -> ManhuntClient.view == null ? "easy" : hunter ? ManhuntClient.view.hunterDifficulty() : ManhuntClient.view.preyDifficulty(),
                value -> ManhuntClient.configure(role, value), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<String>createBuilder().name(text("spawn_dimension"))
                .binding("minecraft:overworld", () -> ManhuntClient.view == null ? "minecraft:overworld" : hunter ? ManhuntClient.view.hunterDimension() : ManhuntClient.view.preyDimension(),
                        value -> ManhuntClient.configure(role + "Dimension", value))
                .controller(option -> CyclingListControllerBuilder.create(option).values(dimensions()).formatValue(ManhuntYaclConfig::dimensionName))
                .available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        var defaults = OptionGroup.createBuilder().name(text("defaults")).description(OptionDescription.of(text("defaults_hint"))).collapsed(false);
        defaults.option(difficulty(role, () -> hunter ? ManhuntDefaults.get().hunterDifficulty : ManhuntDefaults.get().preyDifficulty, value -> {
            if (hunter) ManhuntDefaults.get().hunterDifficulty = value; else ManhuntDefaults.get().preyDifficulty = value; ManhuntDefaults.save();
        }, () -> true));
        defaults.option(Option.<String>createBuilder().name(text("spawn_dimension"))
                .binding("minecraft:overworld", () -> hunter ? ManhuntDefaults.get().hunterDimension : ManhuntDefaults.get().preyDimension, value -> {
                    if (hunter) ManhuntDefaults.get().hunterDimension = value; else ManhuntDefaults.get().preyDimension = value; ManhuntDefaults.save();
                }).controller(StringControllerBuilder::create).build());
        return ConfigCategory.createBuilder().name(text(role + "_config")).group(current.build())
                .group(track(ListOption.<Integer>createBuilder().name(text("custom_tiers")).description(OptionDescription.of(text("custom_tiers_hint")))
                        .binding(dev.yksir.bingomanhunt.core.BingoDifficulty.preset("easy"),
                                () -> ManhuntClient.view == null ? dev.yksir.bingomanhunt.core.BingoDifficulty.preset("easy")
                                        : Objects.requireNonNullElse(hunter ? ManhuntClient.view.hunterCounts() : ManhuntClient.view.preyCounts(),
                                                dev.yksir.bingomanhunt.core.BingoDifficulty.preset(hunter ? ManhuntClient.view.hunterDifficulty() : ManhuntClient.view.preyDifficulty())),
                                value -> ManhuntClient.configure(role + "Counts", GSON.toJson(value)))
                        .initial(0).controller(option -> IntegerFieldControllerBuilder.create(option).min(0).max(25))
                        .minimumNumberOfEntries(5).maximumNumberOfEntries(5).available(canEdit()).build(), ManhuntYaclConfig::canEdit))
                .group(items("starting_items", () -> ManhuntClient.view == null ? List.of() : hunter ? ManhuntClient.view.hunterItems() : ManhuntClient.view.preyItems(),
                        value -> ManhuntClient.configure(role + "Items", GSON.toJson(value)), ManhuntYaclConfig::canEdit))
                .group(defaults.build()).group(items("default_items", () -> hunter ? ManhuntDefaults.get().hunterItems : ManhuntDefaults.get().preyItems, value -> {
                    if (hunter) ManhuntDefaults.get().hunterItems = List.copyOf(value); else ManhuntDefaults.get().preyItems = List.copyOf(value); ManhuntDefaults.save();
                }, () -> true)).build();
    }
    private static ListOption<String> items(String name, Supplier<List<String>> getter, Consumer<List<String>> setter, BooleanSupplier allowed) {
        return track(ListOption.<String>createBuilder().name(text(name)).description(OptionDescription.of(text("items_hint")))
                .binding(List.of(), () -> Objects.requireNonNullElse(getter.get(), List.of()), setter)
                .initial("minecraft:bread 16").controller(StringControllerBuilder::create).maximumNumberOfEntries(ManhuntLoadout.MAX_ITEMS)
                .available(allowed.getAsBoolean()).collapsed(false).build(), allowed);
    }
    private static Option<String> difficulty(String role, Supplier<String> getter, Consumer<String> setter, BooleanSupplier allowed) {
        return track(Option.<String>createBuilder().name(text(role + "_difficulty")).description(OptionDescription.of(text("difficulty_hint")))
                .binding("easy", getter, setter).controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntDefaults.DIFFICULTIES)
                        .formatValue(value -> Component.translatable("bingo.card_difficulty." + value)))
                .available(allowed.getAsBoolean()).build(), allowed);
    }
    private static List<String> dimensions() {
        return ManhuntClient.view != null && ManhuntClient.view.dimensions() != null && !ManhuntClient.view.dimensions().isEmpty()
                ? ManhuntClient.view.dimensions() : List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");
    }
    private static Component dimensionName(String id) {
        return switch (id) {
            case "minecraft:overworld" -> text("dimension.overworld");
            case "minecraft:the_nether" -> text("dimension.nether");
            case "minecraft:the_end" -> text("dimension.end");
            default -> Component.literal(id);
        };
    }
    private static <T extends Option<?>> T track(T option, BooleanSupplier predicate) { availability.put(option, predicate); return option; }
    private static boolean canConfigure() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.mayConfigure(); }
    private static boolean canEdit() { return canConfigure() && ManhuntClient.view.enabled(); }
    private static boolean canJoin() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.enabled(); }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
}
