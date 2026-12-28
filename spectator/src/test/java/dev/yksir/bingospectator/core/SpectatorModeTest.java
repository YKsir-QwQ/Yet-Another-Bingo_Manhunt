package dev.yksir.bingospectator.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorModeTest {
    @Test void defaultObservesFreelyAttachmentLocksAndHybridAllowsNativeDetaching() {
        assertEquals(SpectatorMode.NORMAL, SpectatorMode.resolve(null, false));
        assertFalse(SpectatorMode.NORMAL.attachment()); assertFalse(SpectatorMode.NORMAL.locked());
        assertTrue(SpectatorMode.ATTACHED.attachment()); assertTrue(SpectatorMode.ATTACHED.locked());
        assertTrue(SpectatorMode.HYBRID.attachment()); assertFalse(SpectatorMode.HYBRID.locked());
        assertEquals(SpectatorMode.ATTACHED, SpectatorMode.NORMAL.next());
        assertEquals(SpectatorMode.HYBRID, SpectatorMode.ATTACHED.next()); assertEquals(SpectatorMode.NORMAL, SpectatorMode.HYBRID.next());
    }
    @Test void legacyAttachmentMigratesAndAnExplicitNewModeWinsOverTheLegacyFlag() {
        assertEquals(SpectatorMode.ATTACHED, SpectatorMode.resolve(null, true));
        assertEquals(SpectatorMode.NORMAL, SpectatorMode.resolve("normal", true));
        assertEquals(SpectatorMode.HYBRID, SpectatorMode.resolve("hybrid", false));
        assertThrows(IllegalArgumentException.class, () -> SpectatorMode.parse("invalid"));
    }
}
