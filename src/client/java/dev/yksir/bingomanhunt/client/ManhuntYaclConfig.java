package dev.yksir.bingomanhunt.client;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.yksir.bingomanhunt.*;
import java.util.*;
import java.util.function.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Adds a category to Bingo's existing YACL screen, keeping every original category. */
public final class ManhuntYaclConfig {
    private static final Set<Screen> focus = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Option<?>, BooleanSupplier> availability = new WeakHashMap<>();
    private ManhuntYaclConfig() {}
    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3"); }
    public static Screen open(Screen parent, boolean selectManhunt) {
        if (!installed()) return new AlertScreen(() -> Minecraft.getInstance().gui.setScreen(parent),
                text("config"), text("missing_yacl"));
        Object helper = BingoAccess.singleton("me.jfenn.bingo.client.entrypoint.ModMenuEntrypointHelper");
        Object integration = BingoAccess.call(helper, "getYaclIntegration");
        Screen screen = (Screen) BingoAccess.call(integration, "buildConfigScreen", parent);
        if (selectManhunt && screen != null) focus.add(screen);
        return screen;
    }
    public static void focusIfRequested(Screen screen) {
        if (!focus.remove(screen)) return;
        if (screen instanceof YACLScreen yacl && yacl.tabNavigationBar != null)
            yacl.tabNavigationBar.selectTab(yacl.tabNavigationBar.getTabs().size() - 1, false);
    }
    public static void onServerState() {
        if (!installed()) return;
        availability.forEach((option, predicate) -> {
            option.setAvailable(predicate.getAsBoolean());
            if (!(option instanceof ButtonOption) && !option.changed()) option.forgetPendingValue();
        });
    }
    public static ConfigCategory category() {
        OptionGroup.Builder defaults = OptionGroup.createBuilder().name(text("defaults"))
                .description(OptionDescription.of(text("defaults_hint"))).collapsed(false);
        defaults.option(difficulty("hunter", () -> ManhuntDefaults.get().hunterDifficulty, value -> {
            ManhuntDefaults.get().hunterDifficulty = value; ManhuntDefaults.save();
        }, () -> true));
        defaults.option(difficulty("prey", () -> ManhuntDefaults.get().preyDifficulty, value -> {
            ManhuntDefaults.get().preyDifficulty = value; ManhuntDefaults.save();
        }, () -> true));
        defaults.option(Option.<Boolean>createBuilder().name(text("show_tracking_bar"))
                .description(OptionDescription.of(text("show_tracking_bar.hint")))
                .binding(true, () -> ManhuntDefaults.get().showTrackingBar, value -> {
                    ManhuntDefaults.get().showTrackingBar = value; ManhuntDefaults.save();
                }).controller(BooleanControllerBuilder::create).build());

        OptionGroup.Builder current = OptionGroup.createBuilder().name(text("current_world"))
                .description(OptionDescription.of(text("current_hint"))).collapsed(false);
        current.option(track(ButtonOption.createBuilder().name(text("enable_mode")).text(text("enable_mode"))
                .description(OptionDescription.of(text("enable_hint")))
                .action(screen -> ManhuntClient.send("enable", "source", "yacl"))
                .available(canEnable()).build(), ManhuntYaclConfig::canEnable));
        current.option(difficulty("hunter", () -> currentDifficulty("hunter"), value -> ManhuntClient.configure("hunter", value), ManhuntYaclConfig::canEdit));
        current.option(difficulty("prey", () -> currentDifficulty("prey"), value -> ManhuntClient.configure("prey", value), ManhuntYaclConfig::canEdit));
        current.option(track(Option.<Boolean>createBuilder().name(text("show_tracking_bar"))
                .description(OptionDescription.of(text("show_tracking_bar.hint")))
                .binding(true, () -> ManhuntClient.view != null && ManhuntClient.view.showTrackingBar(),
                        value -> ManhuntClient.configure("tracking", Boolean.toString(value)))
                .controller(BooleanControllerBuilder::create).available(canEdit()).build(), ManhuntYaclConfig::canEdit));
        for (String role : List.of("hunter", "prey"))
            current.option(track(ButtonOption.createBuilder().name(text("join_" + role)).text(text("join_" + role))
                    .action(screen -> ManhuntClient.send("join", "role", role)).available(canJoin()).build(), ManhuntYaclConfig::canJoin));
        return ConfigCategory.createBuilder().name(text("mode")).group(current.build()).group(defaults.build()).build();
    }
    private static Option<String> difficulty(String role, Supplier<String> getter, Consumer<String> setter, BooleanSupplier allowed) {
        return track(Option.<String>createBuilder().name(text(role + "_difficulty"))
                .description(OptionDescription.of(text("difficulty_hint"))).binding("easy", getter, setter)
                .controller(option -> CyclingListControllerBuilder.create(option).values(ManhuntDefaults.DIFFICULTIES)
                        .formatValue(value -> Component.translatable("bingo.card_difficulty." + value)))
                .available(allowed.getAsBoolean()).build(), allowed);
    }
    private static <T extends Option<?>> T track(T option, BooleanSupplier predicate) { availability.put(option, predicate); return option; }
    private static boolean canConfigure() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.mayConfigure(); }
    private static boolean canEdit() { return canConfigure() && ManhuntClient.view.enabled(); }
    private static boolean canEnable() { return canConfigure() && !ManhuntClient.view.enabled(); }
    private static boolean canJoin() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.enabled(); }
    private static String currentDifficulty(String role) {
        return ManhuntClient.view == null ? "easy" : role.equals("hunter") ? ManhuntClient.view.hunterDifficulty() : ManhuntClient.view.preyDifficulty();
    }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
}
