package dev.yksir.bingospectator;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Optional in-world lobby entrypoint. Does not require either Bingo or Manhunt. */
public final class SpectatorSettingsEntry implements Consumer<ServerPlayer> {
    @Override public void accept(ServerPlayer player) {
        if (!SpectatorMod.sendSettings(player, true, false))
            player.sendOverlayMessage(Component.translatableWithFallback("bingo_spectator.settings.missing_client",
                    "请安装或更新 Bingo Spectator 客户端模组").withColor(0xffad82));
    }
}
