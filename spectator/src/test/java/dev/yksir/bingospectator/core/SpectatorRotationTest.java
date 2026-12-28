package dev.yksir.bingospectator.core;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorRotationTest {
    private final SpectatorRotation stream = new SpectatorRotation();
    private final UUID target = UUID.randomUUID();
    private static long ms(long value) { return value * 1_000_000L; }
    @Test void turningUsesOneFixedTickOfPresentationDelayAtDifferentFrameRates() {
        for (int tick = 0; tick <= 10; tick++) stream.accept(target, tick, tick * 10f, tick, ms(tick * 50));
        for (long now : new long[]{500, 507, 516, 533, 550}) {
            var sample = stream.sample(target, ms(now));
            assertEquals((now - 50) / 5.0, sample.yaw(), .0001);
            assertEquals((now - 50) / 50.0, sample.pitch(), .0001);
        }
    }
    @Test void angleWrapTakesTheShortPathAcrossTheHalfTurnBoundary() {
        stream.accept(target, 1, 179, -20, ms(0)); stream.accept(target, 2, -179, 20, ms(50));
        var halfway = stream.sample(target, ms(75));
        assertEquals(180, Math.abs(halfway.yaw()), .0001); assertEquals(0, halfway.pitch(), .0001);
    }
    @Test void aStoppedTurnNeverOvershootsOrSpringsBack() {
        stream.accept(target, 1, 0, 0, ms(0)); stream.accept(target, 2, 90, 30, ms(50)); stream.accept(target, 3, 90, 30, ms(100));
        for (int now = 100; now <= 350; now += 5) {
            assertEquals(90, stream.sample(target, ms(now)).yaw(), .0001);
            assertEquals(30, stream.sample(target, ms(now)).pitch(), .0001);
        }
        assertNull(stream.sample(target, ms(351)), "A stalled stream must hand control back to vanilla");
    }
    @Test void switchingTargetsAndResumingAfterAStallNeverBlendOldViews() {
        stream.accept(target, 1, 70, 10, ms(0)); UUID next = UUID.randomUUID();
        stream.accept(next, 2, -80, -40, ms(50));
        assertNull(stream.sample(target, ms(50))); assertEquals(-80, stream.sample(next, ms(50)).yaw());
        stream.accept(next, 20, 150, 50, ms(1000));
        assertEquals(150, stream.sample(next, ms(1000)).yaw());
        stream.reset(); assertNull(stream.target(ms(1001))); assertNull(stream.sample(next, ms(1001)));
    }
    @Test void invalidDuplicateAndOutOfOrderSamplesCannotCorruptTheCamera() {
        assertTrue(stream.accept(target, 10, 20.12345f, 5, ms(0)));
        assertFalse(stream.accept(target, 10, 30, 5, ms(1))); assertFalse(stream.accept(target, 9, 40, 5, ms(2)));
        assertFalse(stream.accept(target, 11, Float.NaN, 5, ms(3))); assertFalse(stream.accept(target, 11, 0, Float.POSITIVE_INFINITY, ms(3)));
        assertFalse(stream.accept(target, 11, 0, 91, ms(3))); assertFalse(stream.accept(null, 11, 0, 0, ms(3)));
        assertEquals(20.12345f, stream.sample(target, ms(30)).yaw(), .00001);
    }
    @Test void packetsArrivingTogetherAreCoalescedWithoutDividingByZero() {
        stream.accept(target, 1, 0, 0, ms(0)); stream.accept(target, 2, 30, 10, ms(50)); stream.accept(target, 3, 60, 20, ms(50));
        var halfway = stream.sample(target, ms(75));
        assertEquals(30, halfway.yaw(), .0001); assertEquals(10, halfway.pitch(), .0001);
        assertEquals(60, stream.sample(target, ms(100)).yaw(), .0001);
    }
    @Test void jitteredArrivalTimesStayWithinTheirNeighborSamples() {
        stream.accept(target, 1, 0, 0, ms(0)); stream.accept(target, 2, 20, 20, ms(40)); stream.accept(target, 3, 40, 40, ms(110));
        for (int now = 110; now <= 160; now++) {
            var sample = stream.sample(target, ms(now));
            assertTrue(sample.yaw() >= 20 && sample.yaw() <= 40);
            assertEquals(sample.yaw(), sample.pitch(), .0001);
        }
    }
}
