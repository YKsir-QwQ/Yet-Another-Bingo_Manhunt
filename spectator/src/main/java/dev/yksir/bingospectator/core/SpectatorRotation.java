package dev.yksir.bingospectator.core;

import java.util.ArrayDeque;
import java.util.UUID;

/** A one-tick presentation buffer, with linear interpolation and no prediction or elastic catch-up. */
public final class SpectatorRotation {
    public static final long DELAY_NANOS = 50_000_000L, STALE_NANOS = 250_000_000L;
    public record Angles(float yaw, float pitch) {}
    private record Sample(long tick, long received, Angles angles) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private UUID target;

    public boolean accept(UUID id, long tick, float yaw, float pitch, long received) {
        if (id == null || tick < 0 || !Float.isFinite(yaw) || !Float.isFinite(pitch) || pitch < -90 || pitch > 90) return false;
        Sample last = samples.peekLast();
        if (id.equals(target) && last != null && tick <= last.tick) return false;
        if (!id.equals(target) || last == null || received - last.received > STALE_NANOS || received < last.received || tick - last.tick > 5) {
            samples.clear(); target = id;
        } else if (received == last.received) samples.removeLast(); // Coalesce packets delivered in one client task batch.
        samples.addLast(new Sample(tick, received, new Angles(wrap(yaw), pitch)));
        while (samples.size() > 8) samples.removeFirst();
        return true;
    }
    public UUID target(long now) {
        Sample last = samples.peekLast();
        return last != null && now >= last.received && now - last.received <= STALE_NANOS ? target : null;
    }
    public Angles sample(UUID id, long now) {
        if (id == null || !id.equals(target(now))) return null;
        long presentation = now - DELAY_NANOS;
        Sample previous = samples.getFirst();
        if (presentation <= previous.received) return previous.angles;
        for (Sample next : samples) {
            if (next.received > presentation) {
                float t = (float) ((double) (presentation - previous.received) / (next.received - previous.received));
                return new Angles(wrap(previous.angles.yaw + wrap(next.angles.yaw - previous.angles.yaw) * t),
                        previous.angles.pitch + (next.angles.pitch - previous.angles.pitch) * t);
            }
            previous = next;
        }
        return previous.angles; // Hold the last authoritative angle; never overshoot a stopped turn.
    }
    private static float wrap(float yaw) { return (float) ((((double) yaw + 180) % 360 + 360) % 360 - 180); }
    public void reset() { samples.clear(); target = null; }
}
