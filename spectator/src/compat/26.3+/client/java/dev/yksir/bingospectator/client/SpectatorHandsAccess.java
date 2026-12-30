package dev.yksir.bingospectator.client;

/** The cached hand view belongs to its native frame buffer, rather than a global live player. */
public interface SpectatorHandsAccess {
    SpectatorPlayerRenderState bingoSpectator$cachedHands();
    SpectatorPlayerRenderState bingoSpectator$visibleHands();
    void bingoSpectator$handsVisible(boolean visible);
}
