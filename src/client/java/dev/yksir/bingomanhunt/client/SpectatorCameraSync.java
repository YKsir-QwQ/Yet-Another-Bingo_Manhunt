package dev.yksir.bingomanhunt.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** A distant camera packet can arrive before the target player's entity. Retry after entity tracking catches up. */
public final class SpectatorCameraSync {
    private static Entity attached;
    private static net.minecraft.client.CameraType previousCamera;
    private SpectatorCameraSync() {}
    public static void tick(Minecraft client) {
        var view = ManhuntClient.view;
        boolean locked = view != null && view.attachSpectating() && view.cameraLocked() && "PLAYING".equals(view.phase())
                && client.player != null && client.player.isSpectator() && client.level != null;
        if (!locked) {
            if (client.player != null && client.getCameraEntity() != client.player && (attached != null && client.getCameraEntity() == attached
                    || view != null && !view.attachSpectating() && view.spectator() && "PLAYING".equals(view.phase()))) client.setCameraEntity(client.player);
            if (previousCamera != null) client.options.setCameraType(previousCamera);
            previousCamera = null;
            attached = null; return;
        }
        Entity target = view.cameraTarget() == null ? client.player : client.level.getPlayerByUUID(UUID.fromString(view.cameraTarget()));
        if (target != null && target.isAlive()) {
            if (previousCamera == null) previousCamera = client.options.getCameraType();
            client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (client.getCameraEntity() != target) client.setCameraEntity(target);
            attached = target;
        }
    }
    public static void reset() { attached = null; previousCamera = null; }
}
