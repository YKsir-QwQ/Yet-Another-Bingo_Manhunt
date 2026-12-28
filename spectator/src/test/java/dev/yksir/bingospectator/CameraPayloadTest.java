package dev.yksir.bingospectator;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CameraPayloadTest {
    @Test void clientsCanOnlyRequestDisplayPreferencesSelectionsAndSettings() throws Exception {
        var node = new org.objectweb.asm.tree.ClassNode();
        try (var bytes = getClass().getClassLoader().getResourceAsStream("dev/yksir/bingospectator/SpectatorMod.class")) {
            assertNotNull(bytes); new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
        }
        var registered = new java.util.HashMap<String, java.util.List<String>>();
        for (var method : node.methods) for (var instruction : method.instructions) {
            if (!(instruction instanceof org.objectweb.asm.tree.FieldInsnNode field) || !field.name.equals("TYPE")) continue;
            if (!field.owner.startsWith("dev/yksir/bingospectator/")) continue;
            var before = instruction.getPrevious();
            while (before != null && !(before instanceof org.objectweb.asm.tree.MethodInsnNode)) before = before.getPrevious();
            if (before instanceof org.objectweb.asm.tree.MethodInsnNode call && call.owner.endsWith("PayloadTypeRegistry")
                    && java.util.Set.of("clientboundPlay", "serverboundPlay").contains(call.name))
                registered.computeIfAbsent(field.owner, ignored -> new java.util.ArrayList<>()).add(call.name);
        }
        assertEquals(java.util.List.of("clientboundPlay"), registered.get("dev/yksir/bingospectator/ManhuntSpectatorInventoryPayload"));
        assertEquals(java.util.List.of("serverboundPlay"), registered.get("dev/yksir/bingospectator/ManhuntSpectatorOptionsPayload"));
        assertEquals(java.util.List.of("clientboundPlay"), registered.get("dev/yksir/bingospectator/SpectatorStatePayload"));
        assertEquals(java.util.List.of("serverboundPlay"), registered.get("dev/yksir/bingospectator/SpectatorChoosePayload"));
        assertEquals(java.util.List.of("clientboundPlay"), registered.get("dev/yksir/bingospectator/SpectatorSettingsPayload"));
        assertEquals(java.util.List.of("serverboundPlay"), registered.get("dev/yksir/bingospectator/SpectatorSettingsPayload$Request"));
        assertEquals(7, registered.size());
        assertEquals(java.util.List.of(dev.yksir.bingospectator.core.SpectatorMode.class),
                java.util.Arrays.stream(SpectatorSettingsPayload.Request.class.getRecordComponents())
                        .map(java.lang.reflect.RecordComponent::getType).toList(), "Clients never declare their own permissions");
        assertEquals(java.util.List.of(int.class), java.util.Arrays.stream(ManhuntSpectatorOptionsPayload.class.getRecordComponents()).map(java.lang.reflect.RecordComponent::getType).toList(),
                "Client preference must not contain an authoritative target, inventory or health");
    }
    @Test void cameraPayloadIsOnlyRegisteredForServerToClientDelivery() throws Exception {
        var node = new org.objectweb.asm.tree.ClassNode();
        try (var bytes = getClass().getClassLoader().getResourceAsStream("dev/yksir/bingospectator/SpectatorMod.class")) {
            assertNotNull(bytes); new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
        }
        int bindings = 0;
        for (var method : node.methods) for (var instruction : method.instructions) {
            if (instruction instanceof org.objectweb.asm.tree.FieldInsnNode field
                    && field.owner.equals("dev/yksir/bingospectator/ManhuntCameraPayload") && field.name.equals("TYPE")) {
                var before = instruction.getPrevious();
                while (before != null && !(before instanceof org.objectweb.asm.tree.MethodInsnNode)) before = before.getPrevious();
                assertTrue(before instanceof org.objectweb.asm.tree.MethodInsnNode);
                var registry = (org.objectweb.asm.tree.MethodInsnNode) before;
                assertEquals("net/fabricmc/fabric/api/networking/v1/PayloadTypeRegistry", registry.owner);
                assertEquals("clientboundPlay", registry.name, "Clients must not submit authoritative camera poses");
                var after = instruction.getNext();
                while (after != null && !(after instanceof org.objectweb.asm.tree.MethodInsnNode)) after = after.getNext();
                assertTrue(after instanceof org.objectweb.asm.tree.MethodInsnNode);
                assertEquals("register", ((org.objectweb.asm.tree.MethodInsnNode) after).name);
                bindings++;
            }
        }
        assertEquals(1, bindings, "Keep a single S2C camera-channel registration");
    }
    @Test void highPrecisionAnglesRoundTripWithoutVanillaByteQuantization() {
        var original = new ManhuntCameraPayload(UUID.randomUUID(), 123456L, 179.12345f, -12.34567f);
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            ManhuntCameraPayload.CODEC.encode(bytes, original);
            assertTrue(bytes.readableBytes() < 40, "Camera poses must not carry the full lobby JSON state");
            assertEquals(original, ManhuntCameraPayload.CODEC.decode(bytes)); assertFalse(bytes.isReadable());
        } finally { bytes.release(); }
    }
}
