package dev.yksir.bingomanhunt.client;

import dev.yksir.bingomanhunt.BingoAccess;
import dev.yksir.bingomanhunt.NativeLobbyUi;
import java.util.*;
import kotlin.Unit;
import me.jfenn.bingo.client.impl.screen.button.ButtonImpl;
import me.jfenn.bingo.client.platform.screen.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.joml.Vector2i;

/** Lives inside BingoHudScreen, including every HUD update, animation and widget rebuild. */
public final class BingoScreenActions {
    private final Object hud;
    private final IMutableScreenHelper helper;
    private final IButton teleport, chest, spectate, backpack;
    private int teleportCooldown = -1;
    public BingoScreenActions(Object hud) {
        this.hud = hud;
        helper = (IMutableScreenHelper) BingoAccess.field(hud, "helper");
        var factory = (IButtonFactory) BingoAccess.field(hud, "buttonFactory");
        teleport = button(factory, "team_tp.select", () -> Minecraft.getInstance().gui.setScreen(new TeammateSelectionScreen(helper.getScreen())));
        ((ButtonImpl) teleport).getButton().setTooltip(Tooltip.create(Component.translatable("bingo_manhunt.team_tp.cost")));
        chest = button(factory, "team_chest", () -> {
            // The native Y screen may pause an integrated server. Resume before asking it to open a container.
            Minecraft.getInstance().gui.setScreen(null);
            ManhuntClient.send("open_team_chest", "unused", "");
        });
        spectate = button(factory, "spectate.select", () -> Minecraft.getInstance().gui.setScreen(new TargetSelectionScreen(helper.getScreen(), true)));
        backpack = button(factory, "spectator_backpack", () -> Minecraft.getInstance().gui.setScreen(new SpectatorBackpackScreen(helper.getScreen())));
    }
    private static IButton button(IButtonFactory factory, String key, Runnable click) {
        var textures = (IButtonFactory.ButtonTextures) BingoAccess.staticCall("me.jfenn.bingo.client.common.ConstantsKt", "getBUTTON_GAME_GENERIC");
        IButton button = factory.createNinePatchButton(8, new Vector2i(200, 20), textures);
        button.setMessage((me.jfenn.bingo.platform.text.IText) NativeLobbyUi.text(Component.translatable("bingo_manhunt." + key)));
        button.getOnClick().invoke((kotlin.jvm.functions.Function1<Unit, Unit>) ignored -> { click.run(); return Unit.INSTANCE; });
        return button;
    }
    public void install() {
        helper.addButton(teleport); helper.addButton(chest); helper.addButton(spectate); helper.addButton(backpack);
        layout();
    }
    public void layout() {
        var view = ManhuntClient.view;
        boolean inGame = view != null && "PLAYING".equals(view.phase()) && !(boolean) BingoAccess.field(hud, "isClosing");
        boolean playing = inGame && BingoAccess.field(hud, "gameOver") == null;
        visible(teleport, playing && view.teamTeleport() && view.teammates() != null && !view.teammates().isEmpty());
        int cooldown = view == null ? 0 : view.teamTeleportCooldownSeconds();
        if (cooldown > 0) teleport.setActive(false);
        if (teleportCooldown != cooldown) {
            teleportCooldown = cooldown;
            ((ButtonImpl) teleport).getButton().setTooltip(Tooltip.create(Component.translatable("bingo_manhunt.team_tp.cost").append("\n")
                    .append(Component.translatable(cooldown > 0 ? "bingo_manhunt.team_tp.cooldown" : "bingo_manhunt.team_tp.cooldown_hint", cooldown))));
        }
        visible(chest, playing && view.chestAvailable());
        visible(spectate, inGame && view.spectator());
        visible(backpack, inGame && view.spectator() && SpectatorInventoryView.backpack());
        int x = (int) BingoAccess.field(hud, "sidebarX") + 12;
        int width = Math.max(24, (int) BingoAccess.field(hud, "sidebarWidth") - 24);
        int y = (int) BingoAccess.field(hud, "lastButtonY");
        for (IButton button : List.of(spectate, backpack, chest, teleport)) {
            if (!((ButtonImpl) button).getButton().visible) continue;
            y -= 24; button.setPosition(new Vector2i(x, y)); button.setSize(new Vector2i(width, 20));
        }
        // Reserve a real section of the sidebar instead of covering the message history.
        BingoAccess.call(BingoAccess.field(hud, "messagesWidget"), "setHeight", Math.max(0, y - 10));
    }
    private static void visible(IButton button, boolean visible) { ((ButtonImpl) button).getButton().visible = visible; button.setActive(visible); }
}
