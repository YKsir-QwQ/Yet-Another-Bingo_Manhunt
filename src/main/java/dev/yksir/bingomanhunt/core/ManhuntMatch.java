package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Server-owned rules. No Minecraft classes: the same rules run in regression tests. */
public final class ManhuntMatch {
    public static final int SIZE = 25;
    public static final long SEAL_TICKS = 120 * 20;
    public enum Role { HUNTER, PREY }
    public enum Winner { NONE, HUNTERS, PREY }
    private final Set<UUID> hunters;
    private final Set<UUID> prey;
    private final Set<UUID> dead = new HashSet<>();
    private final boolean[] hunterCompleted = new boolean[SIZE];
    private final boolean[] preyCompleted = new boolean[SIZE];
    private final long[] sealedUntil = new long[SIZE];
    private final Map<UUID, UUID> targets = new HashMap<>();
    private long ticks;
    private Winner winner = Winner.NONE;

    public ManhuntMatch(Set<UUID> hunters, Set<UUID> prey) {
        if (hunters.isEmpty() || prey.isEmpty() || !Collections.disjoint(hunters, prey))
            throw new IllegalArgumentException("Both factions must be nonempty and disjoint");
        this.hunters = Set.copyOf(hunters);
        this.prey = Set.copyOf(prey);
    }
    public Set<UUID> hunters() { return hunters; }
    public Set<UUID> prey() { return prey; }
    public Set<UUID> livingPrey() {
        var alive = new HashSet<>(prey); alive.removeAll(dead); return Set.copyOf(alive);
    }
    public Set<UUID> eliminated() { return Set.copyOf(dead); }
    public Winner winner() { return winner; }
    public long ticks() { return ticks; }
    public void tick() { if (winner == Winner.NONE) ticks++; }
    public boolean die(UUID player) {
        if (winner != Winner.NONE || !prey.contains(player) || !dead.add(player)) return false;
        targets.values().removeIf(player::equals);
        if (dead.containsAll(prey)) winner = Winner.HUNTERS;
        return true;
    }
    public boolean select(UUID hunter, UUID target) {
        if (winner != Winner.NONE || !hunters.contains(hunter) || !livingPrey().contains(target)) return false;
        targets.put(hunter, target); return true;
    }
    public UUID target(UUID hunter) { return targets.get(hunter); }
    public boolean sealed(int slot) { check(slot); return ticks < sealedUntil[slot]; }
    public long remainingTicks(int slot) { check(slot); return Math.max(0, sealedUntil[slot] - ticks); }
    public boolean completed(Role role, int slot) {
        check(slot); return (role == Role.HUNTER ? hunterCompleted : preyCompleted)[slot];
    }
    /** Each hunter tile seals once, by index, even when the two cards contain different tasks. */
    public boolean hunterCapture(int slot) {
        check(slot);
        if (winner != Winner.NONE || hunterCompleted[slot]) return false;
        hunterCompleted[slot] = true;
        sealedUntil[slot] = ticks + SEAL_TICKS;
        // A new hunter line seals every matching prey slot, including earlier completed tiles.
        for (int[] line : lineSlots()) {
            if (Arrays.stream(line).anyMatch(i -> i == slot) && Arrays.stream(line).allMatch(i -> hunterCompleted[i]))
                for (int i : line) sealedUntil[i] = ticks + SEAL_TICKS;
        }
        return true;
    }
    public boolean preyCapture(int slot) {
        check(slot);
        if (winner != Winner.NONE || sealed(slot) || preyCompleted[slot]) return false;
        preyCompleted[slot] = true; return true;
    }
    /** Blocked old completions are retained, but excluded from rows, columns and diagonals. */
    public boolean effective(int slot) { return preyCompleted[slot] && !sealed(slot); }
    public int items(Role role) {
        int count = 0;
        for (int i = 0; i < SIZE; i++) if (role == Role.HUNTER ? hunterCompleted[i] : effective(i)) count++;
        return count;
    }
    public int lines() {
        return (int) lineSlots().stream().filter(line -> Arrays.stream(line).allMatch(this::effective)).count();
    }
    public int hunterLines() { return (int) lineSlots().stream().filter(line -> Arrays.stream(line).allMatch(i -> hunterCompleted[i])).count(); }
    private static List<int[]> lineSlots() {
        var result = new ArrayList<int[]>();
        for (int n = 0; n < 5; n++) {
            int[] row = new int[5], col = new int[5];
            for (int k = 0; k < 5; k++) { row[k] = n * 5 + k; col[k] = k * 5 + n; }
            result.add(row); result.add(col);
        }
        result.add(new int[]{0, 6, 12, 18, 24}); result.add(new int[]{4, 8, 12, 16, 20});
        return result;
    }
    public void checkBingo(int requiredLines) {
        if (requiredLines < 1 || requiredLines > 12) throw new IllegalArgumentException("lines must be 1..12");
        if (winner == Winner.NONE && lines() >= requiredLines) winner = Winner.PREY;
    }
    public record Snapshot(long ticks, Set<UUID> dead, boolean[] hunters, boolean[] prey,
                           long[] sealedUntil, Map<UUID, UUID> targets, Winner winner) {}
    public Snapshot snapshot() {
        return new Snapshot(ticks, Set.copyOf(dead), hunterCompleted.clone(), preyCompleted.clone(),
                sealedUntil.clone(), Map.copyOf(targets), winner);
    }
    public void restore(Snapshot saved) {
        if (saved.ticks < 0 || saved.hunters.length != SIZE || saved.prey.length != SIZE || saved.sealedUntil.length != SIZE
                || !prey.containsAll(saved.dead)) throw new IllegalArgumentException("Invalid match snapshot");
        ticks = saved.ticks; dead.clear(); dead.addAll(saved.dead);
        System.arraycopy(saved.hunters, 0, hunterCompleted, 0, SIZE);
        System.arraycopy(saved.prey, 0, preyCompleted, 0, SIZE);
        System.arraycopy(saved.sealedUntil, 0, sealedUntil, 0, SIZE);
        targets.clear();
        saved.targets.forEach((hunter, target) -> { if (hunters.contains(hunter) && livingPrey().contains(target)) targets.put(hunter, target); });
        winner = Objects.requireNonNull(saved.winner);
    }
    private static void check(int slot) {
        if (slot < 0 || slot >= SIZE) throw new IndexOutOfBoundsException("slot " + slot);
    }
}
