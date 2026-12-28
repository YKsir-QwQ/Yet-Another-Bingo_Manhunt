package dev.yksir.bingospectator;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Bounded S2C snapshots/deltas. Slot 0..35 inventory, 36..39 feet..head, 40 offhand. */
public record ManhuntSpectatorInventoryPayload(UUID target, long tick, boolean full, int mode, int selected,
                                              Stats stats, Map<Integer, ItemStack> slots) implements CustomPacketPayload {
    public record Stats(float health, float maxHealth, float absorption, int food, int armor, int level,
                        float experience, int air, int maxAir) {}
    public static final UUID NONE = new UUID(0, 0);
    public static final Type<ManhuntSpectatorInventoryPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bingo_spectator", "spectator_inventory"));
    public ManhuntSpectatorInventoryPayload {
        if (mode < 0 || mode > 3 || selected < 0 || selected > 8 || slots.size() > 41
                || slots.keySet().stream().anyMatch(i -> i < 0 || i > 40)) throw new IllegalArgumentException("Invalid spectator snapshot");
        slots = Map.copyOf(slots);
    }
    public static ManhuntSpectatorInventoryPayload clear(long tick) {
        return new ManhuntSpectatorInventoryPayload(NONE, tick, true, 0, 0, new Stats(0, 20, 0, 0, 0, 0, 0, 0, 300), Map.of());
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, ManhuntSpectatorInventoryPayload> CODEC = StreamCodec.ofMember((p, b) -> {
        b.writeUUID(p.target); b.writeVarLong(p.tick); b.writeBoolean(p.full); b.writeByte(p.mode); b.writeByte(p.selected);
        var s = p.stats;
        b.writeFloat(s.health); b.writeFloat(s.maxHealth); b.writeFloat(s.absorption); b.writeVarInt(s.food);
        b.writeVarInt(s.armor); b.writeVarInt(s.level); b.writeFloat(s.experience); b.writeVarInt(s.air); b.writeVarInt(s.maxAir);
        b.writeVarInt(p.slots.size());
        p.slots.forEach((i, stack) -> { b.writeByte(i); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, stack); });
    }, b -> {
        UUID target = b.readUUID(); long tick = b.readVarLong(); boolean full = b.readBoolean(); int mode = b.readUnsignedByte(), selected = b.readUnsignedByte();
        var stats = new Stats(b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt());
        int count = b.readVarInt(); if (count < 0 || count > 41) throw new IllegalArgumentException("Too many spectator slots");
        Map<Integer, ItemStack> slots = new HashMap<>();
        for (int n = 0; n < count; n++) { int i = b.readUnsignedByte(); if (i > 40 || slots.containsKey(i)) throw new IllegalArgumentException("Invalid spectator slot"); slots.put(i, ItemStack.OPTIONAL_STREAM_CODEC.decode(b)); }
        return new ManhuntSpectatorInventoryPayload(target, tick, full, mode, selected, stats, slots);
    });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
