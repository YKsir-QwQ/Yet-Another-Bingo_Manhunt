package dev.yksir.bingospectator;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ManhuntSpectatorOptionsPayload(int mode) implements CustomPacketPayload {
    public static final Type<ManhuntSpectatorOptionsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "spectator_options"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ManhuntSpectatorOptionsPayload> CODEC = StreamCodec.ofMember(
            (p, b) -> b.writeByte(p.mode), b -> new ManhuntSpectatorOptionsPayload(b.readUnsignedByte()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
