package dev.yksir.bingomanhunt;

import java.util.Set;

public final class LobbySettingGuard {
    private static final Set<String> SHARED = Set.of("SpawnKitKt", "SpawnDimensionKt", "GoalKt", "WinConditionKt",
            "EndGameWhenKt", "StalemateBehaviorKt", "TimerKt", "ItemFiltersKt", "ItemDistributionKt", "CardRerollKt");
    private LobbySettingGuard() {}
    public static boolean sharedControl() {
        return StackWalker.getInstance().walk(frames -> frames.anyMatch(frame -> {
            String name = frame.getClassName();
            return name.startsWith("me.jfenn.bingo.common.menu.") && SHARED.contains(name.substring(name.lastIndexOf('.') + 1));
        }));
    }
}
