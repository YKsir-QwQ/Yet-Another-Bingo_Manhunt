package dev.yksir.bingomanhunt;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import me.jfenn.bingo.common.options.OptionsService;
import me.jfenn.bingo.generated.StringKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3d;
import static dev.yksir.bingomanhunt.NativeLobbyUi.Access.*;

/** Independent columns of the hunt settings, plus the add-on area of the ordinary features page. */
public final class LobbyFeatures {
    private LobbyFeatures() {}
    static final double HEIGHT = .3, WIDTH = 1.95;
    static Vector3d row(Vector3d origin, int index, int rows) {
        // All columns start beneath their titles and finish flush with the back button.
        return new Vector3d(origin).add(0, -.9 - index * 1.7 / (rows - 1), 0);
    }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }

    /** Fabric discovers this hook only if the standalone mod provides a settings screen. */
    @SuppressWarnings("unchecked")
    static Consumer<ServerPlayer> observerSettings() {
        var hooks = FabricLoader.getInstance().getEntrypoints("bingo:observer_settings", Consumer.class);
        return hooks.isEmpty() ? null : hooks.getFirst();
    }
    private static void observerButton(Object page, Vector3d position, double width, Consumer<ServerPlayer> open) {
        NativeLobbyUi.action(page, position, width, HEIGHT, null,
                () -> text("lobby.observe").copy().withColor(0x9ce8ff), true,
                handle -> open.accept(NativeLobbyUi.player(handle)),
                () -> List.of(text("lobby.observe.hint")), width < 1.2 ? .4f : .6f);
    }
    /** Ordinary Bingo keeps its native options, with the add-on controls below spawn distance. */
    public static void extras(Object page, Vector3d origin, double width) {
        extras(page, origin, width, observerSettings());
    }
    static void extras(Object page, Vector3d origin, double width, Consumer<ServerPlayer> open) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -1.3, 0), width, text("lobby.more"));
        double half = (width - .1) / 2;
        double offset = (half + .1) / 2;
        toggle(page, new Vector3d(origin).add(0, -1.8, 0), width, .4, "hardcore", "hardcore",
                () -> ManhuntRuntime.current().data.hardcore, LobbyLayout.MODE_TEXT_SCALE);
        toggle(page, new Vector3d(origin).add(-offset, -2.2, 0), half, HEIGHT, "team_chest", "teamChest",
                () -> ManhuntRuntime.current().data.teamChest, .4f);
        toggle(page, new Vector3d(origin).add(offset, -2.2, 0), half, HEIGHT, "team_tp", "teamTeleport",
                () -> ManhuntRuntime.current().data.teamTeleport, .4f);
        locator(page, new Vector3d(origin).add(open == null ? 0 : -offset, -2.6, 0), open == null ? width : half);
        if (open != null) observerButton(page, new Vector3d(origin).add(offset, -2.6, 0), half, open);
    }
    private static List<Component> hint(String key) {
        return List.of(text(key).copy().withColor(key.equals("hardcore") ? 0xff5555 : 0x55ff55), text(key + ".hint"));
    }
    private static void toggle(Object page, Vector3d position, double width, double height, String key, String setting,
                               BooleanSupplier active, float scale) {
        Consumer<Object> click = player -> ManhuntRuntime.current().configure(
                java.util.Map.of(setting, Boolean.toString(!active.getAsBoolean())));
        Supplier<Component> label = key.equals("hardcore") ? ManhuntUiText::hardcoreLabel : () -> text(key);
        if (width < 1.2) NativeLobbyUi.textOnlyButton(page, position, width, height, label, active, click, () -> hint(key), scale);
        else NativeLobbyUi.toggle(page, position, width, height, label, active, click, () -> hint(key), scale, CONFIGURE);
    }
    private static void locator(Object page, Vector3d position, double width) {
        NativeLobbyUi.textOnlyButton(page, position, width, HEIGHT, () -> text("vanilla_locator_bar"),
                () -> ManhuntRuntime.current().locatorBarEnabled(), player -> ManhuntRuntime.current().toggleLocatorBar(),
                () -> hint("vanilla_locator_bar"), width < 1.2 ? .4f : .6f);
    }
    /** The final row is reserved for Bingo's reroll action, which regenerates both boards. */
    static void tools(Object page, Vector3d origin, Consumer<ServerPlayer> open) {
        int rows = open == null ? 4 : 5;
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), WIDTH, text("lobby.tools"));
        toggle(page, row(origin, 0, rows), WIDTH, HEIGHT, "team_chest", "teamChest",
                () -> ManhuntRuntime.current().data.teamChest, .6f);
        toggle(page, row(origin, 1, rows), WIDTH, HEIGHT, "team_tp", "teamTeleport",
                () -> ManhuntRuntime.current().data.teamTeleport, .6f);
        locator(page, row(origin, 2, rows), WIDTH);
        if (open != null) observerButton(page, row(origin, 3, rows), WIDTH, open);
    }
    static void special(Object page, Vector3d origin) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), WIDTH, text("lobby.special"));
        int i = 0;
        for (var mode : HuntCardMode.values()) {
            NativeLobbyUi.toggle(page, row(origin, i++, 5), WIDTH, HEIGHT,
                    mode::caption, mode::enabled, player -> mode.toggle(),
                    () -> List.of(mode.caption().withColor(0x55ff55),
                            Component.translatable(mode.hint.getKey())), .64f, MODE);
        }
        NativeLobbyUi.toggle(page, row(origin, 3, 5), WIDTH, HEIGHT, ManhuntUiText::dizzyLabel,
                () -> ManhuntRuntime.current().data.dizzy, player -> ManhuntRuntime.current().configure(
                        java.util.Map.of("dizzy", Boolean.toString(!ManhuntRuntime.current().data.dizzy))),
                () -> hint("dizzy"), .70f, CONFIGURE);
        toggle(page, row(origin, 4, 5), WIDTH, HEIGHT, "hardcore", "hardcore",
                () -> ManhuntRuntime.current().data.hardcore, .70f);
    }
    /** Only native switches that affect play with two independent faction boards. */
    static void world(Object page, Vector3d origin, OptionsService options) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), WIDTH, text("lobby.world"));
        feature(page, row(origin, 0, 5), WIDTH, StringKey.OptionsPreviewCard, StringKey.OptionsPreviewCardTooltip,
                options::getShowPreviewCard, options::togglePreviewCard, PREVIEW);
        feature(page, row(origin, 1, 5), WIDTH, StringKey.OptionsKeepInventory, null,
                options::isKeepInventory, options::toggleKeepInventory, CONFIGURE);
        feature(page, row(origin, 2, 5), WIDTH, StringKey.OptionsElytra, StringKey.OptionsElytraTooltip,
                options::isElytra, options::toggleElytra, ELYTRA);
        feature(page, row(origin, 3, 5), WIDTH, StringKey.OptionsUnlockRecipes, StringKey.OptionsUnlockRecipesTooltip,
                options::isUnlockRecipes, options::toggleUnlockRecipes, CONFIGURE);
        feature(page, row(origin, 4, 5).add(-.5125, 0, 0), .925, StringKey.OptionsNightVisShort, StringKey.OptionsNightVisTooltip,
                options::isNightVision, options::toggleNightVision, NIGHT_VISION);
        feature(page, row(origin, 4, 5).add(.5125, 0, 0), .925, StringKey.OptionsAllowPvpShort, StringKey.OptionsAllowPvpTooltip,
                options::isPvpEnabled, options::togglePvp, PVP);
    }
    private static void feature(Object page, Vector3d pos, double width, StringKey key, StringKey tooltip,
                                BooleanSupplier selected, Consumer<Boolean> change, NativeLobbyUi.Access access) {
        Supplier<Component> title = () -> Component.translatable(key.getKey());
        Consumer<Object> click = player -> change.accept(!selected.getAsBoolean());
        Supplier<List<Component>> hint =
                () -> List.of(Component.translatable(key.getKey()).withColor(0x55ff55),
                        Component.translatable(tooltip == null ? "gamerule.minecraft.keep_inventory" : tooltip.getKey()));
        if (width < 1) NativeLobbyUi.textOnlyButton(page, pos, width, HEIGHT, title, selected, click, hint, .50f, access);
        else NativeLobbyUi.toggle(page, pos, width, HEIGHT, title, selected, click, hint, .63f, access);
    }
}
