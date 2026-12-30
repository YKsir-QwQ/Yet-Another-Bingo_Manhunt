import java.lang.reflect.*;
import java.time.Instant;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Run only in a temporary Fabric probe mod. All drawing is recorded; no graphics context is required. */
public final class ManhuntRenderProbe implements ClientModInitializer, DedicatedServerModInitializer {
    // Run after *all* common entrypoints have registered their commands, regardless of mod load order.
    @Override public void onInitializeClient() { onInitialize(); }
    @Override public void onInitializeServer() { onInitialize(); }
    static ClassLoader loader;
    static Class<?> type(String name) throws Exception { return Class.forName(name, true, loader); }
    static Object call(Object target, String name, Object... args) throws Exception {
        return type("dev.yksir.bingomanhunt.BingoAccess").getMethod("call", Object.class, String.class, Object[].class).invoke(null, target, name, args);
    }
    static Object make(String name, Object... args) throws Exception {
        for (Constructor<?> c : type(name).getConstructors()) if (c.getParameterCount() == args.length) {
            try { return c.newInstance(args); } catch (IllegalArgumentException ignored) {}
        }
        throw new IllegalStateException("Missing constructor " + name);
    }
    static Object defaults(String name) throws Exception {
        for (Constructor<?> c : type(name).getConstructors()) if (c.getParameterCount() == 0) return c.newInstance();
        for (Constructor<?> c : type(name).getConstructors()) {
            Class<?>[] types = c.getParameterTypes();
            if (types.length < 2 || !types[types.length - 1].getName().equals("kotlin.jvm.internal.DefaultConstructorMarker") || types[types.length - 2] != int.class) continue;
            Object[] values = new Object[types.length];
            for (int i = 0; i < types.length; i++) if (types[i].isPrimitive()) values[i] = primitive(types[i]);
            values[types.length - 2] = (1 << (types.length - 2)) - 1;
            return c.newInstance(values);
        }
        throw new IllegalStateException("Missing default constructor " + name);
    }
    static Object primitive(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == float.class) return 0f;
        if (type == double.class) return 0d;
        if (type == long.class) return 0L;
        if (type == int.class) return 0;
        return null;
    }
    static Object proxy(String name, InvocationHandler body) throws Exception {
        Class<?> target = type(name);
        return Proxy.newProxyInstance(loader, new Class<?>[]{target}, (p, m, a) -> switch (m.getName()) {
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == a[0];
            case "toString" -> "ManhuntProbe(" + name + ")";
            default -> body.invoke(p, m, a);
        });
    }
    static Object noop(String name) throws Exception { return proxy(name, (p, m, a) -> primitive(m.getReturnType())); }
    // Test-only allocation permits exercising the injected denial path without a running world.
    static Object uninitialized(String name) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field field = unsafeClass.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return unsafeClass.getMethod("allocateInstance", Class.class).invoke(field.get(null), type(name));
    }
    static void field(Object target, String name, Object value) throws Exception {
        for (Class<?> owner = target.getClass(); owner != null; owner = owner.getSuperclass()) {
            try { Field field = owner.getDeclaredField(name); field.setAccessible(true); field.set(target, value); return; }
            catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
    }
    void privacy() throws Exception {
        Class<?> runtimeClass = type("dev.yksir.bingomanhunt.ManhuntRuntime");
        Field current = runtimeClass.getDeclaredField("current"); current.setAccessible(true);
        Object previous = current.get(null);
        try {
            UUID preyId = UUID.randomUUID(), hunterId = UUID.randomUUID();
            Object runtime = uninitialized(runtimeClass.getName());
            Object data = defaults("dev.yksir.bingomanhunt.ManhuntRuntime$Saved");
            data.getClass().getField("enabled").set(data, true);
            Object match = make("dev.yksir.bingomanhunt.core.ManhuntMatch", Set.of(hunterId), Set.of(preyId));
            field(runtime, "data", data); field(runtime, "match", match); current.set(null, runtime);
            Map<UUID, List<?>> titles = new HashMap<>();
            Object prey = proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> {
                if (m.getName().equals("sendTitle")) { titles.put(preyId, Arrays.asList(a)); return null; }
                return m.getName().equals("getUuid") ? preyId : primitive(m.getReturnType());
            });
            Object hunter = proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> {
                if (m.getName().equals("sendTitle")) { titles.put(hunterId, Arrays.asList(a)); return null; }
                return m.getName().equals("getUuid") ? hunterId : primitive(m.getReturnType());
            });
            Object team = uninitialized("me.jfenn.bingo.common.team.BingoTeam"); field(team, "id", "bingo_red");
            Object preyTeam = uninitialized("me.jfenn.bingo.common.team.BingoTeam"); field(preyTeam, "id", "bingo_blue");
            Object views = uninitialized("me.jfenn.bingo.common.map.CardViewService");
            checkCardNames(views, data, team, preyTeam);
            if (!Boolean.TRUE.equals(call(views, "isViewingCard", hunter, preyTeam))) throw new IllegalStateException("Hunter cannot inspect prey card");
            Object messages = uninitialized("me.jfenn.bingo.common.scoring.GameMessageService");
            Object message = uninitialized("me.jfenn.bingo.common.scoring.GameMessage$ItemScored"); field(message, "team", "bingo_red");
            for (boolean eliminated : List.of(false, true)) {
                if (eliminated) call(match, "die", preyId);
                if (!Boolean.FALSE.equals(call(views, "isViewingCard", prey, team))) throw new IllegalStateException("Hunter card leaked");
                if (!Boolean.FALSE.equals(call(views, "isViewingCard", prey, null))) throw new IllegalStateException("Hunter preview leaked");
                if (!Boolean.FALSE.equals(call(messages, "isEnabled", prey, message))) throw new IllegalStateException("Hunter notification leaked");
                if (call(messages, "createMessagePacket", prey, message) != null) throw new IllegalStateException("Hunter history leaked");
            }
            Object manager = proxy("me.jfenn.bingo.platform.IPlayerManager", (p, m, a) -> m.getName().equals("getPlayers") ? List.of(prey, hunter) : null);
            Object notifications = uninitialized("me.jfenn.bingo.common.scoring.ScoreUpdateService");
            Method filtered = Arrays.stream(notifications.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$hideCapture") && m.getParameterCount() == 5).findFirst().orElseThrow();
            filtered.setAccessible(true);
            List<?> recipients = (List<?>) filtered.invoke(notifications, manager, null, team, null, null);
            if (!recipients.equals(List.of(hunter))) throw new IllegalStateException("Hunter score/sound leaked");
            for (String name : List.of("me.jfenn.bingo.common.game.GameService", "me.jfenn.bingo.common.timer.CountdownService")) {
                Object service = uninitialized(name);
                Method hook = Arrays.stream(service.getClass().getDeclaredMethods())
                        .filter(m -> m.getName().contains(name.endsWith("GameService") ? "manhunt$startingTitle" : "manhunt$startedTitle"))
                        .findFirst().orElseThrow();
                hook.setAccessible(true);
                hook.invoke(service, hunter, null, null); hook.invoke(service, prey, null, null);
                for (var entry : Map.of(hunterId, "hunter", preyId, "prey").entrySet()) {
                    for (int index = 0; index < 2; index++) {
                        Object component = call(titles.get(entry.getKey()).get(index), "getValue");
                        String key = (String) call(call(component, "getContents"), "getKey");
                        if (!key.equals("bingo_manhunt.start." + entry.getValue() + (index == 0 ? ".title" : ".subtitle")))
                            throw new IllegalStateException("Wrong faction opening text: " + key);
                    }
                }
            }
            System.out.println("MANHUNT_OPENING_TEXT_OK hunter and prey, starting and countdown release");
            System.out.println("MANHUNT_REAL_PRIVACY_OK cards, preview, notifications, history, sounds, eliminated prey");
        } finally { current.set(null, previous); }
    }
    private static void checkCardNames(Object views, Object data, Object hunters, Object prey) throws Exception {
        Object items = uninitialized("me.jfenn.bingo.common.map.MapItemService");
        var itemHooks = Arrays.stream(items.getClass().getDeclaredMethods()).filter(m ->
                m.getName().contains("manhunt$mapTeam") || m.getName().contains("manhunt$mementoTeam")).toList();
        if (itemHooks.size() != 2) throw new IllegalStateException("Missing map name hooks");
        Object original = make("me.jfenn.bingo.impl.TextImpl",
                type("net.minecraft.network.chat.Component").getMethod("literal", String.class).invoke(null, "Original"));
        for (var hook : itemHooks) hook.setAccessible(true);
        for (Object team : List.of(hunters, prey)) {
            String key = team == hunters ? "bingo_manhunt.hunter" : "bingo_manhunt.prey";
            List<Object> names = new ArrayList<>();
            for (boolean compact : List.of(false, true)) names.add(call(views, "getMapName", team, compact));
            for (var hook : itemHooks) names.add(hook.invoke(items, original, team));
            for (Object name : names) if (!key.equals(call(call(call(name, "getValue"), "getContents"), "getKey")))
                throw new IllegalStateException("Unexpected faction title " + name);
        }
        data.getClass().getField("enabled").set(data, false);
        for (var hook : itemHooks) if (hook.invoke(items, original, hunters) != original)
            throw new IllegalStateException("Normal Bingo map title was changed");
        data.getClass().getField("enabled").set(data, true);
        System.out.println("MANHUNT_CARD_NAMES_OK HUD, Y screen, map and memento");
    }
    public record SettingsFixture(Object state, Object options, Object cardService) {}
    // Bingo 2 can recreate goals and win conditions without implementing value equality.
    static String goalValue(Object card) throws Exception {
        return (String) type("dev.yksir.bingomanhunt.ManhuntGoals").getMethod("fromNative", Object.class)
                .invoke(null, call(call(card, "getOptions"), "getGoal"));
    }
    void settings() throws Exception {
        Class<?> runtimeClass = type("dev.yksir.bingomanhunt.ManhuntRuntime");
        Field current = runtimeClass.getDeclaredField("current"); current.setAccessible(true);
        Object previousRuntime = current.get(null);
        Field rulesFile = type("dev.yksir.bingomanhunt.ManhuntRules").getDeclaredField("file"); rulesFile.setAccessible(true);
        Object previousRulesFile = rulesFile.get(null);
        var probeRules = java.nio.file.Files.createTempDirectory("manhunt-rules-probe");
        rulesFile.set(null, probeRules.resolve("rules.json"));
        Class<?> bridge = type("dev.yksir.bingomanhunt.BingoBridge");
        Field checker = bridge.getDeclaredField("checker"); checker.setAccessible(true); Object previousChecker = checker.get(null);
        try {
            Object runtime = uninitialized(runtimeClass.getName()), saved = defaults("dev.yksir.bingomanhunt.ManhuntRuntime$Saved");
            field(runtime, "data", saved); saved.getClass().getField("enabled").set(saved, true); current.set(null, runtime);
            Object serializer = call(type("me.jfenn.bingo.common.state.BingoState").getField("Companion").get(null), "serializer");
            Object json = type("me.jfenn.bingo.common.utils.JsonKt").getMethod("getJson").invoke(null);
            Object state = call(json, "decodeFromString", serializer, "{\"options\":{},\"isLobbyMode\":true}");
            call(state, "setState", type("me.jfenn.bingo.api.state.GameState").getField("PREGAME").get(null));
            Object options = call(state, "getOptions");
            Object companion = type("me.jfenn.bingo.common.card.BingoCard").getField("Companion").get(null);
            Object first = call(companion, "getEMPTY"), second = call(companion, "getEMPTY");
            boolean modern = Arrays.stream(state.getClass().getMethods()).anyMatch(m -> m.getName().equals("upsertCard"));
            if (modern) {
                Map<Object, Object> cards = new LinkedHashMap<>();
                for (Object card : List.of(first, second)) {
                    call(state, "upsertCard", card);
                    cards.put(call(card, "getId"), call(card, "getOptions"));
                }
                call(options, "setCardOptions", cards);
            } else {
                ((List<Object>) call(state, "getCards")).addAll(List.of(first, second));
                call(options, "setCards", new ArrayList<>(List.of(call(first, "getOptions"), call(second, "getOptions"))));
            }
            Object cardService = uninitialized("me.jfenn.bingo.common.card.CardService");
            field(cardService, "state", state);
            field(cardService, "data", defaults("me.jfenn.bingo.common.data.ScopedData"));
            bridge.getMethod("attach", Object.class).invoke(null, new SettingsFixture(state, options, cardService));
            Object component = type("net.minecraft.network.chat.Component").getMethod("literal", String.class).invoke(null, "probe");
            Object literal = make("me.jfenn.bingo.impl.TextImpl", component);
            Object factory = proxy("me.jfenn.bingo.platform.text.ITextFactory", (p, m, a) -> literal);
            Object logger = type("org.slf4j.LoggerFactory").getMethod("getLogger", String.class).invoke(null, "manhunt-settings-probe");
            Object text = make("me.jfenn.bingo.common.text.TextProvider", logger, factory);
            Object service = uninitialized("me.jfenn.bingo.common.options.OptionsService");
            field(service, "state", state); field(service, "options", options); field(service, "text", text);
            if (modern) {
                field(cardService, "eventBus", noop("me.jfenn.bingo.platform.event.IEventBus"));
                field(service, "cardService", cardService);
            }
            field(service, "eventBus", noop("me.jfenn.bingo.platform.event.IEventBus"));
            field(service, "playerManager", proxy("me.jfenn.bingo.platform.IPlayerManager", (p, m, a) -> m.getName().equals("getPlayers") ? List.of() : null));
            Object goal = make("me.jfenn.bingo.api.options.BingoGoal$Lines", 2);
            call(service, "setGoal", first, goal);
            if (modern) first = call(state, "getCard", call(first, "getId"));
            if (!"items:25".equals(goalValue(first))) throw new IllegalStateException("Hunter goal must stay at 25 items");
            if (goalValue(first).equals(goalValue(second))) throw new IllegalStateException("Faction goals were unexpectedly synchronized");
            if (!"lines:1".equals(saved.getClass().getField("preyGoal").get(saved))) throw new IllegalStateException("Prey goal changed unexpectedly");
            call(service, "setTimeLimit", 30);
            if (!java.time.Duration.ofMinutes(30).equals(call(options, "getTimeLimit"))) throw new IllegalStateException("Time limit blocked");
            Object condition = make("me.jfenn.bingo.api.options.BingoWinCondition$Cards", 3);
            call(service, "setWinCondition", condition);
            if (!Integer.valueOf(3).equals(call(call(options, "getWinCondition"), "getCards"))) throw new IllegalStateException("Prey card count blocked");
            Field remembered = saved.getClass().getDeclaredField("rulesOptions"); remembered.setAccessible(true);
            String selectedRules = (String) remembered.get(saved);
            if (selectedRules == null || !java.nio.file.Files.exists(probeRules.resolve("rules.json"))) throw new IllegalStateException("Rules were not saved immediately");
            call(state, "setState", type("me.jfenn.bingo.api.state.GameState").getField("PLAYING").get(null));
            checkRoster(state, saved);
            call(service, "setTimeLimit", 1);
            if (!selectedRules.equals(remembered.get(saved))) throw new IllegalStateException("In-game changes replaced next-round rules");
            call(state, "reset");
            if (!java.time.Duration.ofMinutes(30).equals(call(options, "getTimeLimit")) || !Integer.valueOf(3).equals(call(call(options, "getWinCondition"), "getCards")))
                throw new IllegalStateException("Real reset did not restore remembered lobby rules");
            call(state, "setState", type("me.jfenn.bingo.api.state.GameState").getField("PREGAME").get(null));
            System.out.println("MANHUNT_RULE_MEMORY_OK immediate persistence, gameplay isolation, transformed BingoState.reset");
            Object end = call(options, "getEndGameWhen"), stalemate = call(options, "getStalemateBehavior");
            Object allWin = type("me.jfenn.bingo.api.options.EndWhen$AllWin").getField("INSTANCE").get(null);
            Object otherStalemate = Arrays.stream(type("me.jfenn.bingo.api.options.StalemateBehavior").getEnumConstants()).filter(value -> value != stalemate).findFirst().orElseThrow();
            Object spacing = call(options, "getSpawnDistance");
            call(service, "setEndGameWhen", allWin); call(service, "setStalemateBehavior", otherStalemate); call(service, "setSpawnDistance", 12);
            if (!end.equals(call(options, "getEndGameWhen")) || !stalemate.equals(call(options, "getStalemateBehavior")) || !spacing.equals(call(options, "getSpawnDistance")))
                throw new IllegalStateException("A locked rule was applied");
            saved.getClass().getField("enabled").set(saved, false);
            call(service, "setEndGameWhen", allWin); call(service, "setSpawnDistance", 12);
            if (!allWin.equals(call(options, "getEndGameWhen")) || !Integer.valueOf(12).equals(call(options, "getSpawnDistance"))) throw new IllegalStateException("Normal Bingo settings blocked");
            Object newGoal = make("me.jfenn.bingo.api.options.BingoGoal$Items", 9); call(service, "setGoal", first, newGoal);
            if (modern) first = call(state, "getCard", call(first, "getId"));
            if (!"items:9".equals(goalValue(first))) throw new IllegalStateException("Normal goal was not updated");
            if (goalValue(first).equals(goalValue(second))) throw new IllegalStateException("Normal cards unexpectedly synchronized");
            saved.getClass().getField("enabled").set(saved, true);
            compactMenu();
            Object match = make("dev.yksir.bingomanhunt.core.ManhuntMatch", Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID()));
            call(match, "timeout", false); field(runtime, "match", match);
            Object results = uninitialized("me.jfenn.bingo.common.game.GameOverService");
            Method reasonHook = Arrays.stream(results.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$timeoutHasWinner")).findFirst().orElseThrow(); reasonHook.setAccessible(true);
            Object timer = type("me.jfenn.bingo.common.game.GameEndReason$Timer").getField("INSTANCE").get(null);
            if (!Boolean.FALSE.equals(reasonHook.invoke(results, timer))) throw new IllegalStateException("Hunter timeout treated as forfeit");
            saved.getClass().getField("enabled").set(saved, false);
            if (!Boolean.TRUE.equals(reasonHook.invoke(results, timer))) throw new IllegalStateException("Normal timer result changed");
            System.out.println("MANHUNT_SETTINGS_OK goals, time, faction card counts, locked end/stalemate/spacing, normal settings, timeout result");
        } finally {
            current.set(null, previousRuntime); checker.set(null, previousChecker); rulesFile.set(null, previousRulesFile);
            java.nio.file.Files.deleteIfExists(probeRules.resolve("rules.json")); java.nio.file.Files.delete(probeRules);
        }
    }
    void checkRoster(Object state, Object saved) throws Exception {
        UUID late = UUID.randomUUID(), active = UUID.randomUUID(), dead = UUID.randomUUID();
        field(saved, "participants", new HashSet<>(Set.of(active, dead)));
        field(saved, "participantsGame", call(state, "getGameId")); field(saved, "participantsLocked", true);
        field(saved, "eliminatedPlayers", new HashSet<>(Set.of(dead)));
        Object controller = uninitialized("me.jfenn.bingo.common.spawn.PlayerController");
        Method hook = Arrays.stream(controller.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$preventReentry")).findFirst().orElseThrow(); hook.setAccessible(true);
        Object callback = make("org.spongepowered.asm.mixin.injection.callback.CallbackInfo", "updateGameMode", false);
        for (UUID id : List.of(late, active, dead)) {
            List<Object> modes = new ArrayList<>();
            Object player = proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> {
                if (m.getName().equals("getUuid")) return id;
                if (m.getName().equals("setGameMode")) modes.add(a[0]);
                return primitive(m.getReturnType());
            });
            hook.invoke(controller, player, false, callback);
            if (modes.isEmpty() != id.equals(active)) throw new IllegalStateException("Roster mismatch: " + id);
            String expected = id.equals(dead) ? "SPECTATOR" : "ADVENTURE";
            if (!modes.isEmpty() && !modes.getLast().toString().equals(expected))
                throw new IllegalStateException("Expected " + expected + " for " + id + ", got " + modes);
        }
        field(saved, "participants", new HashSet<>()); field(saved, "eliminatedPlayers", new HashSet<>());
        field(saved, "participantsLocked", false);
        System.out.println("MANHUNT_ROSTER_OK late, eliminated and reconnect identities");
    }
    void compactMenu() throws Exception {
        Object menu = uninitialized("me.jfenn.bingo.common.menu.MenuInstance"); field(menu, "matrix", defaults("org.joml.Matrix4d"));
        Object adapter = uninitialized("me.jfenn.bingo.impl.DisplayEntityImpl");
        // Exercise the exact pinned adapter contract that the old geometry fixture missed.
        Object identity = call(adapter, "getTransformation");
        if ((float) call(identity, "m00") != 1f || (float) call(identity, "m11") != 1f || (float) call(identity, "m22") != 1f)
            throw new IllegalStateException("Unexpected pinned display getter contract");
        Method resize = Arrays.stream(adapter.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$resizeLayout")).findFirst().orElseThrow(); resize.setAccessible(true);
        Object transformation = defaults("org.joml.Matrix4f");
        transformation.getClass().getMethod("scale", float.class, float.class, float.class).invoke(transformation, 2f, 0.43f, 0.05f);
        Object entityType = make("me.jfenn.bingo.platform.EntityType", "BLOCK_DISPLAY");
        Map<String, Object> props = new HashMap<>(); props.put("Type", entityType);
        Object display = proxy("me.jfenn.bingo.platform.IBlockDisplayEntity", (p, m, a) -> {
            if (m.getName().equals("getTransformation")) return call(adapter, "getTransformation");
            // The real adapter's injected setter argument; the NBT sink is recorded without a world.
            if (m.getName().equals("setTransformation")) { props.put("Transformation", resize.invoke(adapter, a[0])); return null; }
            if (m.getName().startsWith("get")) return props.get(m.getName().substring(3));
            if (m.getName().startsWith("set")) props.put(m.getName().substring(3), a[0]);
            return primitive(m.getReturnType());
        });
        boolean[] existing = {false}; int[] created = {0}, spawned = {0};
        field(menu, "entityManager", proxy("me.jfenn.bingo.platform.IEntityManager", (p, m, a) -> switch (m.getName()) {
            case "getEntity" -> existing[0] ? display : null;
            case "createEntity" -> { created[0]++; yield display; }
            case "spawnEntity" -> { spawned[0]++; yield true; }
            default -> primitive(m.getReturnType());
        }));
        field(menu, "world", proxy("me.jfenn.bingo.platform.IServerWorld", (p, m, a) -> m.getName().equals("isChunkLoaded") ? true : primitive(m.getReturnType())));
        field(menu, "instanceTag", "manhunt-layout-probe");
        Object init = proxy("kotlin.jvm.functions.Function1", (p, m, a) -> {
            call(a[0], "setPos", make("org.joml.Vector3d", 2.0, 0.9, 0.05));
            call(a[0], "setTransformation", transformation);
            return type("kotlin.Unit").getField("INSTANCE").get(null);
        });
        Object handle = make("me.jfenn.bingo.common.menu.MenuEntityHandle", UUID.randomUUID(), entityType, init, defaults("me.jfenn.bingo.common.utils.ReturnEventListener"));
        for (int redraw = 0; redraw < 8; redraw++) {
            if (call(menu, "spawn", handle) != display) throw new IllegalStateException("Native menu spawn failed");
            Object pos = props.get("Pos"), scaled = props.get("Transformation");
            double x = pos.getClass().getField("x").getDouble(pos), y = pos.getClass().getField("y").getDouble(pos);
            double scale = type("dev.yksir.bingomanhunt.LobbyLayout").getField("SCALE").getFloat(null);
            if (Math.abs(x - (.5 + 1.5 * scale)) > .00001 || Math.abs(y - (2 - 1.1 * scale)) > .00001
                    || Math.abs((float) call(scaled, "m00") - 2 * scale) > .00001
                    || Math.abs((float) call(scaled, "m11") - .43 * scale) > .00001
                    || Math.abs((float) call(scaled, "m22") - .05 * scale) > .00001)
                throw new IllegalStateException("Menu background lost its native rectangular proportions");
            if (resize.invoke(adapter, transformation) != transformation) throw new IllegalStateException("Menu scaling leaked to other displays");
            existing[0] = true;
        }
        if (created[0] != 1 || spawned[0] != 1 || (float) call(transformation, "m00") != 2f)
            throw new IllegalStateException("Native menu creation/redraw or input matrix changed");
        System.out.println("MANHUNT_LOBBY_LAYOUT_OK native spawn and redraw; real adapter getter, injected setter argument, rectangular geometry, isolated scope");
    }
    void starterGoals() throws Exception {
        Class<?> runtimeType = type("dev.yksir.bingomanhunt.ManhuntRuntime");
        Field current = runtimeType.getDeclaredField("current"); current.setAccessible(true); Object previous = current.get(null);
        try {
            current.set(null, uninitialized(runtimeType.getName()));
            Object service = uninitialized("me.jfenn.bingo.common.card.CardService"), config = defaults("me.jfenn.bingo.common.config.BingoConfig");
            Method hook = Arrays.stream(service.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$keepStartingItemGoals")).findFirst().orElseThrow(); hook.setAccessible(true);
            if (!Boolean.FALSE.equals(hook.invoke(service, config)) || !Boolean.TRUE.equals(call(config, "getExcludeSpawnKitItemsFromCards"))) throw new IllegalStateException("Starting kits removed goals or changed native config");
            Object item = type("net.minecraft.world.item.Items").getField("IRON_PICKAXE").get(null);
            // This probe runs before 26.3's data-pack components are loaded. Bind only this temporary test prototype.
            Object prototype = type("net.minecraft.core.component.DataComponentMap").getMethod("builder").invoke(null);
            call(prototype, "set", type("net.minecraft.core.component.DataComponents").getField("MAX_STACK_SIZE").get(null), 1);
            call(call(item, "builtInRegistryHolder"), "bindComponents", call(prototype, "build"));
            Object stack = make("net.minecraft.world.item.ItemStack", item), normalStack = make("net.minecraft.world.item.ItemStack", item);
            type("dev.yksir.bingomanhunt.ManhuntKeepItems").getMethod("mark", type("net.minecraft.world.item.ItemStack")).invoke(null, stack);
            Object starter = make("me.jfenn.bingo.impl.item.ItemStackImpl", stack), normal = make("me.jfenn.bingo.impl.item.ItemStackImpl", normalStack);
            Object inventory = proxy("me.jfenn.bingo.platform.inventory.IInventory", (p, m, a) -> {
                if (m.getName().equals("iterator")) return List.of(starter, normal).iterator();
                if (m.getName().equals("size") || m.getName().equals("getSize")) return 2;
                return primitive(m.getReturnType());
            });
            Object player = proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> m.getName().equals("getAllInventories") ? List.of(inventory) : primitive(m.getReturnType()));
            Method exclusions = Arrays.stream(type("me.jfenn.bingo.common.card.objective.ItemObjectiveManager").getDeclaredMethods())
                    .filter(m -> m.getName().contains("manhunt$independentStacks")).findFirst().orElseThrow(); exclusions.setAccessible(true);
            Iterator<?> iterator = (Iterator<?>) call(exclusions.invoke(null, player), "iterator");
            List<Object> kept = new ArrayList<>(); iterator.forEachRemaining(kept::add);
            if (!kept.equals(List.of(normal))) throw new IllegalStateException("Starter items changed the goal pool like ordinary earned items");
            System.out.println("MANHUNT_STARTER_GOALS_OK keep native goal pool, ignore only marked stacks in held-item exclusions");
        } finally { current.set(null, previous); }
    }
    void starterAdvancements() throws Exception {
        Object chest = type("net.minecraft.world.item.Items").getField("IRON_CHESTPLATE").get(null);
        Object diamond = type("net.minecraft.world.item.Items").getField("DIAMOND").get(null);
        for (Object item : List.of(chest, diamond)) {
            Object components = type("net.minecraft.core.component.DataComponentMap").getMethod("builder").invoke(null);
            call(components, "set", type("net.minecraft.core.component.DataComponents").getField("MAX_STACK_SIZE").get(null), 64);
            call(call(item, "builtInRegistryHolder"), "bindComponents", call(components, "build"));
        }
        Object starter = make("net.minecraft.world.item.ItemStack", chest), earned = make("net.minecraft.world.item.ItemStack", chest), gem = make("net.minecraft.world.item.ItemStack", diamond);
        type("dev.yksir.bingomanhunt.ManhuntKeepItems").getMethod("mark", type("net.minecraft.world.item.ItemStack")).invoke(null, starter);
        Object inventory = make("net.minecraft.world.entity.player.Inventory", null, defaults("net.minecraft.world.entity.EntityEquipment"));
        call(inventory, "setItem", 38, starter); call(inventory, "setItem", 0, gem);
        String triggerType = (String) type("dev.yksir.bingomanhunt.InventoryTrigger").getField("NAME").get(null);
        String predicatePackage = triggerType.contains(".criterion.") ? "net.minecraft.advancements.criterion." : "net.minecraft.advancements.predicates.";
        List<Object> predicates = new ArrayList<>();
        for (Object item : List.of(chest, diamond)) {
            Object holders = type("net.minecraft.core.HolderSet").getMethod("direct", List.class).invoke(null, List.of(call(item, "builtInRegistryHolder")));
            predicates.add(make(predicatePackage + "ItemPredicate", Optional.of(holders),
                    type(predicatePackage + "MinMaxBounds$Ints").getField("ANY").get(null),
                    type(predicatePackage + "DataComponentMatchers").getField("ANY").get(null)));
        }
        Object slots = type(triggerType + "$TriggerInstance$Slots").getField("ANY").get(null);
        Object single = make(triggerType + "$TriggerInstance", Optional.empty(), slots, List.of(predicates.getFirst()));
        Object multiple = make(triggerType + "$TriggerInstance", Optional.empty(), slots, predicates);
        for (Object changed : List.of(starter, call(starter, "copy")))
            if (!Boolean.FALSE.equals(call(single, "matches", inventory, changed, 0, 0, 0))) throw new IllegalStateException("Starting chestplate awarded the iron-armor inventory criterion");
        if (!Boolean.FALSE.equals(call(multiple, "matches", inventory, gem, 0, 0, 0))) throw new IllegalStateException("Unrelated pickup counted starting armor in a multi-item criterion");
        call(inventory, "setItem", 1, earned);
        if (!Boolean.TRUE.equals(call(single, "matches", inventory, earned, 0, 0, 0)) || !Boolean.TRUE.equals(call(multiple, "matches", inventory, gem, 0, 0, 0)))
            throw new IllegalStateException("Earned ordinary chestplate cannot complete the same advancement");
        Object trigger = defaults(triggerType);
        Method slotReader = Arrays.stream(trigger.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$earnedSlots")).findFirst().orElseThrow(); slotReader.setAccessible(true);
        if (!Boolean.TRUE.equals(call(slotReader.invoke(trigger, inventory, 38), "isEmpty")) || call(inventory, "getItem", 38) != starter)
            throw new IllegalStateException("Starter slot count changed the real inventory");
        System.out.println("MANHUNT_STARTER_ADVANCEMENTS_OK native single/multi-item criteria, unrelated pickup, copied armor, earned replacements, no inventory mutation");
    }
    void cardSelection() throws Exception {
        Object hud = uninitialized("me.jfenn.bingo.client.common.hud.screen.BingoHudScreen");
        Object state = defaults("me.jfenn.bingo.client.common.state.BingoHudState"); field(hud, "state", state);
        Object widget = uninitialized("me.jfenn.bingo.client.common.hud.screen.BingoCardsWidget"); field(hud, "cardsWidget", widget);
        List<Object> cards = new ArrayList<>();
        for (String key : List.of("bingo_red", "bingo_blue")) cards.add(proxy("me.jfenn.bingo.client.common.state.ClientCard", (p, m, a) -> m.getName().startsWith("getTeamKey-") ? key : primitive(m.getReturnType())));
        field(widget, "views", cards);
        Method teamKey = type("me.jfenn.bingo.common.team.BingoTeamKey").getMethod("box-impl", String.class);
        ((Map<Object, Object>) call(state, "getCards")).put(teamKey.invoke(null, "bingo_red"), cards.getFirst());
        ((Map<Object, Object>) call(state, "getCards")).put(teamKey.invoke(null, "bingo_blue"), cards.getLast());
        Method select = Arrays.stream(hud.getClass().getDeclaredMethods()).filter(m -> m.getName().equals("cardsWidget$lambda$1")).findFirst().orElseThrow(); select.setAccessible(true);
        setViewJson("{\"enabled\":true,\"phase\":\"PLAYING\",\"role\":\"hunter\"}");
        for (int index : new int[]{1, 0, 1}) {
            if (!Boolean.TRUE.equals(select.invoke(null, hud, cards.get(index)))) throw new IllegalStateException("Card selection was not handled");
            String key = index == 0 ? "bingo_red" : "bingo_blue";
            if (!key.equals(call(state, "getSelectedTeam")) || !key.equals(call(widget, "getInterpolateKey")) || (float) readField(widget, "targetScrollX") != (float) index || (boolean) readField(hud, "isClosing"))
                throw new IllegalStateException("Selecting a hunter card closed the browser or failed to focus");
        }
        Method order = Arrays.stream(widget.getClass().getDeclaredMethods())
                .filter(m -> m.getName().contains("manhunt$selectedInFront")
                        && Arrays.equals(m.getParameterTypes(), new Class<?>[]{Iterable.class, Comparator.class}))
                .findFirst().orElseThrow();
        order.setAccessible(true);
        List<Object> overlapping = List.of(make("kotlin.collections.IndexedValue", 1, cards.getLast()), make("kotlin.collections.IndexedValue", 0, cards.getFirst()));
        List<?> foreground = (List<?>) order.invoke(widget, overlapping, (Comparator<Object>) (a, b) -> 0);
        if (foreground.size() != 2 || call(foreground.getLast(), "getValue") != cards.getLast()) throw new IllegalStateException("Selected card was still covered by another card");
        Object controller = uninitialized("me.jfenn.bingo.client.common.hud.BingoHudController");
        field(controller, "state", state); field(controller, "config", defaults("me.jfenn.bingo.common.config.BingoConfig"));
        if (call(controller, "getSelectedCard") != cards.getLast()) throw new IllegalStateException("HUD lost the selected card");
        Object pos = call(controller, "getCardPos");
        if (((Number) call(pos, "getFirst")).floatValue() < 0 || ((Number) call(pos, "getSecond")).floatValue() < 0) throw new IllegalStateException("Invalid top-left HUD position");
        setViewJson("{\"enabled\":false,\"phase\":\"PLAYING\",\"role\":\"player\"}");
        if (Boolean.TRUE.equals(type("dev.yksir.bingomanhunt.client.ManhuntCardSelection").getMethod("select", Object.class, Object.class).invoke(null, hud, cards.getFirst()))) throw new IllegalStateException("Ordinary card browser was changed");
        System.out.println("MANHUNT_CARD_SELECTION_OK actual selection callback stays open, chosen card focused and retained by native HUD, ordinary mode unchanged");
    }
    static Object readField(Object target, String name) throws Exception {
        for (Class<?> owner = target.getClass(); owner != null; owner = owner.getSuperclass()) {
            try { Field field = owner.getDeclaredField(name); field.setAccessible(true); return field.get(target); }
            catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
    }
    static void setView(long seconds) throws Exception {
        String json = "{\"enabled\":true,\"phase\":\"PLAYING\",\"seals\":[" + seconds + ",0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]}";
        setViewJson(json);
    }
    static void setViewJson(String json) throws Exception {
        Object gson = defaults("com.google.gson.Gson");
        Object view = type("com.google.gson.Gson").getMethod("fromJson", String.class, Class.class).invoke(gson, json, type("dev.yksir.bingomanhunt.ManhuntRuntime$View"));
        type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, view);
    }
    void nativeActions() throws Exception {
        Object hud = uninitialized("me.jfenn.bingo.client.common.hud.screen.BingoHudScreen");
        List<Object> children = new ArrayList<>();
        Object helper = proxy("me.jfenn.bingo.client.platform.screen.IMutableScreenHelper", (p, m, a) -> {
            if (m.getName().equals("addButton")) children.add(a[0]);
            if (m.getName().equals("clearChildren")) children.clear();
            if (m.getName().equals("getWidth")) return 480;
            if (m.getName().equals("getHeight")) return 300;
            return primitive(m.getReturnType());
        });
        field(hud, "helper", helper); field(hud, "buttonFactory", defaults("me.jfenn.bingo.client.impl.screen.button.ButtonFactory"));
        field(hud, "sidebarX", 300); field(hud, "sidebarWidth", 180); field(hud, "lastButtonY", 268);
        Field messages = hud.getClass().getDeclaredField("messagesWidget"); messages.setAccessible(true);
        Object history = uninitialized("me.jfenn.bingo.client.common.hud.screen.MessageHistoryWidget"); messages.set(hud, history);
        Method install = Arrays.stream(hud.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$installActions")).findFirst().orElseThrow(); install.setAccessible(true);
        Object callback = make("org.spongepowered.asm.mixin.injection.callback.CallbackInfo", "init", false);
        for (boolean hunter : List.of(false, true)) {
            for (int cooldown : new int[]{0, 300, 299, 1, 0, 300}) {
                setViewJson("{\"enabled\":" + hunter + ",\"phase\":\"PLAYING\",\"role\":\"" + (hunter ? "hunter" : "player") + "\",\"teamTeleport\":true,\"teamTeleportCooldownSeconds\":" + cooldown + ",\"teammates\":[{\"id\":\"test\",\"name\":\"Alex\",\"online\":true}],\"chestAvailable\":true}");
                call(helper, "clearChildren"); install.invoke(hud, callback);
                if (children.size() != 2) throw new IllegalStateException("HUD update removed or duplicated native action buttons");
                Object tpButton = call(children.getFirst(), "getButton"), chestButton = call(children.get(1), "getButton");
                if (tpButton.getClass().getField("active").getBoolean(tpButton) != (cooldown == 0)
                        || !chestButton.getClass().getField("active").getBoolean(chestButton))
                    throw new IllegalStateException("Shared TP cooldown did not disable only the TP button: " + cooldown);
                int visible = 0;
                for (Object button : children) {
                    Object widget = call(button, "getButton");
                    if (!(boolean) readField(widget, "visible")) continue;
                    visible++;
                    Object pos = call(button, "getPosition"), size = call(button, "getSize");
                    int x = pos.getClass().getField("x").getInt(pos), y = pos.getClass().getField("y").getInt(pos);
                    if (x != 312 || y < 200 || y >= 268 || size.getClass().getField("x").getInt(size) != 156) throw new IllegalStateException("Actions are outside native sidebar layout");
                }
                if (visible != 2 || !Integer.valueOf(210).equals(call(history, "getHeight"))) throw new IllegalStateException("Action visibility or history reservation is wrong");
            }
        }
        System.out.println("MANHUNT_NATIVE_ACTIONS_OK both modes, repeated rebuilds, shared TP cooldown disable/restore, sidebar layout");
    }
    public record RenderStateHolder(Object state) {}
    void render() throws Exception {
        Object state = defaults("me.jfenn.bingo.client.common.state.BingoHudState");
        Object config = defaults("me.jfenn.bingo.common.config.BingoConfig");
        Object tileRenderer = make("me.jfenn.bingo.client.common.hud.card.CardTileRenderer", state);
        Object buffer = make("me.jfenn.bingo.client.common.hud.card.ClientCardBufferRenderer", state, config, tileRenderer);
        Object value = type("net.minecraft.network.chat.Component").getMethod("literal", String.class).invoke(null, "Task");
        Object task = make("me.jfenn.bingo.impl.TextImpl", value);
        Object textFactory = proxy("me.jfenn.bingo.platform.text.ITextFactory", (p, m, a) -> task);
        Object logger = type("org.slf4j.LoggerFactory").getMethod("getLogger", String.class).invoke(null, "manhunt-render-probe");
        Object text = make("me.jfenn.bingo.common.text.TextProvider", logger, textFactory);
        Object renderer = make("me.jfenn.bingo.client.common.hud.card.ClientCardRenderer", text, state, tileRenderer, buffer,
                noop("me.jfenn.bingo.client.platform.renderer.IDrawServiceFactory"));
        // A previously completed green tile must still render as sealed, then return to completion on expiry.
        Object image = make("me.jfenn.bingo.common.map.CardTileImage", null, null, null,
                type("me.jfenn.bingo.common.card.objective.display.ItemStyle").getField("NORMAL").get(null),
                type("me.jfenn.bingo.common.card.objective.display.Decoration").getField("NONE").get(null), null, true);
        Object none = type("me.jfenn.bingo.common.map.CardTileAction$None").getField("INSTANCE").get(null);
        Object tile = make("me.jfenn.bingo.common.map.CardTile", "probe", image, List.of(), none, null, task, List.of(), false, false, false, false, 0f, List.of());
        Object colors = defaults("me.jfenn.bingo.client.common.hud.BingoCardColors$TeamColors");
        Object display = defaults("me.jfenn.bingo.common.map.CardDisplay");
        Object matrix = noop("me.jfenn.bingo.client.platform.renderer.IMatrixStack");
        List<List<?>> tooltips = new ArrayList<>(); List<Integer> fills = new ArrayList<>(); List<Object> drawnText = new ArrayList<>();
        Object service = proxy("me.jfenn.bingo.client.platform.renderer.IDrawService", (p, m, a) -> switch (m.getName()) {
            case "getMatrices" -> matrix;
            case "drawTooltip" -> { tooltips.add(List.copyOf((List<?>) a[0])); yield null; }
            case "fill" -> { fills.add((Integer) a[4]); yield null; }
            case "drawText" -> { drawnText.add(a[0]); yield primitive(m.getReturnType()); }
            default -> primitive(m.getReturnType());
        });
        for (boolean gui : List.of(false, true)) {
            Object card = proxy("me.jfenn.bingo.client.common.state.ClientCard", (p, m, a) -> {
                if (m.getName().startsWith("getTeamKey-")) return "bingo_blue";
                return switch (m.getName()) {
                    case "getTiles" -> List.of(tile);
                    case "getColors" -> colors;
                    case "getDisplay" -> display;
                    case "getShuffledAt" -> Instant.EPOCH;
                    case "getShufflePositions" -> List.of(0);
                    case "isGui" -> gui;
                    default -> primitive(m.getReturnType());
                };
            });
            setView(120); fills.clear(); tooltips.clear();
            call(buffer, "drawCard", service, card);
            if (!fills.contains(0xffdc143c)) throw new IllegalStateException("Missing sealed background gui=" + gui);
            call(renderer, "drawTooltip", service, card, tile, 10, 10, 0);
            if (tooltips.getLast().size() != 2) throw new IllegalStateException("Missing live seal tooltip");
            if (((List<?>) call(tile, "getClientTooltip")).size() != 1) throw new IllegalStateException("Seal polluted upstream tooltip cache");
            setView(0); tooltips.clear(); fills.clear();
            call(buffer, "drawCard", service, card);
            call(renderer, "drawTooltip", service, card, tile, 10, 10, 0);
            if (fills.contains(0xffdc143c) || tooltips.getLast().size() != 1) throw new IllegalStateException("Seal did not expire");
            if (gui) {
                Object gson = defaults("com.google.gson.Gson");
                String progress = "{\"enabled\":true,\"phase\":\"PLAYING\",\"role\":\"hunter\",\"preyCompletedCount\":7,\"preyLineCount\":1}";
                Object view = type("com.google.gson.Gson").getMethod("fromJson", String.class, Class.class).invoke(gson, progress, type("dev.yksir.bingomanhunt.ManhuntRuntime$View"));
                type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, view);
                field(display, "teamName", task);
                ((Map<Object, Object>) call(state, "getCards")).put("bingo_blue", card);
                type("dev.yksir.bingomanhunt.client.ManhuntCards").getMethod("refresh", Object.class).invoke(null, new RenderStateHolder(state));
                drawnText.clear(); tooltips.clear();
                call(buffer, "drawCard", service, card); call(renderer, "drawTooltip", service, card, tile, 10, 10, 0);
                boolean header = false;
                for (Object drawn : drawnText) {
                    Object content = call(call(drawn, "getValue"), "getContents");
                    if (content.getClass().getSimpleName().contains("Translatable") && "bingo_manhunt.prey_progress_short".equals(call(content, "getKey"))) header = true;
                }
                if (!header || tooltips.getLast().size() != 2) throw new IllegalStateException("Missing prey completion/line counters in Y view");
                ((Map<?, ?>) call(state, "getCards")).clear();
                System.out.println("MANHUNT_PREY_VIEW_OK Y completion and lines");
            }
            System.out.println("MANHUNT_REAL_RENDER_OK gui=" + gui);
        }
        type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, null);
    }
    void iconFont() throws Exception {
        Object glyph = type("dev.yksir.bingomanhunt.ManhuntUiText").getMethod("dizzyGlyph").invoke(null);
        Object codec = type("net.minecraft.network.chat.ComponentSerialization").getField("CODEC").get(null);
        Object ops = type("com.mojang.serialization.JsonOps").getField("INSTANCE").get(null);
        Object encoded = call(call(codec, "encodeStart", ops, glyph), "getOrThrow");
        Object decoded = call(call(codec, "parse", ops, encoded), "getOrThrow");
        Object font = call(call(decoded, "getStyle"), "getFont");
        if (!font.equals(call(call(glyph, "getStyle"), "getFont"))) throw new IllegalStateException("Icon font lost in packet serialization");
        Object nativeText = type("dev.yksir.bingomanhunt.NativeLobbyUi").getMethod("text", type("net.minecraft.network.chat.Component")).invoke(null, glyph);
        if (!font.equals(call(call(call(nativeText, "getValue"), "getStyle"), "getFont"))) throw new IllegalStateException("Icon font lost in native display text");
        Object source = proxy("net.minecraft.server.packs.PackResources", (p, m, args) -> m.getName().equals("packId") ? "manhunt-probe" : null);
        Object stream = proxy("net.minecraft.server.packs.resources.IoSupplier", (p, m, args) -> loader.getResourceAsStream("assets/bingo_manhunt/font/icons.json"));
        Object resource = make("net.minecraft.server.packs.resources.Resource", source, stream);
        Method loadStack = type("net.minecraft.client.gui.font.FontManager").getDeclaredMethod("loadResourceStack", List.class, type("net.minecraft.resources.Identifier"));
        loadStack.setAccessible(true);
        List<?> builders = (List<?>) loadStack.invoke(null, List.of(resource), call(font, "id"));
        if (builders.size() != 2) throw new IllegalStateException("Minecraft rejected the complete font definition: " + builders);
        Object resources = proxy("net.minecraft.server.packs.resources.ResourceManager", (p, m, args) -> {
            if (m.getName().equals("open")) {
                var input = loader.getResourceAsStream("assets/" + args[0].toString().replace(':', '/'));
                if (input == null) throw new java.io.FileNotFoundException(args[0].toString());
                return input;
            }
            return null;
        });
        boolean found = false;
        for (Object builder : builders) {
            Object definition = call(call(builder, "getSecond"), "definition");
            if (!call(call(definition, "type"), "getSerializedName").equals("bitmap")) continue;
            Object provider = call(definition, "load", resources);
            if (call(provider, "getGlyph", "𖦹".codePointAt(0)) == null) throw new IllegalStateException("Bitmap has no spiral glyph");
            call(provider, "close"); found = true;
        }
        if (!found) throw new IllegalStateException("No bitmap provider in loaded font");
        System.out.println("MANHUNT_ICON_FONT_OK packet, native display, full FontManager definition, actual bitmap glyph");
    }
    void voicePlugin() throws Exception {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) return;
        List<?> plugins = FabricLoader.getInstance().getEntrypoints("voicechat", type("de.maxhenkel.voicechat.api.VoicechatPlugin"));
        if (plugins.stream().noneMatch(p -> p.getClass().getName().equals("me.jfenn.bingo.integrations.voice.SimpleVoiceEntrypoint"))
                || plugins.stream().anyMatch(p -> p.getClass().getName().startsWith("dev.yksir.bingomanhunt.")))
            throw new IllegalStateException("Expected only Bingo to manage voice groups");
        System.out.println("MANHUNT_VOICECHAT_PLUGIN_OK upstream Bingo manages voice groups");
    }
    // A bare Brigadier dispatcher misses the checks Minecraft applies during world creation.
    static void commands() throws Exception {
        Class<?> commands = type("net.minecraft.commands.Commands");
        Class<?> selection = type("net.minecraft.commands.Commands$CommandSelection");
        String mode = FabricLoader.getInstance().getEnvironmentType().name().equals("CLIENT") ? "INTEGRATED" : "DEDICATED";
        Object report;
        Class<?> context = type("net.minecraft.commands.CommandBuildContext");
        if (Arrays.stream(commands.getMethods()).anyMatch(m -> m.getName().equals("createVanilla"))) {
            Object tree = commands.getMethod("createVanilla", selection, context)
                    .invoke(null, selection.getField(mode).get(null), commands.getMethod("createValidationContext").invoke(null));
            report = call(call(tree, "suggestionBox"), "dumpReport");
        } else {
            // 26.1–26.3 register Fabric commands in the constructor and serialize the dispatcher directly.
            Class<?> registries = type("net.minecraft.data.registries.VanillaRegistries");
            Object lookup = Arrays.stream(registries.getMethods())
                    .filter(m -> m.getName().equals("createWorldLookup") || m.getName().equals("createLookup"))
                    .findFirst().orElseThrow().invoke(null);
            Object validation = commands.getMethod("createValidationContext", type("net.minecraft.core.HolderLookup$Provider"))
                    .invoke(null, lookup);
            Object tree = commands.getConstructor(selection, context).newInstance(selection.getField(mode).get(null), validation);
            Object dispatcher = call(tree, "getDispatcher");
            report = type("net.minecraft.commands.synchronization.ArgumentUtils")
                    .getMethod("serializeNodeToJson", type("com.mojang.brigadier.CommandDispatcher"), type("com.mojang.brigadier.tree.CommandNode"))
                    .invoke(null, dispatcher, call(dispatcher, "getRoot"));
        }
        var paths = new ArrayList<>(List.of("manhunt lobby", "manhunt join hunter", "manhunt difficulty prey impossible"));
        paths.addAll(List.of("manhunt test status", "manhunt test panel options",
                "manhunt test mode hidden on", "manhunt test seal full"));
        if (FabricLoader.getInstance().isModLoaded("bingo_spectator"))
            paths.addAll(List.of("bingospectator mode", "bingospectator watch player"));
        for (String path : paths) {
            Object node = report;
            for (String part : path.split(" ")) {
                Object children = call(node, "getAsJsonObject", "children");
                if (children == null || (node = call(children, "getAsJsonObject", part)) == null)
                    throw new AssertionError("Missing command /" + path + " at " + part + " in " + mode);
            }
        }
        System.out.println("MANHUNT_COMMANDS_OK " + mode + " " + paths);
    }
    static Map<String, Object> configOptions(Object category, String... expectedGroups) throws Exception {
        var options = new HashMap<String, Object>();
        var groups = new ArrayList<String>();
        for (Object group : (List<?>) call(category, "groups")) {
            // Tier and starting-item lists are independent groups. Only inspect the faction controls.
            if (group != null && type("dev.isxander.yacl3.api.ListOption").isInstance(group)) continue;
            var entries = (List<?>) call(group, "options");
            if (entries.isEmpty()) continue;
            groups.add((String) call(call(call(group, "name"), "getContents"), "getKey"));
            for (Object option : entries) {
                Object contents = call(call(option, "name"), "getContents");
                if (!contents.getClass().getName().endsWith("TranslatableContents")) continue;
                String key = ((String) call(contents, "getKey")).replace("bingo_manhunt.", "");
                if (options.put(key, option) != null) throw new AssertionError("Duplicate config option " + key);
            }
        }
        if (!groups.equals(Arrays.stream(expectedGroups).map(s -> "bingo_manhunt." + s).toList()))
            throw new AssertionError("Unexpected config groups " + groups);
        return options;
    }
    static void configValue(Map<String, Object> options, String name, Object expected) throws Exception {
        Object option = options.get(name);
        if (expected == null ? option != null : option == null || !expected.equals(call(option, "pendingValue")))
            throw new AssertionError("Expected " + name + " = " + expected + " in " + options.keySet());
    }
    static void configDefault(Map<String, Object> options, String name, int expected) throws Exception {
        Object option = options.get(name);
        if (option == null || !Integer.valueOf(expected).equals(call(call(option, "binding"), "defaultValue")))
            throw new AssertionError("Expected " + name + " to reset to " + expected);
    }
    static void configPages() throws Exception {
        Class<?> config = type("dev.yksir.bingomanhunt.client.ManhuntYaclConfig");
        Method category = config.getMethod("category"), role = config.getMethod("roleCategory", String.class);
        setViewJson("null");
        var defaults = configOptions(category.invoke(null), "defaults");
        configDefault(defaults, "offline_death_minutes", 15);
        configDefault(defaults, "full_seal_seconds", 600);
        setViewJson("{\"enabled\":false,\"teamChestSize\":18,\"offlineDeathMinutes\":5}");
        var ordinary = configOptions(category.invoke(null), "current_world");
        configValue(ordinary, "team_chest_size", null);
        configValue(ordinary, "offline_death_minutes", 5);
        configDefault(ordinary, "offline_death_minutes", 15);
        configValue(ordinary, "full_seal_seconds", null);
        for (String name : List.of("team_tp", "team_chest")) {
            if (!Boolean.FALSE.equals(call(call(ordinary.get(name), "binding"), "defaultValue")))
                throw new AssertionError("Team feature reset must default off: " + name);
        }
        // Reopen with the same saved values, first overridden, then available again.
        String rules = """
                {"enabled":true,"lobby":true,"mayConfigure":true,"preyGoal":"lines:1",
                 "hunterDifficulty":"easy","preyDifficulty":"easy","hunterCounts":[0,0,0,0,0],"preyCounts":[0,0,0,0,0],
                 "hunterItems":[],"preyItems":[],"preyCards":1,"hunterDimension":"minecraft:the_nether",
                 "preyDimension":"minecraft:overworld","hunterRespawnNearPrey":true,
                 "teamChestSize":18,"sealSeconds":135,"fullSealSeconds":421,"shuffleMinutes":25,"offlineDeathMinutes":7,"compassSlot":9,
                 "hardcore":%b,"spawnRange":"%s","teamChest":%b,"dizzy":%b,"sealSingle":%b,"sealLines":%b}
                """;
        for (int scenario = 0; scenario < 3; scenario++) {
            boolean hidden = scenario == 0;
            setViewJson(rules.formatted(hidden, hidden ? "same" : "200_400", !hidden, !hidden, scenario == 1, scenario == 2));
            var world = configOptions(category.invoke(null), "current_world", "hunt_rules");
            configValue(world, "team_chest_size", hidden ? null : 18);
            configValue(world, "shuffle_interval", hidden ? null : 25);
            configValue(world, "seal_seconds", hidden ? null : 135);
            if (!hidden) configDefault(world, "seal_seconds", 600);
            configValue(world, "full_seal_seconds", 421);
            configDefault(world, "full_seal_seconds", 600);
            configValue(world, "offline_death_minutes", 7);
            configDefault(world, "offline_death_minutes", 15);
            var hunters = configOptions(role.invoke(null, "hunter"), "hunter_config");
            var prey = configOptions(role.invoke(null, "prey"), "prey_config");
            configValue(hunters, "hunter_near_respawn", hidden ? null : true);
            configValue(hunters, "spawn_dimension", hidden ? null : "minecraft:the_nether");
            configValue(prey, "spawn_dimension", "minecraft:overworld");
        }
        System.out.println("MANHUNT_YACL_CONFIG_OK defaults, current world, optional rules, faction overrides and restored values");
    }
    public void onInitialize() {
        try {
            loader = getClass().getClassLoader();
            if (FabricLoader.getInstance().isModLoaded("bingo_spectator")) {
                Class<?> respawn = type("dev.yksir.bingomanhunt.ManhuntRespawn");
                if (Arrays.stream(respawn.getDeclaredMethods()).noneMatch(m -> m.getName().contains("bingospectator$observeInstead")))
                    throw new IllegalStateException("Bingo Spectator did not apply its optional waiting-room hook");
                var settings = type("dev.yksir.bingomanhunt.LobbyFeatures").getDeclaredMethod("observerSettings");
                settings.setAccessible(true);
                if (!(settings.invoke(null) instanceof java.util.function.Consumer<?>))
                    throw new IllegalStateException("Missing observer settings entrypoint in the combined pack");
                System.out.println("MANHUNT_SPECTATOR_ADAPTER_OK lobby settings and waiting-room hook");
            }
            for (String name : List.of("me.jfenn.bingo.common.scoring.ScoredItemCheck", "me.jfenn.bingo.common.state.BingoState", "net.minecraft.server.network.ServerGamePacketListenerImpl", "net.minecraft.server.level.ServerPlayer", "me.jfenn.bingo.common.menu.MenuPageKt", "me.jfenn.bingo.common.menu.TeamsKt", "me.jfenn.bingo.common.menu.CardDifficultyKt",

                    "me.jfenn.bingo.common.game.GameService", "me.jfenn.bingo.common.timer.CountdownService",
                    "me.jfenn.bingo.common.options.OptionsService", "me.jfenn.bingo.common.game.GameOverService",
                    "me.jfenn.bingo.common.menu.GoalKt", "me.jfenn.bingo.common.menu.TimerKt", "me.jfenn.bingo.common.menu.SpawnDistanceKt", "me.jfenn.bingo.common.menu.SpawnDimensionKt",
                    "me.jfenn.bingo.common.menu.ButtonKt", "me.jfenn.bingo.common.menu.FeaturesKt", "me.jfenn.bingo.common.menu.GameModesKt",
                    "me.jfenn.bingo.common.map.CardViewService", "me.jfenn.bingo.common.scoring.GameMessageService",
                    "me.jfenn.bingo.common.scoring.ScoreUpdateService", "me.jfenn.bingo.common.scoreboard.ScoreboardController",
                    "me.jfenn.bingo.common.spawn.SpawnService", "me.jfenn.bingo.common.spawn.SpawnPreloadingController", "me.jfenn.bingo.common.spawn.SpawnKitService", "me.jfenn.bingo.common.spawn.PlayerController", "me.jfenn.bingo.common.menu.MenuInstance", "me.jfenn.bingo.impl.DisplayEntityImpl", "me.jfenn.bingo.common.card.objective.ItemObjectiveManager", "me.jfenn.coordshud.common.hud.HudController")) {
                // Ultimate 26.1.2 only ships Coords HUD on the server. Its mixin is optional.
                if (name.equals("me.jfenn.coordshud.common.hud.HudController") && !FabricLoader.getInstance().isModLoaded("coords-hud")) continue;
                Class.forName(name, false, loader); System.out.println("MANHUNT_TARGET_OK " + name);
            }
            commands(); voicePlugin(); privacy(); settings(); starterGoals(); starterAdvancements();
            if (FabricLoader.getInstance().getEnvironmentType().name().equals("CLIENT")) {
                iconFont();
                configPages();
                nativeActions(); cardSelection(); render(); System.out.println("MANHUNT_RENDER_PROBE_COMPLETE");
            } else System.out.println("MANHUNT_SERVER_PROBE_COMPLETE");
            // End the temporary test process before Minecraft opens a window or starts a world.
            if ("1".equals(System.getenv("MANHUNT_PROBE_ONLY"))) System.exit(0);
        } catch (Throwable error) { throw new RuntimeException("Manhunt render probe failed", error); }
    }
}
