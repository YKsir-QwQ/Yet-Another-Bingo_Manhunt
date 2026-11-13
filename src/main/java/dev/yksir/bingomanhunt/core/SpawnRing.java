package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Horizontal block distances, independent of Bingo's original spacing measured in chunks. */
public final class SpawnRing {
    public static final int MIN = 200, MAX = 400;
    public enum Preset {
        SAME("same", 0, 0), NEAR("100_300", 100, 300), NORMAL("200_400", 200, 400), FAR("300_500", 300, 500), EXACT("500", 500, 500);
        public final String id; public final int min, max;
        Preset(String id, int min, int max) { this.id = id; this.min = min; this.max = max; }
        public static Preset from(String id) {
            return Arrays.stream(values()).filter(p -> p.id.equals(id)).findFirst().orElseThrow(() -> new IllegalArgumentException("无效的猎人出生范围"));
        }
    }
    public record Chunk(int x, int z) {}
    public record Point(int x, int z) {}
    private SpawnRing() {}
    public static boolean safeDistance(int preyX, int preyZ, int hunterX, int hunterZ) {
        return safeDistance(preyX, preyZ, hunterX, hunterZ, Preset.NORMAL);
    }
    public static boolean safeDistance(int preyX, int preyZ, int hunterX, int hunterZ, Preset preset) {
        double distance = Math.hypot((double) hunterX - preyX, (double) hunterZ - preyZ);
        if (preset.min == preset.max) return distance == preset.min;
        // Allow room for Bingo's per-player offsets within the two faction spawn groups.
        return distance >= preset.min + 4 && distance <= preset.max - 4;
    }
    public static List<Chunk> candidates(int x, int z, long seed) {
        return candidates(x, z, seed, Preset.NORMAL);
    }
    public static List<Chunk> candidates(int x, int z, long seed, Preset preset) {
        var chunks = new ArrayList<Chunk>();
        for (int cx = Math.floorDiv(x - preset.max, 16); cx <= Math.floorDiv(x + preset.max, 16); cx++)
            for (int cz = Math.floorDiv(z - preset.max, 16); cz <= Math.floorDiv(z + preset.max, 16); cz++) {
                double distance = Math.hypot((double) cx * 16 + 8 - x, (double) cz * 16 + 8 - z);
                if (distance >= preset.min + 20 && distance <= preset.max - 20) chunks.add(new Chunk(cx, cz));
            }
        Collections.shuffle(chunks, new Random(seed));
        return chunks;
    }
    public static List<Point> exactPoints(int x, int z, long seed) {
        var points = new ArrayList<Point>();
        for (int dx = -500; dx <= 500; dx++) {
            int square = 250000 - dx * dx, dz = (int) Math.sqrt(square);
            if (dz * dz != square) continue;
            points.add(new Point(x + dx, z + dz));
            if (dz != 0) points.add(new Point(x + dx, z - dz));
        }
        Collections.shuffle(points, new Random(seed)); return points;
    }
}
