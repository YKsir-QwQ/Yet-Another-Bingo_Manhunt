package dev.yksir.bingomanhunt;

import com.google.gson.Gson;
import dev.yksir.bingomanhunt.core.SpawnRing;
import java.util.*;
import java.util.function.*;
import me.jfenn.bingo.common.card.CardService;
import me.jfenn.bingo.common.config.BingoConfig;
import me.jfenn.bingo.common.menu.*;
import me.jfenn.bingo.common.options.OptionsService;
import me.jfenn.bingo.common.state.BingoState;
import me.jfenn.bingo.generated.StringKey;
import me.jfenn.bingo.platform.IEntityManager;
import me.jfenn.bingo.platform.IPlayerManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3d;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Dedicated in-world match dashboard, using the same buttons and typography as Bingo. */
public final class LobbyNativePages {
    private static final Gson GSON = new Gson();
    private LobbyNativePages() {}
    public static void register(Object component, Vector3d origin, Object options, Object game, Object state) {
        try {
            NativeLobbyUi.branchWhole(component, ManhuntSpawns::active, replacement -> {
                Map<String, Object> pages = new LinkedHashMap<>();
                var home = (MenuComponent) NativeLobbyUi.child(replacement);
                root(home, origin, (OptionsService) options, game);
                pages.put("root", home);
                pages.put("options", new MatchOptions(home, origin, (OptionsService) options, (BingoState) state));
                for (String role : List.of("hunter", "prey")) {
                    Object settings = NativeLobbyUi.child(replacement), tiers = NativeLobbyUi.child(replacement);
                    settings(settings, origin, role); tiers(tiers, origin, role);
                    pages.put(role, settings); pages.put(role + "_tiers", tiers);
                }
                NativeLobbyUi.switchChildren(replacement, () -> pages.getOrDefault(runtime().lobbyTab, home), pages.values());
            });
        } catch (RuntimeException e) { ManhuntMod.LOG.error("Could not create native Manhunt settings pages; preserving Bingo controls", e); }
    }
    private static ManhuntRuntime runtime() { return ManhuntRuntime.current(); }
    private static Component text(String key) { return Component.translatable("bingo_manhunt." + key); }
    private static void action(Object page, Vector3d origin, double x, double y, double width, String key, Consumer<ServerPlayer> click) {
        NativeLobbyUi.action(page, new Vector3d(origin).add(x, y, 0), width, 0.4, switch (key) {
            case "lobby.options" -> "⋯";
            case "lobby.back_to_bingo" -> "⬅";
            case "hunter_config", "prey_config" -> "⚙";
            case "reset_items" -> "↻";
            case "edit_items" -> "✎";
            case "clear_items" -> "×";
            default -> null;
        }, () -> text(key), false,
                handle -> click.accept(NativeLobbyUi.player(handle)),
                () -> key.endsWith("_items") ? List.of(text(key + ".hint")) : List.of(), NativeLobbyUi.NATIVE_TEXT_SCALE);
    }

    // Both faction cards share a baseline with the clock and start button.
    // Joining and starting use their own Bingo permissions.
    private static final double COLUMN = 2.5;
    static void root(MenuComponent page, Vector3d origin, OptionsService options, Object game) {
        faction(page, new Vector3d(origin).add(-2.65, 0, 0), "hunter");
        faction(page, new Vector3d(origin).add(2.65, 0, 0), "prey");
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), COLUMN, text("mode"));
        TimerKt.registerTimer(page, new Vector3d(origin).add(0, -1.3, 0), COLUMN, options);
        NativeLobbyUi.primary(page, new Vector3d(origin).add(0, -1.95, 0), COLUMN, "▶", "minecraft:green_concrete",
                () -> Component.translatable(StringKey.OptionsStart.getKey()).withColor(0xffffff), NativeLobbyUi.Access.START, player -> {
                    if (Boolean.TRUE.equals(call(game, "start", false, false)))
                        call(options, "broadcastHotbarMessage", player, page.getText().string(StringKey.CommandStartSuccess));
                }, LobbyManhuntOption::tooltip);
        action(page, origin, 0, -2.45, COLUMN, "lobby.options", player -> runtime().openOptions(player, "options"));
        action(page, origin, 0, -2.95, COLUMN, "lobby.back_to_bingo", player -> runtime().setEnabled(false));
    }
    // Joining through a command doesn't rebuild the native menu. Redraw only when the roster size changes.
    static void watchCount(MenuComponent page, IntSupplier count) {
        int[] last = {count.getAsInt()};
        page.getOnTick().invoke(tracker -> {
            int next = count.getAsInt();
            if (next != last[0]) {
                last[0] = next;
                page.markDirty();
            }
            return kotlin.Unit.INSTANCE;
        });
    }
    private static void faction(MenuComponent page, Vector3d origin, String role) {
        boolean hunter = role.equals("hunter");
        String team = hunter ? BingoBridge.HUNTERS : BingoBridge.PREY;
        int color = hunter ? 0xff8585 : 0x80caff;
        NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -.5, 0), COLUMN, .3,
                hunter ? "minecraft:red_concrete" : "minecraft:blue_concrete");
        IntSupplier size = () -> {
            Object faction = BingoBridge.available() ? BingoBridge.team(team) : null;
            return faction == null ? 0 : ((Collection<?>) call(faction, "getPlayers")).size();
        };
        watchCount(page, size);
        NativeLobbyUi.label(page, new Vector3d(origin).add(0, -.45, 0),
                () -> Component.translatable("bingo_manhunt." + role + "_count", size.getAsInt()).withColor(color), .81f);
        NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -1.30, 0), COLUMN, .7);
        NativeLobbyUi.label(page, new Vector3d(origin).add(0, -.90, 0), () -> {
            if (hunter) return text("lobby.hunter_goal");
            var data = runtime().data;
            return Component.translatable("bingo_manhunt.lobby.goal", data.preyCards, ManhuntUiText.goalLabel(data.preyGoal));
        }, .72f);
        NativeLobbyUi.label(page, new Vector3d(origin).add(0, -1.19, 0), () -> {
            var data = runtime().data;
            var difficulty = (hunter ? data.hunterCounts : data.preyCounts) != null ? text("custom")
                    : Component.translatable("bingo.card_difficulty." + (hunter ? data.hunterDifficulty : data.preyDifficulty));
            return Component.translatable("bingo_manhunt.difficulty", difficulty).withColor(0xffdc87);
        }, .72f);
        NativeLobbyUi.primary(page, new Vector3d(origin).add(0, -1.95, 0), COLUMN,
                hunter ? "⚔" : "⚑", hunter ? "minecraft:red_concrete" : "minecraft:blue_concrete",
                () -> text("join_" + role).copy().withColor(0xffffff), NativeLobbyUi.Access.JOIN,
                player -> runtime().join(NativeLobbyUi.player(player), role), () -> roster(team, role, color));
        action(page, origin, 0, -2.45, COLUMN, role + "_config", player -> runtime().openOptions(player, role));
        NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -2.95, 0), COLUMN, .4);
        NativeLobbyUi.label(page, new Vector3d(origin).add(0, -2.83, 0), () -> {
            var data = runtime().data;
            boolean oneLife = data.hardcore || !hunter;
            String status = oneLife ? "lobby.one_life" : hunter && data.hunterRespawnNearPrey
                    ? "hunter_near_respawn" : "lobby.respawn";
            return text(status).copy().withColor(color);
        }, .72f);
    }

    private static List<Component> roster(String team, String role, int color) {
        var tooltip = new ArrayList<Component>();
        tooltip.add(text("join_" + role).copy().withColor(color));
        Object faction = BingoBridge.available() ? BingoBridge.team(team) : null;
        if (faction != null) {
            var members = (Collection<?>) call(faction, "getPlayers");
            members.stream().map(member -> (String) call(member, "getName"))
                    .sorted(String.CASE_INSENSITIVE_ORDER).limit(6)
                    .forEach(name -> tooltip.add(Component.literal(name)));
            if (members.size() > 6) tooltip.add(Component.literal("+" + (members.size() - 6)));
        }
        tooltip.add(text(role + "_goal.hint"));
        return tooltip;
    }

    /** Shared controls for both faction cards. */
    public static final class MatchOptions extends MenuComponent {
        MatchOptions(MenuComponent parent, Vector3d origin, OptionsService options, BingoState state) {
            super(parent.getKoinScope());
            NativeLobbyUi.back(this, origin, player -> runtime().openOptions(NativeLobbyUi.player(player)));
            LobbyFeatures.special(this, new Vector3d(origin).add(-2.65, 0, 0));
            var rules = new Vector3d(origin).add(-.6, 0, 0);
            NativeLobbyUi.title(this, new Vector3d(rules).add(0, -.5, 0), LobbyFeatures.WIDTH, text("lobby.rules"));
            NativeLobbyUi.variants(this, () -> runtime().data.sealSingle || runtime().data.sealLines,
                    page -> rules(page, rules, true), page -> rules(page, rules, false));
            LobbyFeatures.world(this, new Vector3d(origin).add(1.45, 0, 0), options);
            var tools = new Vector3d(origin).add(3.5, 0, 0);
            LobbyFeatures.tools(this, tools, LobbyFeatures.observerSettings());
            CardRerollKt.registerCardReroll(this, LobbyFeatures.row(tools, 4, 5), LobbyFeatures.WIDTH, LobbyFeatures.HEIGHT,
                    state, service(BingoConfig.class), options, service(CardService.class),
                    service(IPlayerManager.class), service(IEntityManager.class));
        }
        static void rules(Object page, Vector3d origin, boolean seals) {
            int rows = seals ? 4 : 3;
            rule(page, LobbyFeatures.row(origin, 0, rows), "sealSingle", "seal_single", () -> text("lobby.tile"), () -> runtime().data.sealSingle);
            rule(page, LobbyFeatures.row(origin, 1, rows), "sealLines", "seal_lines", () -> text("lobby.line"), () -> runtime().data.sealLines);
            if (seals) duration(page, LobbyFeatures.row(origin, 2, rows), false);
            duration(page, LobbyFeatures.row(origin, rows - 1, rows), true);
        }
        static int nextDuration(int seconds) {
            for (int preset : new int[]{300, 600, 900, 1200}) if (seconds < preset) return preset;
            return 300;
        }
        private static void duration(Object page, Vector3d position, boolean full) {
            IntSupplier value = () -> full ? runtime().data.fullSealSeconds : runtime().data.sealSeconds;
            String key = full ? "fullSealSeconds" : "sealSeconds";
            NativeLobbyUi.action(page, position, LobbyFeatures.WIDTH, LobbyFeatures.HEIGHT, "⇄",
                    () -> Component.translatable(full ? "bingo_manhunt.lobby.board_duration" : "bingo_manhunt.lobby.duration",
                            ManhuntUiText.duration(value.getAsInt())).withColor(0x9ce8ff), false,
                    player -> runtime().configure(Map.of(key, Integer.toString(nextDuration(value.getAsInt())))),
                    () -> List.of(text(full ? "full_seal_seconds" : "seal_seconds"), text("lobby.duration_hint")), .60f);
        }
        private static void rule(Object page, Vector3d position, String key, String hint, Supplier<Component> label, BooleanSupplier active) {
            NativeLobbyUi.toggle(page, position, LobbyFeatures.WIDTH, LobbyFeatures.HEIGHT,
                    label, active, player -> runtime().configure(Map.of(key, Boolean.toString(!active.getAsBoolean()))),
                    () -> List.of(label.get().copy().withColor(0x55ff55), text(hint + ".hint")), .7f, NativeLobbyUi.Access.CONFIGURE);
        }
        private <T> T service(Class<T> type) { return type.cast(NativeLobbyUi.service(this, type.getName())); }
    }
    private static void settings(Object page, Vector3d origin, String role) {
        boolean hunter = role.equals("hunter");
        NativeLobbyUi.back(page, origin, p -> runtime().openOptions(NativeLobbyUi.player(p)));
        // Four compact columns; every title starts at the native y=-0.5 baseline.
        NativeLobbyUi.title(page, new Vector3d(origin).add(-2.6, -0.5, 0), 2.0, text("lobby." + role + "_kit"));
        action(page, origin, -2.6, -1.0, 2.0, "edit_items", p -> editItems(page, p, role));
        action(page, origin, -2.6, -1.5, 2.0, "clear_items", p -> runtime().configure(Map.of(role + "Items", "[]")));
        action(page, origin, -2.6, -2.0, 2.0, "reset_items", p -> runtime().configure(Map.of(role + "Items",
                GSON.toJson(hunter ? ManhuntLoadout.DEFAULT_HUNTER_ITEMS : ManhuntLoadout.DEFAULT_PREY_ITEMS))));
        var life = new Vector3d(origin).add(-2.6, -2.6, 0);
        NativeLobbyUi.variants(page, () -> runtime().data.hardcore,
                child -> lives(child, life, hunter, true), child -> lives(child, life, hunter, false));

        var spawn = new Vector3d(origin).add(-.5, 0, 0);
        if (hunter) {
            NativeLobbyUi.variants(page, () -> "same".equals(runtime().data.spawnRange),
                    child -> spawn(child, spawn, "hunter", true), child -> spawn(child, spawn, "hunter", false));
            NativeLobbyUi.action(page, new Vector3d(spawn).add(0, -2.6, 0), 2.0, .4, "⇄",
                    () -> text("same".equals(runtime().data.spawnRange) ? "lobby.same" : "spawn_range." + runtime().data.spawnRange),
                    false, player -> {
                        var presets = SpawnRing.Preset.values();
                        int next = (SpawnRing.Preset.from(runtime().data.spawnRange).ordinal() + 1) % presets.length;
                        runtime().configure(Map.of("spawnRange", presets[next].id));
                    }, () -> List.of(text("spawn_range"), text("spawn_range.hint")), .65f);
        } else spawn(page, spawn, role, false);

        cardRules(page, new Vector3d(origin).add(1.6, 0, 0), hunter);

        NativeLobbyUi.title(page, new Vector3d(origin).add(3.5, -0.5, 0), 1.6, text("lobby.difficulty"));
        List<String> names = ManhuntDefaults.DIFFICULTIES;
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            NativeLobbyUi.button(page, new Vector3d(origin).add(3.5, -0.9 - i * 0.4, 0), 1.6, 0.3,
                    () -> Component.translatable("bingo.card_difficulty." + name),
                    () -> (hunter ? runtime().data.hunterCounts : runtime().data.preyCounts) == null && name.equals(hunter ? runtime().data.hunterDifficulty : runtime().data.preyDifficulty),
                    false, p -> runtime().setDifficulty(role, name), List::of, 0.7f);
        }
        action(page, origin, 3.5, -0.9 - names.size() * 0.4 - 0.1, 1.6, "custom", p -> runtime().beginTiers(p, role));
    }
    static void lives(Object page, Vector3d bottom, boolean hunter, boolean hardcore) {
        if (hardcore || !hunter) {
            NativeLobbyUi.panel(page, bottom, 2, .4);
            NativeLobbyUi.label(page, new Vector3d(bottom).add(0, .11, 0),
                    () -> text(hardcore ? "lobby.hardcore_life" : "lobby.one_life").copy().withColor(0xffb4a8), .6f);
            return;
        }
        String key = "hunter_near_respawn";
        BooleanSupplier enabled = () -> runtime().data.hunterRespawnNearPrey;
        NativeLobbyUi.textOnlyButton(page, bottom, 2, .4, () -> text(key), enabled,
                p -> runtime().configure(Map.of("hunterRespawnNearPrey",
                        Boolean.toString(!enabled.getAsBoolean()))),
                () -> List.of(text(key).copy().withColor(0x55ff55), text(key + ".hint")), .58f);
    }
    static void spawn(Object page, Vector3d origin, String role, boolean shared) {
        if (shared) {
            NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), 2, text("spawn_dimension"));
            NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -2.0, 0), 2, 1.4);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -1.2, 0),
                    () -> ManhuntUiText.dimension(runtime().data.preyDimension).copy().withColor(0x80caff), .7f);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -1.63, 0), () -> text("lobby.follow_prey"), .65f);
            return;
        }
        boolean hunter = role.equals("hunter");
        var dimensions = ManhuntSpawns.dimensions();
        NativeLobbyUi.radio(page, origin, 2, hunter ? 2.1 : 2.7, text("spawn_dimension"),
                dimensions.stream().map(ManhuntUiText::dimension).toList(),
                () -> Math.max(0, dimensions.indexOf(hunter ? runtime().data.hunterDimension : runtime().data.preyDimension)),
                index -> runtime().configure(Map.of(role + "Dimension", dimensions.get(index))));
    }
    static void cardRules(Object page, Vector3d origin, boolean hunter) {
        if (hunter) {
            NativeLobbyUi.title(page, new Vector3d(origin).add(0, -.5, 0), 2, text("lobby.unlimited"));
            NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -1.55, 0), 2, .95);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -.98, 0),
                    () -> text("lobby.full_card").copy().withColor(0xffb4a8), .65f);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -1.32, 0), () -> text("lobby.next_card"), .65f);
            NativeLobbyUi.panel(page, new Vector3d(origin).add(0, -2.6, 0), 2, .95);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -2.03, 0),
                    () -> text("lobby.full_seal").copy().withColor(0x80caff), .6f);
            NativeLobbyUi.label(page, new Vector3d(origin).add(0, -2.37, 0), () -> ManhuntUiText.duration(runtime().data.fullSealSeconds), .65f);
            return;
        }
        Supplier<String> goal = () -> runtime().data.preyGoal;
        Consumer<String> change = value -> runtime().configure(Map.of("preyGoal", value));
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.5, 0), 2.0, text("goal"));
        NativeLobbyUi.number(page, new Vector3d(origin).add(0, -0.9, 0), 2.0,
                () -> ManhuntGoals.count(goal.get()), 1, () -> ManhuntGoals.kind(goal.get()).equals("items") ? 25 : 12,
                n -> ManhuntUiText.goalLabel(ManhuntGoals.kind(goal.get()) + ":" + n),
                value -> change.accept(ManhuntGoals.kind(goal.get()) + ":" + value));
        NativeLobbyUi.action(page, new Vector3d(origin).add(0, -1.3, 0), 2.0, 0.3, "⇄",
                () -> text("goal." + ManhuntGoals.kind(goal.get()) + ".name"), false,
                p -> change.accept(ManhuntGoals.withKind(goal.get(), ManhuntGoals.kind(goal.get()).equals("items") ? "lines" : "items")), List::of, 0.7f);
        NativeLobbyUi.title(page, new Vector3d(origin).add(0, -2.0, 0), 2, text("card_count"));
        NativeLobbyUi.number(page, new Vector3d(origin).add(0, -2.4, 0), 2,
                () -> runtime().data.preyCards, 1, () -> Integer.MAX_VALUE,
                n -> Component.literal(Integer.toString(n)), value -> runtime().configure(Map.of("preyCards", Integer.toString(value))));
    }
    private static List<Integer> draft(String role) { return runtime().tierDrafts.getOrDefault(role, runtime().counts(role)); }
    private static void tiers(Object page, Vector3d origin, String role) {
        NativeLobbyUi.back(page, origin, p -> runtime().openOptions(NativeLobbyUi.player(p), role));
        // Geometry and tier colors match Bingo's ItemDistribution.kt (0.5-wide tiers with 0.1 gaps).
        Vector3d distribution = new Vector3d(origin).add(-1.1, -0.1, 0);
        NativeLobbyUi.title(page, new Vector3d(distribution).add(0, -0.4, 0), 2.9, text(role + "_difficulty"));
        NativeLobbyUi.panel(page, new Vector3d(distribution).add(0, -1.975, 0), 2.9, 0.95);
        String[] labels = {"S", "A", "B", "C", "D"};
        int[] colors = {0xaa0000, 0xff5555, 0xffaa00, 0xffff55, 0x55ff55};
        for (int index = 0; index < 5; index++) {
            int tier = index; double x = (index - 2) * 0.6;
            for (int delta : new int[]{1, -1}) NativeLobbyUi.textOnlyButton(page, new Vector3d(distribution).add(x, delta > 0 ? -0.925 : -2.55, 0),
                    0.5, 0.425, () -> Component.literal(delta > 0 ? "+" : "-"), () -> true,
                    p -> adjust(role, tier, delta), List::of, 0.7f);
            NativeLobbyUi.label(page, new Vector3d(distribution).add(x, -1.4375, 0), () -> Component.literal(labels[tier]).withColor(colors[tier]).withStyle(net.minecraft.ChatFormatting.BOLD), 1f);
            NativeLobbyUi.label(page, new Vector3d(distribution).add(x, -1.7625, 0), () -> {
                int total = draft(role).stream().mapToInt(Integer::intValue).sum();
                return Component.literal(Integer.toString(draft(role).get(tier))).withColor(total == 25 ? 0xffffff : total < 25 ? 0xffff55 : 0xff5555);
            }, 1f);
        }
        NativeLobbyUi.title(page, new Vector3d(origin).add(2.1, -0.5, 0), 2.5, text("tier_summary"));
        NativeLobbyUi.label(page, new Vector3d(origin).add(2.1, -1.0, 0), () -> Component.translatable("bingo_manhunt.tier_sum", draft(role).stream().mapToInt(Integer::intValue).sum()), 0.7f);
        NativeLobbyUi.label(page, new Vector3d(origin).add(2.1, -1.5, 0), () -> Component.translatable("bingo_manhunt.tier_blanks", Math.max(0, 25 - draft(role).stream().mapToInt(Integer::intValue).sum())), 0.7f);
        NativeLobbyUi.label(page, new Vector3d(origin).add(2.1, -2.0, 0), () -> text(role + "_config"), 0.7f);
        action(page, origin, 2.1, -2.65, 2.5, "apply", p -> { runtime().setCounts(role, draft(role)); runtime().openOptions(p, role); });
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
                if (!BingoBridge.mayConfigure(player.getUUID())) throw new IllegalStateException("bingo_manhunt.error.lobby_rights");
                List<String> items = new ArrayList<>();
                for (Object wrapped : (Collection<?>) inventory) {
                    ItemStack stack = (ItemStack) call(wrapped, "getStack");
                    if (!stack.isEmpty()) items.add(ManhuntLoadout.serialize(runtime().server, stack));
                }
                runtime().configure(Map.of(role + "Items", GSON.toJson(items)));
            } catch (RuntimeException e) { player.sendSystemMessage(Component.translatable("bingo_manhunt.message.kit", ManhuntText.problem(e))); }
        }));
        Object handle = call(NativeLobbyUi.service(page, "me.jfenn.bingo.platform.IPlayerManager"), "getPlayer", player.getUUID());
        call(handle, "openMenu", menu);
    }
}
