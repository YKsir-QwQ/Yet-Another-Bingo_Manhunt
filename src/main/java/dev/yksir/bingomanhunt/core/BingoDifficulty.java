package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Tier order is the same as Bingo: S, A, B, C, D. Unassigned slots become free spaces upstream. */
public final class BingoDifficulty {
    private BingoDifficulty() {}
    public static List<Integer> preset(String name) {
        return switch (name) {
            case "medium" -> List.of(0, 0, 3, 10, 12);
            case "hard" -> List.of(0, 1, 5, 10, 9);
            case "extreme" -> List.of(0, 5, 7, 7, 6);
            case "impossible" -> List.of(5, 7, 6, 5, 2);
            default -> List.of(0, 0, 0, 9, 16);
        };
    }
    public static List<Integer> validate(List<Integer> counts) {
        if (counts == null || counts.size() != 5 || counts.stream().anyMatch(n -> n == null || n < 0 || n > 25)
                || counts.stream().mapToInt(Integer::intValue).sum() > 25)
            throw new IllegalArgumentException("S、A、B、C、D 各为 0–25，总数不能超过 25");
        return List.copyOf(counts);
    }
    public static List<Integer> effective(String preset, List<Integer> custom) {
        return custom == null ? preset(preset) : validate(custom);
    }
}
