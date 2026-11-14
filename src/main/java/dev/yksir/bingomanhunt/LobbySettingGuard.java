package dev.yksir.bingomanhunt;

import java.util.Set;

public final class LobbySettingGuard {
    private static final Set<String> SHARED = Set.of("SpawnKitKt", "SpawnDimensionKt", "SpawnDistanceKt",
            "EndGameWhenKt", "StalemateBehaviorKt", "ItemFiltersKt", "ItemDistributionKt");
    private LobbySettingGuard() {}
    public static boolean sharedControl() {
        return StackWalker.getInstance().walk(frames -> {
            var stack = frames.toList();
            if (stack.stream().anyMatch(frame -> frame.getClassName().equals(NativeLobbyUi.class.getName()))) return false;
            return stack.stream().anyMatch(frame -> {
            String name = frame.getClassName();
            return name.startsWith("me.jfenn.bingo.common.menu.") && SHARED.contains(name.substring(name.lastIndexOf('.') + 1));
            });
        });
    }
    public static String disabledHintKey() {
        return StackWalker.getInstance().walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
                .filter(name -> name.startsWith("me.jfenn.bingo.common.menu."))
                .map(name -> name.substring(name.lastIndexOf('.') + 1)).filter(SHARED::contains)
                .map(name -> name.equals("SpawnDistanceKt") ? "fixed_spawn_distance"
                        : Set.of("EndGameWhenKt", "StalemateBehaviorKt").contains(name) ? "fixed_rule" : "shared_disabled")
                .findFirst().orElse("shared_disabled"));
    }
}
