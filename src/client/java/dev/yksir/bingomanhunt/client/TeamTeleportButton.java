package dev.yksir.bingomanhunt.client;

import java.util.Set;
import me.jfenn.bingo.client.common.hud.screen.BingoHudScreen;
import me.jfenn.bingo.client.impl.screen.ScreenImpl;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class TeamTeleportButton {
    private TeamTeleportButton() {}
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ScreenImpl bingo) || !(bingo.getImpl() instanceof BingoHudScreen)) return;
            var button = Button.builder(Component.translatable("bingo_manhunt.team_tp.select"),
                    b -> client.gui.setScreen(new TeammateSelectionScreen(screen))).bounds(Math.max(4, width - 112), 8, 104, 20).build();
            button.setTooltip(Tooltip.create(Component.translatable("bingo_manhunt.team_tp.cost")));
            update(button); bingo.bingoAddDrawableChild(button);
            ScreenEvents.beforeTick(screen).register(s -> update(button));
            var chest = Button.builder(Component.translatable("bingo_manhunt.team_chest"),
                    b -> ManhuntClient.send("open_team_chest", "unused", "")).bounds(Math.max(4, width - 112), 32, 104, 20).build();
            chest.visible = ManhuntClient.view != null && ManhuntClient.view.chestAvailable();
            bingo.bingoAddDrawableChild(chest);
            ScreenEvents.beforeTick(screen).register(s -> chest.visible = ManhuntClient.view != null && ManhuntClient.view.chestAvailable());
            var spectator = Button.builder(Component.translatable("bingo_manhunt.spectate.select"),
                    b -> client.gui.setScreen(new TargetSelectionScreen(screen, true))).bounds(Math.max(4, width - 112), 56, 104, 20).build();
            spectator.visible = spectatorVisible(); bingo.bingoAddDrawableChild(spectator);
            ScreenEvents.beforeTick(screen).register(s -> spectator.visible = spectatorVisible());
        });
    }
    private static void update(Button button) {
        var view = ManhuntClient.view;
        button.visible = view != null && view.enabled() && view.teamTeleport() && "PLAYING".equals(view.phase()) && ("hunter".equals(view.role()) || "prey".equals(view.role()));
        button.active = button.visible && view.teammates() != null && !view.teammates().isEmpty();
    }
    private static boolean spectatorVisible() {
        var view = ManhuntClient.view;
        return view != null && view.enabled() && "PLAYING".equals(view.phase()) && ("eliminated".equals(view.role()) || "spectator".equals(view.role()));
    }
}
