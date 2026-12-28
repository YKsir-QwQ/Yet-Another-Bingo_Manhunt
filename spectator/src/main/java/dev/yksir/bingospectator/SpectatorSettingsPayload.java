package dev.yksir.bingospectator;

import dev.yksir.bingospectator.core.SpectatorMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Replies update an existing screen. Only a lobby click requests a new screen. */
public record SpectatorSettingsPayload(SpectatorMode mode, boolean editable, boolean open, boolean failed)
        implements CustomPacketPayload {
    public static final Type<SpectatorSettingsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpectatorSettingsPayload> CODEC = StreamCodec.ofMember(
            (p, b) -> {
                b.writeUtf(p.mode.id, 16);
                b.writeBoolean(p.editable);
                b.writeBoolean(p.open);
                b.writeBoolean(p.failed);
            }, b -> new SpectatorSettingsPayload(SpectatorMode.parse(b.readUtf(16)), b.readBoolean(), b.readBoolean(), b.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** A null selection is a read request from Mod Menu. Permissions are always resolved by the server. */
    public record Request(SpectatorMode selection) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "settings_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(
                (p, b) -> b.writeUtf(p.selection == null ? "" : p.selection.id, 16),
                b -> {
                    String id = b.readUtf(16);
                    return new Request(id.isEmpty() ? null : SpectatorMode.parse(id));
                });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
