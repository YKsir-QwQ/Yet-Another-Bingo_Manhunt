package dev.yksir.bingomanhunt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** One bounded JSON envelope per direction. Client requests contain no authoritative game state. */
public record ManhuntPayload(String json) implements CustomPacketPayload {
    public static final Type<ManhuntPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_manhunt", "state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ManhuntPayload> CODEC = StreamCodec.ofMember(
            (value, buf) -> buf.writeUtf(value.json, 16384), buf -> new ManhuntPayload(buf.readUtf(16384)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
