package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.ManhuntMatch;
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
                    player -> ManhuntRuntime.current().toggleMode(NativeLobbyUi.player(player)), LobbyManhuntOption::tooltip,
                    NativeLobbyUi.NATIVE_TEXT_SCALE);
        } catch (RuntimeException e) { ManhuntMod.LOG.error("Could not add the Manhunt tab; preserving the original Bingo options", e); }
    }
    static java.util.List<Component> tooltip() {
        var runtime = ManhuntRuntime.current();
        var data = runtime == null ? null : runtime.data;
        var lines = new java.util.ArrayList<Component>();
        lines.add(Component.translatable("bingo_manhunt.mode").withColor(0x55ff55));
        lines.add(Component.translatable("bingo_manhunt.mode.description"));
        lines.add(Component.translatable(data != null && !data.hardcore && data.preyFreeRespawn
                ? "bingo_manhunt.mode.respawn_win_hint" : "bingo_manhunt.mode.win_hint"));
        if (data == null || data.sealSingle || data.sealLines)
            lines.add(Component.translatable("bingo_manhunt.mode.seal_hint", data == null ? ManhuntMatch.DEFAULT_SEAL_SECONDS : data.sealSeconds));
        lines.add(Component.translatable("bingo_manhunt.hunter_goal.hint"));
        return lines;
    }
}
