package dev.yksir.bingomanhunt.client;

import dev.yksir.bingomanhunt.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Seals affect the original tile background and tooltip, including the Y screen's GUI framebuffer. */
public final class ManhuntCards {
    public static final int SEALED_BACKGROUND = 0xffdc143c;
    private static final Map<Object, Integer> renderedMasks = new WeakHashMap<>();
    private static final Map<Object, String> renderedStats = new WeakHashMap<>();
    private static final Map<Object, Object> renderedDisplays = new WeakHashMap<>();
    private ManhuntCards() {}
    public static boolean isPrey(Object card) { return BingoBridge.PREY.equals(teamKeyId(call(card, "getTeamKey"))); }
    private static long[] seals(Object card) {
        var view = ManhuntClient.view;
        if (view == null || !"PLAYING".equals(view.phase())) return null;
        String team = teamKeyId(call(card, "getTeamKey"));
        if (!view.enabled()) return view.teamSeals() == null ? null : view.teamSeals().get(team);
        long[] result = BingoBridge.PREY.equals(team) ? view.seals() : BingoBridge.HUNTERS.equals(team) && "hunter".equals(view.role()) ? view.hunterSeals() : null;
        return result != null && result.length == 25 ? result : null;
    }
    public static long remaining(Object card, Object tile) {
        long[] seals = seals(card); if (seals == null) return 0;
        List<Object> tiles = list(card, "getTiles");
        for (int i = 0; i < Math.min(25, tiles.size()); i++) if (tiles.get(i) == tile) return Math.max(0, seals[i]);
        return 0;
    }
    public static void background(Object service, Object card, Object tile, int x, int y) {
        if (remaining(card, tile) > 0) call(service, "fill", x - 1, y - 1, x + 17, y + 17, SEALED_BACKGROUND);
    }
    public static List<?> tooltip(List<?> original, Object card, Object tile) {
        long seconds = remaining(card, tile);
        boolean stats = hunterPreyView(card) && (boolean) call(card, "isGui");
        if (seconds == 0 && !stats) return original;
        List<Object> result = new ArrayList<>(original);
        if (seconds > 0) result.add(construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class},
                Component.translatable("bingo_manhunt.seal_remaining", seconds).withStyle(ChatFormatting.RED)));
        if (stats) result.add(NativeLobbyUi.text(Component.translatable("bingo_manhunt.prey_progress", ManhuntClient.view.preyCompletedCount(), ManhuntClient.view.preyLineCount())));
        return result;
    }
    private static boolean hunterPreyView(Object card) {
        var view = ManhuntClient.view;
        return view != null && view.enabled() && "PLAYING".equals(view.phase()) && "hunter".equals(view.role()) && isPrey(card);
    }
    public static void refresh(Object manager) {
        for (Object card : map(field(manager, "state"), "getCards").values()) {
            int mask = 0;
            var view = ManhuntClient.view;
            long[] seals = seals(card);
            if (seals != null) for (int i = 0; i < 25; i++) if (seals[i] > 0) mask |= 1 << i;
            Integer previous = renderedMasks.put(card, mask);
            if (previous == null || previous != mask) call(card, "setDirty", true);
            if (hunterPreyView(card)) {
                String stats = view.preyCompletedCount() + ":" + view.preyLineCount();
                Object display = call(card, "getDisplay");
                if (!stats.equals(renderedStats.put(card, stats)) || renderedDisplays.get(card) != display) {
                    renderedDisplays.put(card, display);
                    call(display, "setClientTeamName", NativeLobbyUi.text(Component.translatable("bingo_manhunt.prey_progress_short", view.preyCompletedCount(), view.preyLineCount())));
                    call(card, "setDirty", true);
                }
            } else if (renderedStats.remove(card) != null) {
                renderedDisplays.remove(card);
                call(call(card, "getDisplay"), "setClientTeamName", (Object) null); call(card, "setDirty", true);
            }
        }
    }
    public static void reset() { renderedMasks.clear(); renderedStats.clear(); renderedDisplays.clear(); }
}
