package dev.yksir.bingomanhunt;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.*;
import me.jfenn.bingo.common.team.BingoTeam;
import me.jfenn.bingo.platform.IPlayerHandle;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One live inventory per team and game, shared by every viewer. Only usable cells are persisted. */
public final class ManhuntTeamChests {
    public static boolean lockedStack(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr("bingo_manhunt_chest_locked", false);
    }
    private final ManhuntRuntime runtime;
    private final Map<String, SimpleContainer> inventories = new HashMap<>();
    public ManhuntTeamChests(ManhuntRuntime runtime) { this.runtime = runtime; }
    public void checkRound() {
        UUID game = BingoBridge.gameId();
        if (game.equals(runtime.data.chestGame)) return;
        for (ServerPlayer player : runtime.server.getPlayerList().getPlayers())
            if (player.containerMenu instanceof TeamChestMenu) player.closeContainer();
        inventories.clear(); runtime.data.chestContents.clear(); runtime.data.chestGame = game;
    }
    public boolean available(ServerPlayer player) {
        return runtime.data.teamChest && BingoBridge.phase().equals("PLAYING") && player.isAlive() && !player.isSpectator()
                && !runtime.outOfPlay(player.getUUID()) && BingoBridge.playerTeam(player.getUUID()) != null;
    }
    boolean valid(ServerPlayer player, UUID game, String team) {
        Object actual = BingoBridge.playerTeam(player.getUUID());
        return available(player) && game.equals(BingoBridge.gameId()) && actual != null && team.equals(BingoBridge.teamId(actual));
    }
    /** Bingo attributes item captures to a player. Include the shared inventory exactly once per team. */
    public static TeamChestScoring scoring(IPlayerHandle handle, BingoTeam expectedTeam) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || runtime.chests == null || !runtime.data.teamChest
                || !BingoBridge.phase().equals("PLAYING") || !BingoBridge.gameId().equals(runtime.data.chestGame))
            return null;
        UUID id = handle.getUuid();
        if (!(BingoBridge.playerTeam(id) instanceof BingoTeam team) || (expectedTeam != null && team != expectedTeam)
                || team.getCardId() == null) return null;
        var chests = runtime.chests;
        if (!runtime.data.chestContents.containsKey(team.getId()) && !chests.inventories.containsKey(team.getId()))
            return null;
        for (var member : team.getPlayers()) {
            ServerPlayer player = runtime.server.getPlayerList().getPlayer(member.getUuid());
            if (player == null || !player.isAlive() || player.isSpectator() || runtime.outOfPlay(member.getUuid())) continue;
            if (!member.getUuid().equals(id)) return null;
            // After a server restart the chest may still be on disk with no viewers.
            var inventory = chests.inventories.computeIfAbsent(team.getId(), key -> chests.create(key, runtime.data.chestGame));
            return new TeamChestScoring(inventory, runtime.data.teamChestSize);
        }
        return null;
    }
    public void open(ServerPlayer player) {
        if (!available(player)) throw new IllegalStateException("bingo_manhunt.error.chest");
        checkRound();
        Object team = BingoBridge.playerTeam(player.getUUID());
        String id = BingoBridge.teamId(team);
        UUID game = runtime.data.chestGame;
        SimpleContainer inventory = inventories.computeIfAbsent(id, key -> create(key, game));
        player.openMenu(new SimpleMenuProvider((sync, playerInventory, viewer) ->
                new TeamChestMenu(sync, playerInventory, inventory, runtime.data.teamChestSize,
                        other -> other instanceof ServerPlayer serverPlayer && valid(serverPlayer, game, id)), title(team)));
    }
    private Component title(Object team) {
        String id = BingoBridge.teamId(team);
        if (runtime.enabled() && id.equals(BingoBridge.HUNTERS)) return Component.translatable("bingo_manhunt.chest.hunter");
        if (runtime.enabled() && id.equals(BingoBridge.PREY)) return Component.translatable("bingo_manhunt.chest.prey");
        String color = ((Enum<?>) BingoAccess.call(team, "getTextColor")).name().toLowerCase(Locale.ROOT);
        return Component.translatable("bingo_manhunt.chest.color." + color);
    }
    private SimpleContainer create(String team, UUID game) {
        return inventory(runtime.server.registryAccess(), runtime.data.teamChestSize,
                runtime.data.chestContents.getOrDefault(team, List.of()), contents -> {
                    if (game.equals(runtime.data.chestGame)) runtime.data.chestContents.put(team, contents);
                });
    }
    static SimpleContainer inventory(net.minecraft.core.HolderLookup.Provider registries, int usable, List<String> saved,
                                     java.util.function.Consumer<List<String>> changed) {
        if (!Set.of(9, 18, 27).contains(usable)) throw new IllegalArgumentException("Invalid chest size");
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        boolean[] ready = {false};
        var inventory = new SimpleContainer(27) {
            @Override public void setChanged() {
                super.setChanged();
                if (!ready[0]) return;
                var contents = new ArrayList<String>();
                for (int i = 0; i < usable; i++) {
                    ItemStack item = getItem(i);
                    contents.add(item.isEmpty() ? "" : ItemStack.CODEC.encodeStart(ops, item).getOrThrow().toString());
                }
                changed.accept(contents);
            }
        };
        for (int i = 0; i < Math.min(usable, saved.size()); i++) {
            if (saved.get(i).isEmpty()) continue;
            inventory.setItem(i, ItemStack.CODEC.parse(ops, JsonParser.parseString(saved.get(i))).getOrThrow());
        }
        for (int i = usable; i < 27; i++) {
            var barrier = new ItemStack(Items.BARRIER);
            var marker = new CompoundTag(); marker.putBoolean("bingo_manhunt_chest_locked", true);
            barrier.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
            barrier.set(DataComponents.CUSTOM_NAME, Component.translatable("bingo_manhunt.chest.disabled").withStyle(ChatFormatting.RED));
            inventory.setItem(i, barrier);
        }
        ready[0] = true;
        return inventory;
    }
}
