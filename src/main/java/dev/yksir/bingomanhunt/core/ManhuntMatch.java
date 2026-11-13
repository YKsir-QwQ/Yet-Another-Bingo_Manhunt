package dev.yksir.bingomanhunt.core;

import java.util.*;

/** Server-owned rules. No Minecraft classes: the same rules run in regression tests. */
public final class ManhuntMatch {
    public static final int SIZE = 25;
    public static final int DEFAULT_SEAL_SECONDS = 300;
    public static final long SEAL_TICKS = DEFAULT_SEAL_SECONDS * 20;
    public static final long SHUFFLE_TICKS = 10 * 60 * 20;
    public static long shuffleIntervalTicks(int minutes) {
        if (minutes < 1 || minutes > 1440) throw new IllegalArgumentException("调换间隔必须为 1–1440 分钟");
        return minutes * 60L * 20;
    }
    public enum Role { HUNTER, PREY }
    public enum Winner { NONE, HUNTERS, PREY }
    private final Set<UUID> hunters;
    private final Set<UUID> prey;
    private final Set<UUID> dead = new HashSet<>();
    private final boolean[] hunterCompleted = new boolean[SIZE];
    private final boolean[] preyCompleted = new boolean[SIZE];
    private final long[] sealedUntil = new long[SIZE];
    private final long[] hunterSealedUntil = new long[SIZE];
    private final Map<UUID, UUID> targets = new HashMap<>();
    private long ticks;
    private Winner winner = Winner.NONE;
    private boolean timedOut;
    private long sealTicks = SEAL_TICKS;
    private boolean singleSeals = true, lineSeals = true;
    private boolean preyFreeRespawn;
    public void configurePreyRespawn(boolean enabled) { preyFreeRespawn = enabled; }
    public void configureSeals(int seconds, boolean single, boolean lines) {
        if (seconds < 1 || seconds > 3600) throw new IllegalArgumentException("封印时长必须为 1–3600 秒");
        sealTicks = seconds * 20L; singleSeals = single; lineSeals = lines;
    }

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
    public boolean timedOut() { return timedOut; }
    public boolean timeout(boolean preyAlreadyWon) {
        if (winner != Winner.NONE) return false;
        winner = preyAlreadyWon ? Winner.PREY : Winner.HUNTERS;
        timedOut = !preyAlreadyWon;
        return true;
    }
    /** A replacement objective starts fresh; unrelated tasks, clock and players are retained. */
    public void resetSlot(Role role, int slot) {
        check(slot);
        (role == Role.HUNTER ? hunterCompleted : preyCompleted)[slot] = false;
        (role == Role.PREY ? sealedUntil : hunterSealedUntil)[slot] = 0;
    }
    public long ticks() { return ticks; }
    public void tick() {
        if (winner != Winner.NONE) return;
        var expired = new boolean[SIZE];
        for (int i = 0; i < SIZE; i++) expired[i] = hunterSealedUntil[i] == ticks + 1;
        ticks++;
        if (lineSeals) for (int[] line : lineSlots())
            if (Arrays.stream(line).anyMatch(i -> expired[i]) && Arrays.stream(line).allMatch(i -> effective(Role.HUNTER, i)))
                for (int i : line) sealedUntil[i] = Math.max(sealedUntil[i], ticks + sealTicks);
    }
    public boolean die(UUID player) {
        if (preyFreeRespawn || winner != Winner.NONE || !prey.contains(player) || !dead.add(player)) return false;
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
    public boolean sealed(Role role, int slot) { return remainingTicks(role, slot) > 0; }
    public long remainingTicks(Role role, int slot) { check(slot); return Math.max(0, (role == Role.PREY ? sealedUntil : hunterSealedUntil)[slot] - ticks); }
    public void sealTeamSlot(Role role, int slot, int seconds) {
        check(slot); if (seconds < 1 || seconds > 3600) throw new IllegalArgumentException("Invalid seal duration");
        long[] seals = role == Role.PREY ? sealedUntil : hunterSealedUntil;
        seals[slot] = Math.max(seals[slot], ticks + seconds * 20L);
    }
    public Role teammateRole(UUID source, UUID target) {
        if (winner != Winner.NONE || source.equals(target)) return null;
        if (hunters.contains(source) && hunters.contains(target)) return Role.HUNTER;
        var living = livingPrey();
        return living.contains(source) && living.contains(target) ? Role.PREY : null;
    }
    public boolean spectatable(UUID viewer, UUID target) {
        if (viewer.equals(target) || (!hunters.contains(target) && !livingPrey().contains(target))) return false;
        return !dead.contains(viewer) || (prey.contains(viewer) ? livingPrey().contains(target) : hunters.contains(target));
    }
    public boolean completed(Role role, int slot) {
        check(slot); return (role == Role.HUNTER ? hunterCompleted : preyCompleted)[slot];
    }
    /** Each hunter tile seals once, by index, even when the two cards contain different tasks. */
    public boolean hunterCapture(int slot) {
        check(slot);
        if (winner != Winner.NONE || sealed(Role.HUNTER, slot) || hunterCompleted[slot]) return false;
        hunterCompleted[slot] = true;
        if (singleSeals) sealedUntil[slot] = Math.max(sealedUntil[slot], ticks + sealTicks);
        // A new hunter line seals every matching prey slot, including earlier completed tiles.
        if (lineSeals) for (int[] line : lineSlots()) {
            if (Arrays.stream(line).anyMatch(i -> i == slot) && Arrays.stream(line).allMatch(i -> effective(Role.HUNTER, i)))
                for (int i : line) sealedUntil[i] = Math.max(sealedUntil[i], ticks + sealTicks);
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
    public boolean effective(Role role, int slot) { return completed(role, slot) && !sealed(role, slot); }
    public int items(Role role) {
        int count = 0;
        for (int i = 0; i < SIZE; i++) if (effective(role, i)) count++;
        return count;
    }
    public int lines() {
        return (int) lineSlots().stream().filter(line -> Arrays.stream(line).allMatch(this::effective)).count();
    }
    public int hunterLines() { return (int) lineSlots().stream().filter(line -> Arrays.stream(line).allMatch(i -> effective(Role.HUNTER, i))).count(); }
    /** newToOld[i] identifies the objective moved into slot i. Seals belong to prey objectives. */
    public void permute(int[] hunterNewToOld, int[] preyNewToOld) {
        validatePermutation(hunterNewToOld); validatePermutation(preyNewToOld);
        boolean[] oldHunters = hunterCompleted.clone(), oldPrey = preyCompleted.clone();
        long[] oldSeals = sealedUntil.clone();
        long[] oldHunterSeals = hunterSealedUntil.clone();
        for (int i = 0; i < SIZE; i++) {
            hunterCompleted[i] = oldHunters[hunterNewToOld[i]];
            preyCompleted[i] = oldPrey[preyNewToOld[i]];
            sealedUntil[i] = oldSeals[preyNewToOld[i]];
            hunterSealedUntil[i] = oldHunterSeals[hunterNewToOld[i]];
        }
        // A line formed by the new positions has the same sealing effect as a captured line.
        if (lineSeals) for (int[] line : lineSlots())
            if (Arrays.stream(line).allMatch(i -> effective(Role.HUNTER, i))
                    && Arrays.stream(line).anyMatch(i -> !oldHunters[i] || ticks < oldHunterSeals[i]))
                for (int i : line) sealedUntil[i] = Math.max(sealedUntil[i], ticks + sealTicks);
    }
    public static void validatePermutation(int[] order) {
        if (order == null || order.length != SIZE) throw new IllegalArgumentException("Expected 25 slots");
        boolean[] seen = new boolean[SIZE];
        for (int i : order) {
            if (i < 0 || i >= SIZE || seen[i]) throw new IllegalArgumentException("Invalid slot permutation");
            seen[i] = true;
        }
    }
    /** Sattolo's algorithm: keep every objective exactly once, and move every slot. */
    public static int[] shuffleOrder(java.util.random.RandomGenerator random) {
        int[] order = java.util.stream.IntStream.range(0, SIZE).toArray();
        for (int i = SIZE - 1; i > 0; i--) {
            int j = random.nextInt(i), value = order[i]; order[i] = order[j]; order[j] = value;
        }
        return order;
    }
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
                           long[] sealedUntil, Map<UUID, UUID> targets, Winner winner, boolean timedOut, long[] hunterSealedUntil) {}
    public Snapshot snapshot() {
        return new Snapshot(ticks, Set.copyOf(dead), hunterCompleted.clone(), preyCompleted.clone(),
                sealedUntil.clone(), Map.copyOf(targets), winner, timedOut, hunterSealedUntil.clone());
    }
    public void restore(Snapshot saved) {
        if (saved.ticks < 0 || saved.hunters.length != SIZE || saved.prey.length != SIZE || saved.sealedUntil.length != SIZE
                || !prey.containsAll(saved.dead)) throw new IllegalArgumentException("Invalid match snapshot");
        ticks = saved.ticks; dead.clear(); dead.addAll(saved.dead);
        System.arraycopy(saved.hunters, 0, hunterCompleted, 0, SIZE);
        System.arraycopy(saved.prey, 0, preyCompleted, 0, SIZE);
        System.arraycopy(saved.sealedUntil, 0, sealedUntil, 0, SIZE);
        Arrays.fill(hunterSealedUntil, 0);
        if (saved.hunterSealedUntil != null) {
            if (saved.hunterSealedUntil.length != SIZE) throw new IllegalArgumentException("Invalid hunter seals");
            System.arraycopy(saved.hunterSealedUntil, 0, hunterSealedUntil, 0, SIZE);
        }
        targets.clear();
        saved.targets.forEach((hunter, target) -> { if (hunters.contains(hunter) && livingPrey().contains(target)) targets.put(hunter, target); });
        winner = Objects.requireNonNull(saved.winner);
        timedOut = saved.timedOut;
    }
    private static void check(int slot) {
        if (slot < 0 || slot >= SIZE) throw new IndexOutOfBoundsException("slot " + slot);
    }
}
