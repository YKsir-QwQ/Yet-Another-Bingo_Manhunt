package dev.yksir.bingospectator;

import dev.yksir.bingospectator.core.SpectatorMode;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Only the server populates the picker and confirms the active camera. */
public record SpectatorStatePayload(boolean active, String mode, List<Target> targets, UUID camera)
        implements CustomPacketPayload {
    public record Target(UUID id, String name) {}
    public static final int LIMIT = 1024;
    public static final Type<SpectatorStatePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "state"));
    public SpectatorStatePayload {
        SpectatorMode.parse(mode);
        if (targets.size() > LIMIT || !active && (!targets.isEmpty() || camera != null))
            throw new IllegalArgumentException("Invalid spectator state");
        targets = List.copyOf(targets);
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, SpectatorStatePayload> CODEC = StreamCodec.ofMember((state, buf) -> {
        buf.writeBoolean(state.active);
        buf.writeUtf(state.mode, 16);
        buf.writeVarInt(state.targets.size());
        for (Target target : state.targets) {
            buf.writeUUID(target.id);
            buf.writeUtf(target.name, 64);
        }
        buf.writeBoolean(state.camera != null);
        if (state.camera != null) buf.writeUUID(state.camera);
    }, buf -> {
        boolean active = buf.readBoolean();
        String mode = buf.readUtf(16);
        int count = buf.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid spectator target count");
        List<Target> targets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) targets.add(new Target(buf.readUUID(), buf.readUtf(64)));
        return new SpectatorStatePayload(active, mode, targets, buf.readBoolean() ? buf.readUUID() : null);
    });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
