package dev.yksir.bingomanhunt;

import java.util.UUID;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.text.IText;
import net.minecraft.network.chat.Component;

public final class ManhuntOpeningText {
    private ManhuntOpeningText() {}
    public static void send(IPlayerHandle player, IText originalTitle, IText originalSubtitle) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && runtime.enabled()) {
            UUID id = player.getUuid();
            boolean hunter = BingoBridge.available() ? BingoBridge.players(BingoBridge.HUNTERS).contains(id)
                    : runtime.match != null && runtime.match.hunters().contains(id);
            boolean prey = BingoBridge.available() ? BingoBridge.players(BingoBridge.PREY).contains(id)
                    : runtime.match != null && runtime.match.prey().contains(id);
            if (hunter || prey) {
                String role = hunter ? "hunter" : "prey";
                player.sendTitle((IText) NativeLobbyUi.text(Component.translatable("bingo_manhunt.start." + role + ".title")
                                .withColor(hunter ? 0xff5555 : 0x5555ff)),
                        (IText) NativeLobbyUi.text(Component.translatable(hunter && runtime.data.preyFreeRespawn
                                ? "bingo_manhunt.start.hunter.respawn_subtitle" : "bingo_manhunt.start." + role + ".subtitle")));
                return;
            }
        }
        player.sendTitle(originalTitle, originalSubtitle);
    }
}
