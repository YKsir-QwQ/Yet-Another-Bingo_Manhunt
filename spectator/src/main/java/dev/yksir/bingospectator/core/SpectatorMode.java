package dev.yksir.bingospectator.core;

/** Match-wide camera policy; separate from each client's visual display preference. */
public enum SpectatorMode {
    NORMAL("normal"), ATTACHED("attached"), HYBRID("hybrid");
    public final String id;
    SpectatorMode(String id) { this.id = id; }
    public boolean attachment() { return this != NORMAL; }
    public boolean locked() { return this == ATTACHED; }
    public SpectatorMode next() { return values()[(ordinal() + 1) % values().length]; }
    public static SpectatorMode parse(String id) {
        for (var mode : values()) if (mode.id.equals(id)) return mode;
        throw new IllegalArgumentException("Unknown spectator mode");
    }
    public static SpectatorMode resolve(String id, boolean legacyAttachment) {
        if (id != null) { try { return parse(id); } catch (IllegalArgumentException ignored) {} }
        return legacyAttachment ? ATTACHED : NORMAL;
    }
}
