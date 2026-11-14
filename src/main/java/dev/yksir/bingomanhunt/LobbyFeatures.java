package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;

public final class LobbyFeatures {
    private LobbyFeatures() {}
    public static final List<String> KEYS = List.of("OptionsPreviewCard", "OptionsKeepInventory", "OptionsElytra", "OptionsNightVis", "OptionsAllowPvp", "OptionsUnlockRecipes", "team_chest", "team_tp", "vanilla_locator_bar");
    private static Component nativeText(String name) {
        return Component.translatable((String) BingoAccess.call(BingoAccess.staticField("me.jfenn.bingo.generated.StringKey", name), "getKey"));
    }
    public static Vector3d position(Vector3d origin, int index) {
        return new Vector3d(origin).add(index == 8 ? 0 : index % 2 == 0 ? -0.65 : 0.65, -1.05 - (index / 2) * 0.53, 0);
    }
    public static void register(Object component, Vector3d origin, Object service) {
        NativeLobbyUi.title(component, new Vector3d(origin).add(0, -0.5, 0), 2.5, nativeText("OptionsFeatures"));
        String[] getters = {"getShowPreviewCard", "isKeepInventory", "isElytra", "isNightVision", "isPvpEnabled", "isUnlockRecipes"};
        String[] toggles = {"togglePreviewCard", "toggleKeepInventory", "toggleElytra", "toggleNightVision", "togglePvp", "toggleUnlockRecipes"};
        for (int i = 0; i < KEYS.size(); i++) {
            int index = i; String key = KEYS.get(i);
            java.util.function.BooleanSupplier selected = () -> index < 6 ? (boolean) BingoAccess.call(service, getters[index])
                    : index == 6 ? ManhuntRuntime.current().data.teamChest : index == 7 ? ManhuntRuntime.current().data.teamTeleport : ManhuntRuntime.current().locatorBarEnabled();
            java.util.function.Supplier<Component> label = () -> index < 6 ? nativeText(key) : Component.translatable("bingo_manhunt." + key);
            NativeLobbyUi.textOnlyButton(component, position(origin, i), i == 8 ? 2.5 : 1.2, 0.43, label, selected, player -> {
                if (index < 6) BingoAccess.call(service, toggles[index], !selected.getAsBoolean());
                else if (index == 8) ManhuntRuntime.current().toggleLocatorBar();
                else ManhuntRuntime.current().configure(Map.of(index == 6 ? "teamChest" : "teamTeleport", Boolean.toString(!selected.getAsBoolean())));
            }, () -> {
                var title = label.get().copy().withColor(0x55ff55);
                if (index < 6 && index != 1) return List.of(title, nativeText(key + "Tooltip"));
                if (index == 1) return List.of(title, Component.translatable("gamerule.minecraft.keep_inventory"));
                return List.of(title, Component.translatable("bingo_manhunt." + key + ".hint"));
            });
        }
    }
}
