package dev.yksir.bingomanhunt;

import java.util.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;

public final class LobbyRolePanels {
    private static final Map<Object, Integer> starts = new WeakHashMap<>();
    private LobbyRolePanels() {}
    public static void begin(Object component) { starts.put(component, NativeLobbyUi.entityCount(component)); }
    public static void finish(Object component, Vector3d origin, boolean teams) {
        Integer from = starts.remove(component);
        if (from == null) return;
        try {
            NativeLobbyUi.branch(component, from, ManhuntSpawns::active, replacement -> {
                double width = teams ? 2.0 : 1.6;
                NativeLobbyUi.title(replacement, new Vector3d(origin).add(0, -0.5, 0), width,
                        Component.translatable(teams ? "bingo_manhunt.choose_team" : "bingo_manhunt.role_settings"));
                int i = 0;
                for (String role : List.of("hunter", "prey")) {
                    String id = role.equals("hunter") ? BingoBridge.HUNTERS : BingoBridge.PREY;
                    NativeLobbyUi.button(replacement, new Vector3d(origin).add(0, -1.1 - i++ * 0.6, 0), width, 0.5,
                            () -> teams ? Component.translatable("bingo_manhunt." + role + "_count", BingoBridge.players(id).size())
                                    : Component.translatable("bingo_manhunt." + role + "_config"),
                            () -> false, teams, handle -> {
                                var runtime = ManhuntRuntime.current();
                                if (!runtime.enabled()) return;
                                if (teams) runtime.join(NativeLobbyUi.player(handle), role);
                                else runtime.openOptions(NativeLobbyUi.player(handle), role);
                            });
                }
            });
        } catch (RuntimeException e) { ManhuntMod.LOG.error("Could not switch the Manhunt role panel; preserving Bingo controls", e); }
    }
}
