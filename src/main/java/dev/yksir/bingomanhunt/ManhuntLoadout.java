package dev.yksir.bingomanhunt;

import com.mojang.brigadier.StringReader;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Uses the vanilla item/component parser, without executing a command. */
public final class ManhuntLoadout {
    public static final List<String> DEFAULT_PREY_ITEMS = List.of(
            starterTool("stone_axe"), starterTool("stone_pickaxe"), starterTool("stone_shovel"),
            "minecraft:golden_carrot 16", "minecraft:oak_log 16");
    static final List<String> LEGACY_PREY_ITEMS = List.of(
            starterTool("iron_axe"), starterTool("iron_pickaxe"), starterTool("iron_shovel"),
            "minecraft:golden_carrot 64", "minecraft:oak_log 16");
    public static final List<String> DEFAULT_HUNTER_ITEMS = java.util.stream.Stream.concat(
            java.util.stream.Stream.of(unbreakable("iron_sword")),
            java.util.stream.Stream.concat(LEGACY_PREY_ITEMS.stream(), java.util.stream.Stream.of(unbreakable("iron_chestplate")))).toList();
    static List<String> upgradePreyDefaults(List<String> items, int version) {
        return items == null || (version < 1 && items.isEmpty()) || (version < 3 && sameKit(items, LEGACY_PREY_ITEMS))
                ? DEFAULT_PREY_ITEMS : items;
    }
    private static boolean sameKit(List<String> first, List<String> second) {
        try { return first.stream().map(ManhuntLoadout::canonicalEntry).sorted().toList().equals(second.stream().map(ManhuntLoadout::canonicalEntry).sorted().toList()); }
        catch (RuntimeException ignored) { return false; }
    }
    private static String canonicalEntry(String entry) {
        JsonObject item;
        if (entry.trim().startsWith("{")) item = JsonParser.parseString(entry).getAsJsonObject().deepCopy();
        else {
            String[] parts = entry.trim().split("\\s+");
            if (parts.length > 2) throw new IllegalArgumentException();
            item = new JsonObject(); item.addProperty("id", parts[0]); item.addProperty("count", parts.length == 1 ? 1 : Integer.parseInt(parts[1]));
        }
        if (!item.has("count")) item.addProperty("count", 1);
        // JSON object equality ignores field order; a sorted tree gives the same stable representation.
        return canonicalJson(item).toString();
    }
    private static JsonElement canonicalJson(JsonElement value) {
        if (!value.isJsonObject()) return value;
        JsonObject result = new JsonObject();
        new TreeMap<>(value.getAsJsonObject().asMap()).forEach((key, child) -> result.add(key, canonicalJson(child)));
        return result;
    }
    public static final int MAX_ITEMS = 32, MAX_ENTRY_LENGTH = 4096, MAX_TOTAL_LENGTH = 24000;
    private ManhuntLoadout() {}
    private static String starterTool(String id) {
        return "{\"id\":\"minecraft:" + id + "\",\"count\":1,\"components\":{\"minecraft:unbreakable\":{},\"minecraft:enchantments\":{\"minecraft:efficiency\":5}}}";
    }
    private static String unbreakable(String id) {
        return "{\"id\":\"minecraft:" + id + "\",\"count\":1,\"components\":{\"minecraft:unbreakable\":{}}}";
    }
    public static ItemStack parse(MinecraftServer server, String entry) {
        return parse(server.registryAccess(), entry);
    }
    static ItemStack parse(net.minecraft.core.HolderLookup.Provider registries, String entry) {
        if (entry == null || entry.length() > MAX_ENTRY_LENGTH) throw new IllegalArgumentException("bingo_manhunt.error.kit_size");
        try {
            if (entry.trim().startsWith("{")) {
                ItemStack stack = ItemStack.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(entry)).getOrThrow();
                if (stack.isEmpty() || stack.getCount() < 1 || stack.getCount() > 64) throw new IllegalArgumentException("bingo_manhunt.error.kit_count");
                return stack;
            }
            StringReader reader = new StringReader(entry.trim());
            var item = new ItemParser(registries).parse(reader);
            reader.skipWhitespace();
            int count = reader.canRead() ? reader.readInt() : 1;
            reader.skipWhitespace();
            if (reader.canRead() || count < 1 || count > 64) throw new IllegalArgumentException("bingo_manhunt.error.kit_count");
            ItemStack stack = item.createItemStack(count);
            if (stack.isEmpty()) throw new IllegalArgumentException("bingo_manhunt.error.air");
            return stack;
        } catch (CommandSyntaxException e) { throw new IllegalArgumentException("bingo_manhunt.error.bad_item", e); }
    }
    public static List<String> validate(MinecraftServer server, List<String> entries) {
        if (entries == null || entries.size() > MAX_ITEMS) throw new IllegalArgumentException("bingo_manhunt.error.kit_limit");
        if (entries.stream().mapToInt(e -> e == null ? MAX_TOTAL_LENGTH + 1 : e.length()).sum() > MAX_TOTAL_LENGTH)
            throw new IllegalArgumentException("bingo_manhunt.error.kit_data");
        for (String entry : entries) parse(server, entry);
        return List.copyOf(entries);
    }
    public static String serialize(MinecraftServer server, ItemStack stack) {
        return ItemStack.CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), stack).getOrThrow().toString();
    }
    public static void give(Object spawnService, Collection<?> players) {
        var runtime = ManhuntRuntime.current();
        for (Object player : players) {
            UUID id = (UUID) call(player, "getUuid");
            if (!claimInitialKit(runtime.data, BingoBridge.gameId(), id)) continue;
            List<String> kit = BingoBridge.players(BingoBridge.HUNTERS).contains(id) ? runtime.data.hunterItems
                    : BingoBridge.players(BingoBridge.PREY).contains(id) ? runtime.data.preyItems : List.of();
            for (String entry : kit) {
                ItemStack stack = parse(runtime.server, entry);
                Object wrapped = call(singleton("me.jfenn.bingo.impl.item.ItemStackFactory"), "forStack", stack);
                BingoStarterItems.mark(List.of((me.jfenn.bingo.platform.item.IItemStack) wrapped));
                call(player, "giveOrEquipStack", wrapped);
            }
        }
        runtime.save();
    }
    /** A reconnect or respawn must never refill consumed starting supplies. */
    static boolean claimInitialKit(ManhuntRuntime.Saved data, UUID game, UUID player) {
        if (!game.equals(data.kitGame)) {
            data.kitGame = game; data.kitGranted = new HashSet<>();
        }
        return data.kitGranted.add(player);
    }
}
