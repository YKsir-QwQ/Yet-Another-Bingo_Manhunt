package dev.yksir.bingospectator;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client only; camera angles never travel through the slower lobby/UI JSON state. */
public record ManhuntCameraPayload(UUID target, long tick, float yaw, float pitch) implements CustomPacketPayload {
    public static final Type<ManhuntCameraPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "camera_rotation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ManhuntCameraPayload> CODEC = StreamCodec.ofMember(
            (pose, buf) -> { buf.writeUUID(pose.target); buf.writeVarLong(pose.tick); buf.writeFloat(pose.yaw); buf.writeFloat(pose.pitch); },
            buf -> new ManhuntCameraPayload(buf.readUUID(), buf.readVarLong(), buf.readFloat(), buf.readFloat()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
