package dev.yksir.bingomanhunt;

import net.minecraft.network.chat.Component;
import org.joml.Vector3d;

/** Entry to the Manhunt tab in the original Bingo lobby. */
public final class LobbyManhuntOption {
    private LobbyManhuntOption() {}
    public static void register(Object component, Vector3d origin) {
        try {
            NativeLobbyUi.button(component, new Vector3d(origin).add(-0.65, -2.6, 0), 1.2, 0.4,
                    () -> Component.translatable("bingo_manhunt.mode"),
                    () -> ManhuntRuntime.current() != null && ManhuntRuntime.current().enabled(), false,
                    player -> ManhuntRuntime.current().toggleMode(NativeLobbyUi.player(player)), () -> java.util.List.of(
                            Component.translatable("bingo_manhunt.mode").withColor(0x55ff55),
                            Component.translatable("bingo_manhunt.mode.description"),
                            Component.translatable(ManhuntRuntime.current() != null && ManhuntRuntime.current().data.preyFreeRespawn ? "bingo_manhunt.mode.respawn_win_hint" : "bingo_manhunt.mode.win_hint"),
                            Component.translatable("bingo_manhunt.mode.seal_hint", ManhuntRuntime.current() == null ? 300 : ManhuntRuntime.current().data.sealSeconds)), NativeLobbyUi.NATIVE_TEXT_SCALE);
        } catch (RuntimeException e) { ManhuntMod.LOG.error("Could not add the Manhunt tab; preserving the original Bingo options", e); }
    }
}
