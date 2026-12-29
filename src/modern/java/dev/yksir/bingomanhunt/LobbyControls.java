package dev.yksir.bingomanhunt;

import java.util.List;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import me.jfenn.bingo.common.menu.*;
import me.jfenn.bingo.platform.IDisplayEntity;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.text.IText;
import org.joml.Vector3d;

/** Bingo 3.x routes menu actions through individual permission nodes. */
public final class LobbyControls {
    private LobbyControls() {}
    public static final String PERMISSION = "Lme/jfenn/bingo/platform/permission/IPermissionNode;";

    static void tile(MenuComponent page, Vector3d position, String icon, IText label, Property<IText> caption,
                     float scale, Property<List<IText>> tooltip, Property<Boolean> active,
                     String block, IDisplayEntity.Brightness brightness, double width, double height,
                     NativeLobbyUi.Access access, Function1<IPlayerHandle, Unit> click) {
        var permissions = page.getPermissions();
        var permission = switch (access) {
            case JOIN -> permissions.getTeamJoin();
            case START -> permissions.getGameStart();
            case MODE -> permissions.getOptionsMode();
            case PREVIEW -> permissions.getOptionsPreviewCard();
            case ELYTRA -> permissions.getOptionsElytra();
            case NIGHT_VISION -> permissions.getOptionsNightVision();
            case PVP -> permissions.getOptionsPvp();
            case CONFIGURE -> permissions.getOptionsLobbyMenu();
        };
        ButtonKt.registerTileButton(page, position, icon, label, caption, scale, null, tooltip,
                active, block, brightness, width, height, permission, click);
    }

    static void number(MenuComponent page, Vector3d position, double width, MutableProperty<Integer> value,
                       Property<Integer> minimum, Property<Integer> maximum, Function1<Integer, IText> format) {
        NumberInputKt.registerNumberInput(page, position, width, .3, value, minimum, maximum, 1,
                format, null, () -> true, "-", "+", page.getPermissions().getOptionsGoal(), (player, n) -> Unit.INSTANCE);
    }

    static void radio(MenuComponent page, Vector3d origin, double width, double height, IText title,
                      List<IText> options, MutableProperty<Integer> selected) {
        RadioMenuKt.registerRadioMenu(page, origin, width, height, title, options, List.of(),
                Math.max(1, Math.min(3, options.size())), selected, page.getPermissions().getOptionsSpawnDimension(),
                (player, i) -> Unit.INSTANCE);
    }
}
