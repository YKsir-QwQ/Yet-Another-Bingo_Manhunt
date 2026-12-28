package dev.yksir.bingospectator;

/** Client preference only. The server still decides who may be observed. */
public enum SpectatorDisplay {
    CLEAR, HANDS, HANDS_HUD, ALL;
    public boolean hands() { return this != CLEAR; }
    public boolean hud() { return this == HANDS_HUD || this == ALL; }
    public boolean backpack() { return this == ALL; }
    public static SpectatorDisplay of(int id) { return id >= 0 && id < values().length ? values()[id] : HANDS_HUD; }
}
