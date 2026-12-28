package dev.yksir.bingospectator.client;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;

/** A hand-only snapshot: the spectator's HUD and real player render state remain independent. */
public final class SpectatorPlayerRenderState extends PlayerRenderState {
    public final AvatarRenderState avatarSnapshot = new AvatarRenderState();
}
