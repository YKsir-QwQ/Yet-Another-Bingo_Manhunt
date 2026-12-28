package dev.yksir.bingospectator;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A nullable UUID requests a selection or release. The server rechecks the viewer and target. */
public record SpectatorChoosePayload(UUID target) implements CustomPacketPayload {
    public static final Type<SpectatorChoosePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "choose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpectatorChoosePayload> CODEC = StreamCodec.ofMember((choice, buf) -> {
        buf.writeBoolean(choice.target != null);
        if (choice.target != null) buf.writeUUID(choice.target);
    }, buf -> new SpectatorChoosePayload(buf.readBoolean() ? buf.readUUID() : null));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
