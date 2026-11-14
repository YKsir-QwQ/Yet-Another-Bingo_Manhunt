package dev.yksir.bingomanhunt.client;

/** The cached hand view belongs to its native frame buffer, rather than a global live player. */
public interface SpectatorHandsAccess {
    SpectatorPlayerRenderState manhunt$cachedHands();
    SpectatorPlayerRenderState manhunt$visibleHands();
    void manhunt$handsVisible(boolean visible);
}
