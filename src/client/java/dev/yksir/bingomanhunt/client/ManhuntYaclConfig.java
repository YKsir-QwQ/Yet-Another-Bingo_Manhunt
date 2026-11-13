package dev.yksir.bingomanhunt.client;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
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
        return YetAnotherConfigLib.createBuilder().title(text("config")).category(category()).save(() -> {}).build().generateScreen(parent);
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
        current.option(track(Option.<Boolean>createBuilder().name(text("dizzy"))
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
        var defaults = OptionGroup.createBuilder().name(text("defaults")).description(OptionDescription.of(text("defaults_hint")))
                .option(Option.<Boolean>createBuilder().name(text("dizzy"))
                        .description(OptionDescription.of(text("dizzy.hint")))
                        .binding(false, () -> ManhuntDefaults.get().dizzy, value -> { ManhuntDefaults.get().dizzy = value; ManhuntDefaults.save(); })
                        .controller(BooleanControllerBuilder::create).build())
                .option(Option.<Integer>createBuilder().name(text("shuffle_interval"))
                        .description(OptionDescription.of(text("shuffle_interval.hint")))
                        .binding(10, () -> ManhuntDefaults.get().shuffleMinutes, value -> { ManhuntDefaults.get().shuffleMinutes = value; ManhuntDefaults.save(); })
                        .controller(option -> IntegerFieldControllerBuilder.create(option).min(1).max(1440)).build()).build();
        return ConfigCategory.createBuilder().name(text("mode")).group(current.build()).group(defaults)
                .group(OptionGroup.createBuilder().name(text("rules")).option(LabelOption.create(text("rules.hint"))).build()).build();
    }
    private static <T extends Option<?>> T track(T option, BooleanSupplier predicate) { availability.put(option, predicate); return option; }
    private static boolean canConfigure() { return ManhuntClient.view != null && ManhuntClient.view.lobby() && ManhuntClient.view.mayConfigure(); }
    private static boolean canEdit() { return canConfigure() && ManhuntClient.view.enabled(); }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
}
