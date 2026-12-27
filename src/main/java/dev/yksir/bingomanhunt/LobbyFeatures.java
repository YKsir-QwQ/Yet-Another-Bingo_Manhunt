package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import static dev.yksir.bingomanhunt.NativeLobbyUi.Access.*;

public final class LobbyFeatures {
    private LobbyFeatures() {}
    public static final List<String> KEYS = List.of("OptionsPreviewCard", "OptionsKeepInventory", "OptionsElytra", "OptionsNightVis", "OptionsAllowPvp", "OptionsUnlockRecipes", "team_chest", "team_tp", "vanilla_locator_bar");
    private static Component nativeText(String name) {
        return Component.translatable((String) BingoAccess.call(BingoAccess.staticField("me.jfenn.bingo.generated.StringKey", name), "getKey"));
    }
    public static final double HEIGHT = .3;
    public static Vector3d position(Vector3d origin, int index) {
        return new Vector3d(origin).add(index == 8 ? 0 : index % 2 == 0 ? -.65 : .65, -.9 - (index / 2) * .425, 0);
    }
    /** Add-on toggles fit in the free space below Bingo's spawn distance control. */
    public static void extras(Object page, Vector3d origin, double width) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -1.3, 0), width, Component.translatable("bingo_manhunt.extra_modes"));
        double half = (width - .1) / 2;
        toggle(page, new Vector3d(origin).add(0, -1.8, 0), width, .4, "hardcore",
                () -> ManhuntRuntime.current().data.hardcore, LobbyLayout.MODE_TEXT_SCALE);
        for (int i = 6; i < KEYS.size(); i++) {
            double x = (i == 8 ? 0 : i == 6 ? -1 : 1) * (half + .1) / 2;
            extra(page, new Vector3d(origin).add(x, i == 8 ? -2.6 : -2.2, 0), i == 8 ? width : half, i);
        }
    }
    private static void toggle(Object page, Vector3d position, double width, double height, String key,
                               java.util.function.BooleanSupplier active, float scale) {
        NativeLobbyUi.textOnlyButton(page, position, width, height, () -> Component.translatable("bingo_manhunt." + key),
                active, player -> {
                    var runtime = ManhuntRuntime.current();
                    if (key.equals("vanilla_locator_bar")) runtime.toggleLocatorBar();
                    else runtime.configure(Map.of(switch (key) {
                        case "team_chest" -> "teamChest";
                        case "team_tp" -> "teamTeleport";
                        default -> key;
                    }, Boolean.toString(!active.getAsBoolean())));
                }, () -> List.of(Component.translatable("bingo_manhunt." + key).withColor(key.equals("hardcore") ? 0xff5555 : 0x55ff55),
                        Component.translatable("bingo_manhunt." + key + ".hint")), scale);
    }
    private static void extra(Object page, Vector3d position, double width, int index) {
        toggle(page, position, width, HEIGHT, KEYS.get(index),
                () -> index == 6 ? ManhuntRuntime.current().data.teamChest : index == 7
                        ? ManhuntRuntime.current().data.teamTeleport : ManhuntRuntime.current().locatorBarEnabled(), .4f);
    }
    public static void register(Object component, Vector3d origin, Object service) {
        NativeLobbyUi.title(component, new Vector3d(origin).add(0, -0.5, 0), 2.5, nativeText("OptionsFeatures"));
        String[] getters = {"getShowPreviewCard", "isKeepInventory", "isElytra", "isNightVision", "isPvpEnabled", "isUnlockRecipes"};
        String[] toggles = {"togglePreviewCard", "toggleKeepInventory", "toggleElytra", "toggleNightVision", "togglePvp", "toggleUnlockRecipes"};
        var access = List.of(PREVIEW, CONFIGURE, ELYTRA, NIGHT_VISION, PVP, CONFIGURE);
        for (int i = 0; i < KEYS.size(); i++) {
            int index = i; String key = KEYS.get(i);
            if (index >= 6) {
                extra(component, position(origin, i), index == 8 ? 2.5 : 1.2, index);
                continue;
            }
            java.util.function.BooleanSupplier selected = () -> (boolean) BingoAccess.call(service, getters[index]);
            NativeLobbyUi.textOnlyButton(component, position(origin, i), 1.2, HEIGHT, () -> nativeText(key), selected,
                    player -> BingoAccess.call(service, toggles[index], !selected.getAsBoolean()),
                    () -> List.of(nativeText(key).copy().withColor(0x55ff55), index == 1
                            ? Component.translatable("gamerule.minecraft.keep_inventory") : nativeText(key + "Tooltip")), .4f, access.get(index));
        }
    }
}
