package dev.yksir.bingospectator;

import dev.yksir.bingospectator.core.SpectatorMode;
import io.netty.buffer.Unpooled;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorServerTest {
    @Test void onlyHostsAndGameManagersCanSetSpectatorPolicy() {
        assertFalse(SpectatorMod.mayEdit(PermissionSet.NO_PERMISSIONS, false));
        assertFalse(SpectatorMod.mayEdit(LevelBasedPermissionSet.MODERATOR, false));
        assertTrue(SpectatorMod.mayEdit(PermissionSet.NO_PERMISSIONS, true));
        assertTrue(SpectatorMod.mayEdit(LevelBasedPermissionSet.GAMEMASTER, false));
        assertTrue(SpectatorMod.mayEdit(LevelBasedPermissionSet.ADMIN, false));
    }
    @Test void settingsProtocolDistinguishesLobbyOpenUpdatesAndQueries() {
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (var mode : SpectatorMode.values()) {
                for (var packet : List.of(new SpectatorSettingsPayload(mode, true, true, false),
                        new SpectatorSettingsPayload(mode, false, false, false),
                        new SpectatorSettingsPayload(mode, true, false, true))) {
                    SpectatorSettingsPayload.CODEC.encode(bytes, packet);
                    assertEquals(packet, SpectatorSettingsPayload.CODEC.decode(bytes));
                    assertFalse(bytes.isReadable());
                }
                for (var request : List.of(new SpectatorSettingsPayload.Request(null), new SpectatorSettingsPayload.Request(mode))) {
                    SpectatorSettingsPayload.Request.CODEC.encode(bytes, request);
                    assertEquals(request, SpectatorSettingsPayload.Request.CODEC.decode(bytes));
                    assertFalse(bytes.isReadable());
                }
            }
            bytes.writeUtf("unknown");
            assertThrows(IllegalArgumentException.class, () -> SpectatorSettingsPayload.Request.CODEC.decode(bytes));
        } finally { bytes.release(); }
    }
    @Test void modeIsPersistedWithoutReadingOrOverwritingTheOtherMod(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("bingo-spectator.properties");
        Path other = directory.resolve("bingo-manhunt.json");
        Files.writeString(other, "{\"spectatorMode\":\"attached\"}");
        assertEquals(SpectatorMode.NORMAL, SpectatorMod.readMode(path));
        for (var mode : SpectatorMode.values()) {
            SpectatorMod.writeMode(path, mode);
            assertEquals(mode, SpectatorMod.readMode(path));
        }
        assertEquals("{\"spectatorMode\":\"attached\"}", Files.readString(other));
        Files.writeString(path, "mode=bogus");
        assertEquals(SpectatorMode.NORMAL, SpectatorMod.readMode(path));
    }

    @Test void allStatesAndTargetSelectionRoundTrip() {
        var id = UUID.randomUUID();
        var targets = List.of(new SpectatorStatePayload.Target(id, "Alex"));
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (var state : List.of(new SpectatorStatePayload(false, "normal", List.of(), null),
                    new SpectatorStatePayload(true, "normal", targets, null),
                    new SpectatorStatePayload(true, "hybrid", targets, id),
                    new SpectatorStatePayload(true, "attached", targets, id))) {
                SpectatorStatePayload.CODEC.encode(bytes, state);
                assertEquals(state, SpectatorStatePayload.CODEC.decode(bytes));
                assertFalse(bytes.isReadable());
            }
            for (var choice : List.of(new SpectatorChoosePayload(id), new SpectatorChoosePayload(null))) {
                SpectatorChoosePayload.CODEC.encode(bytes, choice);
                assertEquals(choice, SpectatorChoosePayload.CODEC.decode(bytes));
                assertFalse(bytes.isReadable());
            }
        } finally { bytes.release(); }
    }

    @Test void invalidOrInactiveListsCannotRevealTargets() {
        assertThrows(IllegalArgumentException.class,
                () -> new SpectatorStatePayload(false, "normal", List.of(), UUID.randomUUID()));
        assertThrows(IllegalArgumentException.class,
                () -> new SpectatorStatePayload(true, "invalid", List.of(), null));
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            bytes.writeBoolean(true); bytes.writeUtf("hybrid"); bytes.writeVarInt(SpectatorStatePayload.LIMIT + 1);
            assertThrows(IllegalArgumentException.class, () -> SpectatorStatePayload.CODEC.decode(bytes));
        } finally { bytes.release(); }
    }

    @Test void onlyTheOutOfPlayCallbackCanGrantSpectator() throws Exception {
        int switches = 0;
        for (String owner : List.of("SpectatorMod", "ManhuntSpectating", "ManhuntSpectatorInventory")) {
            var node = new org.objectweb.asm.tree.ClassNode();
            try (var bytes = getClass().getResourceAsStream(owner + ".class")) {
                assertNotNull(bytes);
                new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
            }
            for (var method : node.methods) {
                boolean waiting = false;
                for (var instruction : method.instructions) {
                    if (!(instruction instanceof org.objectweb.asm.tree.MethodInsnNode call)) continue;
                    if (call.name.equals("waiting") && call.owner.endsWith("/SpectatorRoster")) waiting = true;
                    if (!call.name.equals("setGameMode")) continue;
                    assertEquals("ManhuntSpectating", owner);
                    if (method.name.equals("release")) {
                        assertEquals("ADVENTURE", ((org.objectweb.asm.tree.FieldInsnNode) call.getPrevious()).name);
                        continue;
                    }
                    assertEquals("waiting", method.name);
                    assertTrue(waiting, "Confirm the inactive roster before a mode change");
                    switches++;
                }
            }
        }
        assertEquals(1, switches);
    }
}
