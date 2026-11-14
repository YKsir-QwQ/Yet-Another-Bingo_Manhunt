package dev.yksir.bingomanhunt.client;

import java.util.UUID;
import dev.yksir.bingomanhunt.ManhuntCameraPayload;
import dev.yksir.bingomanhunt.core.SpectatorRotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Retry distant entity attachment, and render authoritative angles without the remote entity's extra easing. */
public final class SpectatorCameraSync {
    private static final SpectatorRotation ROTATIONS = new SpectatorRotation();
    private static Entity attached;
    private static ClientLevel level;
    private static CameraType previousCamera;
    private SpectatorCameraSync() {}
    private static boolean attachedMode() {
        var view = ManhuntClient.view;
        return view != null && view.attachSpectating() && "PLAYING".equals(view.phase()) && (view.spectator() || view.cameraLocked());
    }
    public static void receive(ManhuntCameraPayload pose, long received) {
        if (attachedMode()) ROTATIONS.accept(pose.target(), pose.tick(), pose.yaw(), pose.pitch(), received);
    }
    public static SpectatorRotation.Angles rotation(Entity camera, long now) {
        return attachedMode() && camera != null && camera == attached ? ROTATIONS.sample(camera.getUUID(), now) : null;
    }
    public static boolean attachedTo(Entity camera) { return attachedMode() && camera != null && camera == attached; }
    public static boolean duplicateCamera(Minecraft client, Entity target) {
        return attachedMode() && target != client.player && client.getCameraEntity() == target;
    }
    public static void nativeCameraChanged() { ROTATIONS.reset(); SpectatorInventoryView.clear(); }
    public static void tick(Minecraft client) {
        var view = ManhuntClient.view;
        if (level != client.level) { ROTATIONS.reset(); SpectatorInventoryView.clear(); level = client.level; }
        boolean eligible = attachedMode() && client.player != null && client.player.isSpectator() && client.level != null;
        if (!eligible) {
            if (client.player != null && client.getCameraEntity() != client.player && (client.getCameraEntity() == attached
                    || view != null && !view.attachSpectating() && view.spectator() && "PLAYING".equals(view.phase()))) client.setCameraEntity(client.player);
            release(client); return;
        }
        if (view.cameraLocked()) {
            // A fresh per-tick camera feed wins over the slower UI snapshot. Otherwise respect a
            // native camera switch already received, rather than reattaching the previous UI target.
            Entity target = null;
            UUID fresh = ROTATIONS.target(System.nanoTime());
            if (fresh != null) target = client.level.getPlayerByUUID(fresh);
            if (!valid(target, client)) target = valid(client.getCameraEntity(), client) ? client.getCameraEntity() : null;
            if (target == null && view.cameraTarget() != null) {
                try { target = client.level.getPlayerByUUID(UUID.fromString(view.cameraTarget())); }
                catch (IllegalArgumentException ignored) {}
            }
            if (valid(target, client) && client.getCameraEntity() != target) client.setCameraEntity(target);
        }
        Entity camera = client.getCameraEntity();
        if (valid(camera, client)) {
            if (attached != null && attached != camera && attached.getUUID().equals(camera.getUUID())) ROTATIONS.reset();
            if (previousCamera == null) previousCamera = client.options.getCameraType();
            if (client.options.getCameraType() != CameraType.FIRST_PERSON) client.options.setCameraType(CameraType.FIRST_PERSON);
            attached = camera;
        } else {
            if (client.player != null && camera == attached) client.setCameraEntity(client.player);
            release(client);
        }
    }
    private static boolean valid(Entity target, Minecraft client) {
        return target instanceof Player && target != client.player && target.isAlive() && target.level() == client.level;
    }
    private static void release(Minecraft client) {
        if (previousCamera != null) client.options.setCameraType(previousCamera);
        previousCamera = null; attached = null; ROTATIONS.reset(); SpectatorInventoryView.clear();
    }
    public static void reset() { ROTATIONS.reset(); SpectatorInventoryView.clear(); attached = null; level = null; previousCamera = null; }
}
