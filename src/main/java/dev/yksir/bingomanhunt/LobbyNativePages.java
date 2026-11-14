package dev.yksir.bingomanhunt;

import com.google.gson.Gson;
import java.util.*;
import java.util.function.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3d;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** In-world pages using Bingo's original controls. No configuration Screen is opened. */
public final class LobbyNativePages {
    private static final Gson GSON = new Gson();
    private LobbyNativePages() {}
    public static void register(Object component, Vector3d origin) {
        try {
            NativeLobbyUi.branchWhole(component, () -> ManhuntSpawns.active() && !runtime().lobbyTab.equals("root"), replacement -> {
                Map<String, Object> pages = new LinkedHashMap<>();
                for (String role : List.of("hunter", "prey")) {
                    Object settings = NativeLobbyUi.child(replacement), tiers = NativeLobbyUi.child(replacement), cards = NativeLobbyUi.child(replacement), goal = NativeLobbyUi.child(replacement);
                    settings(settings, origin, role); tiers(tiers, origin, role); cards(cards, origin, role); goal(goal, origin, role);
                    pages.put(role, settings); pages.put(role + "_tiers", tiers); pages.put(role + "_cards", cards); pages.put(role + "_goal", goal);
                }
                NativeLobbyUi.switchChildren(replacement, () -> pages.getOrDefault(runtime().lobbyTab, pages.get("hunter")), pages.values());
            });
        } catch (RuntimeException e) { ManhuntMod.LOG.error("Could not create native Manhunt settings pages; preserving Bingo controls", e); }
    }
    private static ManhuntRuntime runtime() { return ManhuntRuntime.current(); }
    private static void button(Object page, Vector3d origin, double x, double y, double width, Supplier<Component> label, BooleanSupplier selected, Consumer<ServerPlayer> action) {
        NativeLobbyUi.button(page, new Vector3d(origin).add(x, y, 0), width, 0.42, label, selected, false,
                handle -> action.accept(NativeLobbyUi.player(handle)));
    }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
    private static void settings(Object page, Vector3d origin, String role) {
        boolean hunter = role.equals("hunter");
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.22, 0), 10.0, text(role + "_config"));
        button(page, origin, -4.45, -2.5, 1.0, () -> text("back_lobby"), () -> false, p -> runtime().openOptions(p));
        NativeLobbyUi.title(page, new Vector3d(origin).add(-2.65, -0.78, 0), 2.5, text("starting_items"));
        button(page, origin, -2.65, -1.4, 2.5, () -> text("edit_items"), () -> false, p -> editItems(page, p, role));
        button(page, origin, -2.65, -2.0, 2.5, () -> text("clear_items"), () -> false,
                p -> runtime().configure(Map.of(role + "Items", "[]")));
        button(page, origin, -2.65, -2.6, 2.5, () -> text("reset_items"), () -> false,
                p -> runtime().configure(Map.of(role + "Items", GSON.toJson(hunter ? ManhuntLoadout.DEFAULT_HUNTER_ITEMS : ManhuntLoadout.DEFAULT_PREY_ITEMS))));
        button(page, origin, -2.65, -3.2, 2.5, () -> Component.translatable("bingo_manhunt.card_count_value", hunter ? runtime().data.hunterCards : runtime().data.preyCards),
                () -> true, p -> runtime().beginCards(p, role));
        NativeLobbyUi.title(page, new Vector3d(origin).add(0.1, -0.78, 0), 2.3, text("spawn_dimension"));
        button(page, origin, 0.1, -1.4, 2.3, () -> dimension(hunter ? runtime().data.hunterDimension : runtime().data.preyDimension), () -> true, p -> {
            List<String> dimensions = ManhuntSpawns.dimensions();
            String selected = hunter ? runtime().data.hunterDimension : runtime().data.preyDimension;
            runtime().configure(Map.of(role + "Dimension", dimensions.get((dimensions.indexOf(selected) + 1) % dimensions.size())));
        });
        String respawnKey = hunter ? "hunter_near_respawn" : "prey_free_respawn";
        NativeLobbyUi.button(page, new Vector3d(origin).add(0.1, -2.0, 0), 2.3, 0.42,
                () -> text(respawnKey), () -> hunter ? runtime().data.hunterRespawnNearPrey : runtime().data.preyFreeRespawn, false,
                p -> runtime().configure(Map.of(hunter ? "hunterRespawnNearPrey" : "preyFreeRespawn",
                        Boolean.toString(!(hunter ? runtime().data.hunterRespawnNearPrey : runtime().data.preyFreeRespawn)))),
                () -> List.of(text(respawnKey).copy().withColor(0x55ff55), text(respawnKey + ".hint")));
        button(page, origin, 0.1, -2.6, 2.3, () -> text("goal"), () -> false, p -> runtime().beginGoal(p, role));
        button(page, origin, 0.1, -3.2, 2.3, () -> ManhuntUiText.goalLabel(hunter ? runtime().data.hunterGoal : runtime().data.preyGoal), () -> true, p -> runtime().beginGoal(p, role));
        NativeLobbyUi.title(page, new Vector3d(origin).add(3.1, -0.78, 0), 3.0, text(role + "_difficulty"));
        List<String> names = new ArrayList<>(ManhuntDefaults.DIFFICULTIES); names.add("custom");
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            button(page, origin, 3.1 + (i % 2 == 0 ? -0.78 : 0.78), -1.4 - (i / 2) * 0.6, 1.45,
                    () -> name.equals("custom") ? text("custom") : Component.translatable("bingo.card_difficulty." + name),
                    () -> name.equals("custom") ? (hunter ? runtime().data.hunterCounts : runtime().data.preyCounts) != null
                            : (hunter ? runtime().data.hunterCounts : runtime().data.preyCounts) == null && name.equals(hunter ? runtime().data.hunterDifficulty : runtime().data.preyDifficulty),
                    p -> { if (name.equals("custom")) runtime().beginTiers(p, role); else runtime().setDifficulty(role, name); });
        }
    }
    private static void goal(Object page, Vector3d origin, String role) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.3, 0), 10.0, text(role + "_goal"));
        java.util.function.Supplier<String> draft = () -> runtime().goalDrafts.getOrDefault(role, role.equals("hunter") ? runtime().data.hunterGoal : runtime().data.preyGoal);
        button(page, origin, 0, -1.0, 5, () -> ManhuntUiText.goalLabel(draft.get()), () -> true, p -> {});
        button(page, origin, -2.5, -1.7, 1.5, () -> Component.literal("−"), () -> false, p ->
                runtime().goalDrafts.put(role, ManhuntGoals.kind(draft.get()) + ":" + Math.max(1, ManhuntGoals.count(draft.get()) - 1)));
        button(page, origin, 0, -1.7, 2.5, () -> text("goal.switch"), () -> false, p ->
                runtime().goalDrafts.put(role, ManhuntGoals.withKind(draft.get(), ManhuntGoals.kind(draft.get()).equals("items") ? "lines" : "items")));
        button(page, origin, 2.5, -1.7, 1.5, () -> Component.literal("+"), () -> false, p ->
                runtime().goalDrafts.put(role, ManhuntGoals.kind(draft.get()) + ":" + Math.min(ManhuntGoals.kind(draft.get()).equals("items") ? 25 : 12, ManhuntGoals.count(draft.get()) + 1)));
        button(page, origin, -2, -2.75, 2.5, () -> text("back"), () -> false, p -> runtime().openOptions(p, role));
        button(page, origin, 2, -2.75, 2.5, () -> text("apply"), () -> true, p -> {
            runtime().configure(Map.of(role + "Goal", draft.get())); runtime().openOptions(p, role);
        });
    }
    private static Component dimension(String id) {
        return switch (id) {
            case "minecraft:overworld" -> text("dimension.overworld");
            case "minecraft:the_nether" -> text("dimension.nether");
            case "minecraft:the_end" -> text("dimension.end");
            default -> Component.literal(id);
        };
    }
    private static void cards(Object page, Vector3d origin, String role) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.3, 0), 10.0, text("card_count"));
        java.util.function.IntSupplier count = () -> runtime().cardDrafts.getOrDefault(role, role.equals("hunter") ? runtime().data.hunterCards : runtime().data.preyCards);
        button(page, origin, -2.3, -1.3, 1.5, () -> Component.literal("−"), () -> false,
                p -> runtime().cardDrafts.put(role, Math.max(1, count.getAsInt() - 1)));
        NativeLobbyUi.button(page, new Vector3d(origin).add(0, -1.3, 0), 2.5, 0.42,
                () -> Component.literal(Integer.toString(count.getAsInt())), () -> true, false, p -> {}, () -> List.of(text(role + "_card_count_hint")));
        button(page, origin, 2.3, -1.3, 1.5, () -> Component.literal("+"), () -> false,
                p -> runtime().cardDrafts.put(role, (int) Math.min(Integer.MAX_VALUE, (long) count.getAsInt() + 1)));
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -2.0, 0), 9.5, text(role + "_card_count_summary"));
        button(page, origin, -2, -2.75, 2.5, () -> text("back"), () -> false, p -> runtime().openOptions(p, role));
        button(page, origin, 2, -2.75, 2.5, () -> text("apply"), () -> true, p -> {
            runtime().configure(Map.of(role + "Cards", Integer.toString(count.getAsInt()))); runtime().openOptions(p, role);
        });
    }
    private static List<Integer> draft(String role) { return runtime().tierDrafts.getOrDefault(role, runtime().counts(role)); }
    private static void tiers(Object page, Vector3d origin, String role) {
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.3, 0), 10.0, text(role + "_difficulty"));
        String[] labels = {"S", "A", "B", "C", "D"};
        for (int index = 0; index < 5; index++) {
            int tier = index; double x = (index - 2) * 1.6;
            button(page, origin, x, -1.05, 1.3, () -> Component.literal("+"), () -> false, p -> adjust(role, tier, 1));
            button(page, origin, x, -1.65, 1.3, () -> Component.literal(labels[tier] + "：" + draft(role).get(tier)), () -> true, p -> {});
            button(page, origin, x, -2.25, 1.3, () -> Component.literal("−"), () -> false, p -> adjust(role, tier, -1));
        }
        button(page, origin, -4.25, -2.9, 1.4, () -> text("back"), () -> false, p -> runtime().openOptions(p, role));
        button(page, origin, 0, -2.9, 5.5, () -> {
            int total = draft(role).stream().mapToInt(Integer::intValue).sum();
            return Component.translatable("bingo_manhunt.tier_total", total, Math.max(0, 25 - total));
        }, () -> false, p -> {});
        button(page, origin, 4.25, -2.9, 1.4, () -> text("apply"), () -> true, p -> {
            runtime().setCounts(role, draft(role)); runtime().openOptions(p, role);
        });
    }
    private static void adjust(String role, int tier, int delta) {
        List<Integer> counts = new ArrayList<>(draft(role)); counts.set(tier, Math.clamp(counts.get(tier) + delta, 0, 25));
        runtime().tierDrafts.put(role, counts);
    }
    private static void editItems(Object page, ServerPlayer player, String role) {
        Object factory = NativeLobbyUi.service(page, "me.jfenn.bingo.platform.player.IContainerMenu$Factory");
        List<Object> stacks = new ArrayList<>();
        for (String entry : role.equals("hunter") ? runtime().data.hunterItems : runtime().data.preyItems)
            stacks.add(call(singleton("me.jfenn.bingo.impl.item.ItemStackFactory"), "forStack", ManhuntLoadout.parse(runtime().server, entry)));
        Object inventory = call(factory, "createSimpleContainer", stacks, 36);
        Object menu = call(factory, "createInventory", inventory, NativeLobbyUi.text(text(role + "_config")), true, NativeLobbyUi.callback(() -> {
            try {
                if (!BingoBridge.mayConfigure(player.getUUID())) throw new IllegalStateException("你没有修改大厅设置的权限");
                List<String> items = new ArrayList<>();
                for (Object wrapped : (Collection<?>) inventory) {
                    ItemStack stack = (ItemStack) call(wrapped, "getStack");
                    if (!stack.isEmpty()) items.add(ManhuntLoadout.serialize(runtime().server, stack));
                }
                runtime().configure(Map.of(role + "Items", GSON.toJson(items)));
            } catch (RuntimeException e) { player.sendSystemMessage(Component.literal("初始物品未保存：" + e.getMessage())); }
        }));
        Object handle = call(NativeLobbyUi.service(page, "me.jfenn.bingo.platform.IPlayerManager"), "getPlayer", player.getUUID());
        call(handle, "openMenu", menu);
    }
}
