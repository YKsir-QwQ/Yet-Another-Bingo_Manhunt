import java.lang.reflect.*;
import java.time.Instant;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Run only in a temporary Fabric probe mod. All drawing is recorded; no graphics context is required. */
public final class ManhuntRenderProbe implements ModInitializer {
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
    public record SettingsFixture(Object state, Object options) {}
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
            ((List<Object>) call(state, "getCards")).addAll(List.of(first, second));
            call(options, "setCards", new ArrayList<>(List.of(call(first, "getOptions"), call(second, "getOptions"))));
            bridge.getMethod("attach", Object.class).invoke(null, new SettingsFixture(state, options));
            Object component = type("net.minecraft.network.chat.Component").getMethod("literal", String.class).invoke(null, "probe");
            Object literal = make("me.jfenn.bingo.impl.TextImpl", component);
            Object factory = proxy("me.jfenn.bingo.platform.text.ITextFactory", (p, m, a) -> literal);
            Object logger = type("org.slf4j.LoggerFactory").getMethod("getLogger", String.class).invoke(null, "manhunt-settings-probe");
            Object text = make("me.jfenn.bingo.common.text.TextProvider", logger, factory);
            Object service = uninitialized("me.jfenn.bingo.common.options.OptionsService");
            field(service, "state", state); field(service, "options", options); field(service, "text", text);
            field(service, "eventBus", noop("me.jfenn.bingo.platform.event.IEventBus"));
            field(service, "playerManager", proxy("me.jfenn.bingo.platform.IPlayerManager", (p, m, a) -> m.getName().equals("getPlayers") ? List.of() : null));
            Object goal = make("me.jfenn.bingo.api.options.BingoGoal$Lines", 2);
            call(service, "setGoal", first, goal);
            if (call(call(first, "getOptions"), "getGoal").equals(call(call(second, "getOptions"), "getGoal"))) throw new IllegalStateException("Faction goals were unexpectedly synchronized");
            if (!"lines:2".equals(saved.getClass().getField("hunterGoal").get(saved)) || !"lines:1".equals(saved.getClass().getField("preyGoal").get(saved))) throw new IllegalStateException("Independent goals were not remembered");
            call(service, "setTimeLimit", 30);
            if (!java.time.Duration.ofMinutes(30).equals(call(options, "getTimeLimit"))) throw new IllegalStateException("Time limit blocked");
            Object condition = make("me.jfenn.bingo.api.options.BingoWinCondition$Cards", 3);
            call(service, "setWinCondition", condition);
            if (!condition.equals(call(options, "getWinCondition"))) throw new IllegalStateException("More win condition blocked");
            Field remembered = saved.getClass().getDeclaredField("rulesOptions"); remembered.setAccessible(true);
            String selectedRules = (String) remembered.get(saved);
            if (selectedRules == null || !java.nio.file.Files.exists(probeRules.resolve("rules.json"))) throw new IllegalStateException("Rules were not saved immediately");
            call(state, "setState", type("me.jfenn.bingo.api.state.GameState").getField("PLAYING").get(null));
            spectatorModes(state, runtime, saved);
            call(service, "setTimeLimit", 1);
            if (!selectedRules.equals(remembered.get(saved))) throw new IllegalStateException("In-game changes replaced next-round rules");
            call(state, "reset");
            if (!java.time.Duration.ofMinutes(30).equals(call(options, "getTimeLimit")) || !condition.equals(call(options, "getWinCondition")))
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
            if (call(call(first, "getOptions"), "getGoal").equals(call(call(second, "getOptions"), "getGoal"))) throw new IllegalStateException("Normal cards unexpectedly synchronized");
            saved.getClass().getField("enabled").set(saved, true);
            Object match = make("dev.yksir.bingomanhunt.core.ManhuntMatch", Set.of(UUID.randomUUID()), Set.of(UUID.randomUUID()));
            call(match, "timeout", false); field(runtime, "match", match);
            Object results = uninitialized("me.jfenn.bingo.common.game.GameOverService");
            Method reasonHook = Arrays.stream(results.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$timeoutHasWinner")).findFirst().orElseThrow(); reasonHook.setAccessible(true);
            Object timer = type("me.jfenn.bingo.common.game.GameEndReason$Timer").getField("INSTANCE").get(null);
            if (!Boolean.FALSE.equals(reasonHook.invoke(results, timer))) throw new IllegalStateException("Hunter timeout treated as forfeit");
            saved.getClass().getField("enabled").set(saved, false);
            if (!Boolean.TRUE.equals(reasonHook.invoke(results, timer))) throw new IllegalStateException("Normal timer result changed");
            System.out.println("MANHUNT_SETTINGS_OK goals, time, More, locked end/stalemate/spacing, normal settings, timeout result");
        } finally {
            current.set(null, previousRuntime); checker.set(null, previousChecker); rulesFile.set(null, previousRulesFile);
            java.nio.file.Files.deleteIfExists(probeRules.resolve("rules.json")); java.nio.file.Files.delete(probeRules);
        }
    }
    void spectatorModes(Object state, Object runtime, Object saved) throws Exception {
        UUID chosen = UUID.randomUUID(), late = UUID.randomUUID(), active = UUID.randomUUID(), dead = UUID.randomUUID();
        Set<UUID> selected = (Set<UUID>) call(state, "getPlayersSpectatingIds"); selected.add(chosen);
        field(saved, "participants", new HashSet<>(Set.of(active, dead)));
        field(saved, "participantsGame", call(state, "getGameId")); field(saved, "participantsLocked", true);
        field(saved, "eliminatedPlayers", new HashSet<>(Set.of(dead)));
        Object controller = uninitialized("me.jfenn.bingo.common.spawn.PlayerController");
        Method hook = Arrays.stream(controller.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$keepSpectator")).findFirst().orElseThrow(); hook.setAccessible(true);
        Object callback = make("org.spongepowered.asm.mixin.injection.callback.CallbackInfo", "updateGameMode", false);
        for (UUID id : List.of(chosen, late, active, dead)) {
            List<Object> modes = new ArrayList<>();
            Object player = proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> {
                if (m.getName().equals("getUuid")) return id;
                if (m.getName().equals("setGameMode")) modes.add(a[0]);
                return primitive(m.getReturnType());
            });
            hook.invoke(controller, player, false, callback);
            if (modes.isEmpty() != id.equals(active)) throw new IllegalStateException("Spectator identity race: " + id);
            if (!modes.isEmpty() && !modes.getFirst().toString().equals("SPECTATOR")) throw new IllegalStateException("Non-native spectator mode");
        }
        if (saved.getClass().getField("attachSpectating").getBoolean(saved)) throw new IllegalStateException("Camera attachment must default off");
        selected.remove(chosen); field(saved, "participants", new HashSet<>()); field(saved, "eliminatedPlayers", new HashSet<>());
        field(saved, "participantsLocked", false);
        System.out.println("MANHUNT_SPECTATOR_MODE_OK selected, late, eliminated and reconnect identities; attachment defaults off");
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
            if (Math.abs(x - 1.76) > .00001 || Math.abs(y - 1.076) > .00001
                    || Math.abs((float) call(scaled, "m00") - 1.68) > .00001
                    || Math.abs((float) call(scaled, "m11") - 0.3612) > .00001
                    || Math.abs((float) call(scaled, "m22") - 0.042) > .00001)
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
        List<Object> predicates = new ArrayList<>();
        for (Object item : List.of(chest, diamond)) {
            Object holders = type("net.minecraft.core.HolderSet").getMethod("direct", List.class).invoke(null, List.of(call(item, "builtInRegistryHolder")));
            predicates.add(make("net.minecraft.advancements.predicates.ItemPredicate", Optional.of(holders),
                    type("net.minecraft.advancements.predicates.MinMaxBounds$Ints").getField("ANY").get(null),
                    type("net.minecraft.advancements.predicates.DataComponentMatchers").getField("ANY").get(null)));
        }
        Object slots = type("net.minecraft.advancements.triggers.InventoryChangeTrigger$TriggerInstance$Slots").getField("ANY").get(null);
        Object single = make("net.minecraft.advancements.triggers.InventoryChangeTrigger$TriggerInstance", Optional.empty(), slots, List.of(predicates.getFirst()));
        Object multiple = make("net.minecraft.advancements.triggers.InventoryChangeTrigger$TriggerInstance", Optional.empty(), slots, predicates);
        for (Object changed : List.of(starter, call(starter, "copy")))
            if (!Boolean.FALSE.equals(call(single, "matches", inventory, changed, 0, 0, 0))) throw new IllegalStateException("Starting chestplate awarded the iron-armor inventory criterion");
        if (!Boolean.FALSE.equals(call(multiple, "matches", inventory, gem, 0, 0, 0))) throw new IllegalStateException("Unrelated pickup counted starting armor in a multi-item criterion");
        call(inventory, "setItem", 1, earned);
        if (!Boolean.TRUE.equals(call(single, "matches", inventory, earned, 0, 0, 0)) || !Boolean.TRUE.equals(call(multiple, "matches", inventory, gem, 0, 0, 0)))
            throw new IllegalStateException("Earned ordinary chestplate cannot complete the same advancement");
        Object trigger = defaults("net.minecraft.advancements.triggers.InventoryChangeTrigger");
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
        Method order = Arrays.stream(widget.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$selectedInFront")).findFirst().orElseThrow(); order.setAccessible(true);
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
    void cameraChannel() throws Exception {
        Object bytes = make("net.minecraft.network.RegistryFriendlyByteBuf", type("io.netty.buffer.Unpooled").getMethod("buffer").invoke(null), type("net.minecraft.core.RegistryAccess").getField("EMPTY").get(null));
        Object pose = make("dev.yksir.bingomanhunt.ManhuntCameraPayload", UUID.randomUUID(), 1234L, 37.12345f, -12.3456f);
        Object codec = type("dev.yksir.bingomanhunt.ManhuntCameraPayload").getField("CODEC").get(null);
        try {
            type("net.minecraft.network.codec.StreamCodec").getMethod("encode", Object.class, Object.class).invoke(codec, bytes, pose);
            Object decoded = type("net.minecraft.network.codec.StreamCodec").getMethod("decode", Object.class).invoke(codec, bytes);
            if (!pose.equals(decoded)) throw new IllegalStateException("Camera payload changed angle precision");
        } finally { type("io.netty.buffer.ByteBuf").getMethod("release").invoke(bytes); }
        System.out.println("MANHUNT_CAMERA_CHANNEL_OK high-precision binary codec; S2C-only registration is checked by the bytecode contract test");
    }
    void spectatorRotation() throws Exception {
        Class<?> sync = type("dev.yksir.bingomanhunt.client.SpectatorCameraSync");
        Field attached = sync.getDeclaredField("attached"); attached.setAccessible(true);
        Object previousView = type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").get(null);
        try {
            setViewJson("{\"phase\":\"PLAYING\",\"attachSpectating\":true,\"spectator\":true,\"cameraLocked\":true}");
            Object target = uninitialized("net.minecraft.client.player.RemotePlayer"); UUID id = UUID.randomUUID(); call(target, "setUUID", id);
            Object camera = uninitialized("net.minecraft.client.Camera"); field(camera, "entity", target);
            field(camera, "rotation", defaults("org.joml.Quaternionf"));
            for (String axis : List.of("forwards", "up", "left")) field(camera, axis, defaults("org.joml.Vector3f"));
            Method apply = Arrays.stream(camera.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$directAngles")).findFirst().orElseThrow(); apply.setAccessible(true);
            Method nativeRotation = camera.getClass().getDeclaredMethod("setRotation", float.class, float.class); nativeRotation.setAccessible(true);
            Object callback = make("org.spongepowered.asm.mixin.injection.callback.CallbackInfo", "alignWithEntity", false);
            attached.set(null, target);
            Object pose = make("dev.yksir.bingomanhunt.ManhuntCameraPayload", id, 10L, 37.12345f, -12.3456f);
            sync.getMethod("receive", pose.getClass(), long.class).invoke(null, pose, System.nanoTime());
            apply.invoke(camera, .5f, callback);
            if (Math.abs((float) call(camera, "yRot") - 37.12345f) > .00001 || Math.abs((float) call(camera, "xRot") + 12.3456f) > .00001) throw new IllegalStateException("Real camera lost authoritative angles");
            Object minecraft = uninitialized("net.minecraft.client.Minecraft"), renderer = uninitialized("net.minecraft.client.renderer.GameRenderer");
            field(renderer, "mainCamera", camera); field(minecraft, "gameRenderer", renderer);
            Object packets = uninitialized("net.minecraft.client.multiplayer.ClientPacketListener");
            Method duplicate = Arrays.stream(packets.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$keepAttachedCamera")).findFirst().orElseThrow(); duplicate.setAccessible(true);
            duplicate.invoke(packets, minecraft, target); // Reapplying would invoke uninitialized post-effect state and fail.
            if (call(camera, "entity") != target) throw new IllegalStateException("Duplicate camera packet changed the entity");
            nativeRotation.invoke(camera, 12f, 3f); field(camera, "detached", true); apply.invoke(camera, .5f, callback);
            if ((float) call(camera, "yRot") != 12f) throw new IllegalStateException("Third-person camera was overridden");
            field(camera, "detached", false);
            setViewJson("{\"phase\":\"PLAYING\",\"attachSpectating\":false,\"spectator\":true}"); apply.invoke(camera, .5f, callback);
            if ((float) call(camera, "yRot") != 12f) throw new IllegalStateException("Free spectator rotation was overridden");
            setViewJson("{\"phase\":\"PLAYING\",\"attachSpectating\":true,\"spectator\":true}");
            sync.getMethod("nativeCameraChanged").invoke(null); apply.invoke(camera, .5f, callback);
            if ((float) call(camera, "yRot") != 12f) throw new IllegalStateException("Old target rotation survived a camera switch");
            System.out.println("MANHUNT_SPECTATOR_ROTATION_OK injected native camera/quaternion update, duplicate packet, third-person/free camera, switch reset");
        } finally { sync.getMethod("reset").invoke(null); type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, previousView); }
    }
    static boolean matrixNear(Object a, Object b) throws Exception {
        return Boolean.TRUE.equals(a.getClass().getMethod("equals", type("org.joml.Matrix4fc"), float.class).invoke(a, b, .0001f));
    }
    void spectatorHands() throws Exception {
        Object parent = defaults("net.minecraft.client.renderer.state.level.PlayerRenderState");
        Object view = call(parent, "manhunt$cachedHands");
        // The child snapshot and native skin are independent of the observer's own HUD state.
        Object avatar = readField(view, "avatarSnapshot"); field(view, "hasPlayer", true); field(view, "avatarRenderState", avatar);
        field(avatar, "skin", type("net.minecraft.client.resources.DefaultPlayerSkin").getMethod("getDefaultSkin").invoke(null));
        Object right = type("net.minecraft.world.entity.HumanoidArm").getField("RIGHT").get(null);
        field(avatar, "mainArm", right); field(avatar, "showRightSleeve", true); field(avatar, "showLeftSleeve", true);
        call(parent, "manhunt$handsVisible", true);
        Object game = uninitialized("net.minecraft.client.renderer.GameRenderer"), mode = uninitialized("net.minecraft.client.multiplayer.MultiPlayerGameMode");
        Object spectator = type("net.minecraft.world.level.GameType").getField("SPECTATOR").get(null); field(mode, "localPlayerMode", spectator);
        Method select = Arrays.stream(game.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$targetHands")).findFirst().orElseThrow(); select.setAccessible(true);
        Method gate = Arrays.stream(game.getClass().getDeclaredMethods()).filter(m -> m.getName().contains("manhunt$allowHandPass")).findFirst().orElseThrow(); gate.setAccessible(true);
        Object cameraState = defaults("net.minecraft.client.renderer.state.level.CameraRenderState");
        if (select.invoke(game, parent) != view || !"survival".equals(call(gate.invoke(game, mode, cameraState, view, null), "getName"))) throw new IllegalStateException("Spectator hand pass is still blocked");
        if (call(mode, "getPlayerMode") != spectator || gate.invoke(game, mode, cameraState, parent, null) != spectator) throw new IllegalStateException("Hand rendering changed spectator game mode or ordinary rendering");

        Object minecraft = uninitialized("net.minecraft.client.Minecraft"), dispatcher = uninitialized("net.minecraft.client.renderer.entity.EntityRenderDispatcher");
        field(minecraft, "entityRenderDispatcher", dispatcher);
        Object playerRenderer = uninitialized("net.minecraft.client.renderer.entity.player.AvatarRenderer");
        Object mesh = type("net.minecraft.client.model.player.PlayerModel").getMethod("createMesh", type("net.minecraft.client.model.geom.builders.CubeDeformation"), boolean.class)
                .invoke(null, type("net.minecraft.client.model.geom.builders.CubeDeformation").getField("NONE").get(null), false);
        Object layer = type("net.minecraft.client.model.geom.builders.LayerDefinition").getMethod("create", type("net.minecraft.client.model.geom.builders.MeshDefinition"), int.class, int.class).invoke(null, mesh, 64, 64);
        Object model = make("net.minecraft.client.model.player.PlayerModel", call(layer, "bakeRoot"), false); field(playerRenderer, "model", model);
        Map<Object, Object> skins = new HashMap<>(); for (Object skin : type("net.minecraft.world.entity.player.PlayerModelType").getEnumConstants()) skins.put(skin, playerRenderer);
        field(dispatcher, "playerRenderers", skins);
        Object renderer = make("net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer", minecraft), hands = readField(view, "firstPersonHandsAndItems");
        Object mainHand = type("net.minecraft.world.InteractionHand").getField("MAIN_HAND").get(null), offHand = type("net.minecraft.world.InteractionHand").getField("OFF_HAND").get(null);
        field(hands, "attackHand", mainHand);
        field(avatar, "currentSwing", make("net.minecraft.world.entity.LivingEntity$SwingDescription", mainHand, type("net.minecraft.world.item.component.SwingAnimation").getField("DEFAULT").get(null), 6));
        field(hands, "handRenderSelection", type("net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState$HandRenderSelection").getField("RENDER_BOTH_HANDS").get(null));
        for (String height : List.of("mainHandHeight", "oldMainHandHeight", "offHandHeight", "oldOffHandHeight", "mainHandSwapScale", "offHandSwapScale")) field(hands, height, 1f);
        for (String itemName : List.of("IRON_SWORD", "IRON_AXE")) {
            Object item = type("net.minecraft.world.item.Items").getField(itemName).get(null);
            Object components = type("net.minecraft.core.component.DataComponentMap").getMethod("builder").invoke(null);
            call(components, "set", type("net.minecraft.core.component.DataComponents").getField("MAX_STACK_SIZE").get(null), 1);
            call(call(item, "builtInRegistryHolder"), "bindComponents", call(components, "build"));
        }
        field(hands, "mainHandItem", make("net.minecraft.world.item.ItemStack", type("net.minecraft.world.item.Items").getField("IRON_SWORD").get(null)));
        field(hands, "offHandItem", make("net.minecraft.world.item.ItemStack", type("net.minecraft.world.item.Items").getField("IRON_AXE").get(null)));
        Map<String, Object> poses = new HashMap<>(); List<Object> arms = new ArrayList<>();
        Object special = proxy("net.minecraft.client.renderer.special.SpecialModelRenderer", (p, m, a) -> {
            if (m.getName().equals("submit")) poses.put((String) a[0], make("org.joml.Matrix4f", call(call(a[1], "last"), "pose")));
            return primitive(m.getReturnType());
        });
        for (String hand : List.of("main", "off")) call(call(readField(hands, hand + "HandRenderState"), "newLayer"), "setupSpecialModel", special, hand);
        Object collector = proxy("net.minecraft.client.renderer.SubmitNodeCollector", (p, m, a) -> {
            if (m.getName().equals("submitModelPart")) arms.add(a[0]);
            return primitive(m.getReturnType());
        });
        Method submit = renderer.getClass().getMethod("submitHandsWithItems", float.class, type("com.mojang.blaze3d.vertex.PoseStack"), type("net.minecraft.client.renderer.SubmitNodeCollector"), type("net.minecraft.client.renderer.state.level.PlayerRenderState"), hands.getClass());
        field(avatar, "swingAnimation", 0f); submit.invoke(renderer, .5f, defaults("com.mojang.blaze3d.vertex.PoseStack"), collector, view, hands);
        if (!poses.keySet().equals(Set.of("main", "off"))) throw new IllegalStateException("Native renderer did not submit both equipped hands");
        Object restingMain = poses.get("main"), restingOff = poses.get("off"); poses.clear();
        field(avatar, "swingAnimation", .6f); submit.invoke(renderer, .5f, defaults("com.mojang.blaze3d.vertex.PoseStack"), collector, view, hands);
        if (matrixNear(restingMain, poses.get("main")) || !matrixNear(restingOff, poses.get("off"))) throw new IllegalStateException("Main-hand attack/mining swing did not reach native item transforms");
        poses.clear(); field(hands, "attackHand", offHand); field(avatar, "currentSwing", make("net.minecraft.world.entity.LivingEntity$SwingDescription", offHand, type("net.minecraft.world.item.component.SwingAnimation").getField("DEFAULT").get(null), 6)); submit.invoke(renderer, .5f, defaults("com.mojang.blaze3d.vertex.PoseStack"), collector, view, hands);
        if (!matrixNear(restingMain, poses.get("main")) || matrixNear(restingOff, poses.get("off"))) throw new IllegalStateException("Off-hand swing animation was lost");
        Object empty = type("net.minecraft.world.item.ItemStack").getField("EMPTY").get(null);
        field(hands, "mainHandItem", empty); field(hands, "offHandItem", empty); field(hands, "attackHand", mainHand);
        submit.invoke(renderer, .5f, defaults("com.mojang.blaze3d.vertex.PoseStack"), collector, view, hands);
        if (arms.isEmpty()) throw new IllegalStateException("Native first-person skin arm was not submitted");
        Object cached = call(parent, "manhunt$cachedHands"); call(parent, "reset");
        if (select.invoke(game, parent) != parent || call(parent, "manhunt$visibleHands") != null || (boolean) readField(view, "hasPlayer") || call(parent, "manhunt$cachedHands") != cached)
            throw new IllegalStateException("Spectator hand state leaked or allocated a new buffer on reset");
        System.out.println("MANHUNT_SPECTATOR_HANDS_OK actual native hand/item/skin-arm submissions and main/off swing transforms; isolated render gate and reset");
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
                if (children.size() != 4) throw new IllegalStateException("HUD update removed or duplicated native action buttons");
                Object tpButton = call(children.getFirst(), "getButton"), chestButton = call(children.get(1), "getButton");
                if (tpButton.getClass().getField("active").getBoolean(tpButton) != (cooldown == 0)
                        || !chestButton.getClass().getField("active").getBoolean(chestButton))
                    throw new IllegalStateException("Shared TP cooldown did not disable only the TP button: " + cooldown);
                int visible = 0;
                for (Object button : children) {
                    Object widget = call(button, "getButton");
                    if (!widget.getClass().getField("visible").getBoolean(widget)) continue;
                    visible++;
                    Object pos = call(button, "getPosition"), size = call(button, "getSize");
                    int x = pos.getClass().getField("x").getInt(pos), y = pos.getClass().getField("y").getInt(pos);
                    if (x != 312 || y < 200 || y >= 268 || size.getClass().getField("x").getInt(size) != 156) throw new IllegalStateException("Actions are outside native sidebar layout");
                }
                if (visible != 2 || !Integer.valueOf(210).equals(call(history, "getHeight"))) throw new IllegalStateException("Action visibility or history reservation is wrong");
            }
        }
        for (String role : List.of("spectator", "eliminated")) for (boolean attach : List.of(false, true)) {
            // A preselected spectator may still be looking at a native summary screen while PLAYING.
            Field summary = hud.getClass().getDeclaredField("gameOver"); summary.setAccessible(true); summary.set(hud, uninitialized(summary.getType().getName()));
            setViewJson("{\"phase\":\"PLAYING\",\"role\":\"" + role + "\",\"spectator\":true,\"attachSpectating\":" + attach + "}");
            call(helper, "clearChildren"); install.invoke(hud, callback);
            long visible = children.stream().filter(button -> { try { Object widget = call(button, "getButton"); return widget.getClass().getField("visible").getBoolean(widget); } catch (Exception error) { throw new RuntimeException(error); } }).count();
            if (visible != 1) throw new IllegalStateException("Spectator selector missing for " + role + ", attach=" + attach);
        }
        System.out.println("MANHUNT_NATIVE_ACTIONS_OK both modes, repeated rebuilds, shared TP cooldown disable/restore, sidebar layout, spectator selector");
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
        Object plugin = null;
        for (Object candidate : plugins) if ("bingo_manhunt".equals(call(candidate, "getPluginId"))) plugin = candidate;
        if (plugin == null) throw new IllegalStateException("Missing Voice Chat plugin entrypoint");
        Set<String> events = new HashSet<>();
        Object registry = proxy("de.maxhenkel.voicechat.api.events.EventRegistration", (p, m, args) -> {
            if (m.getName().equals("registerEvent")) events.add(((Class<?>) args[0]).getSimpleName());
            return null;
        });
        call(plugin, "registerEvents", registry);
        if (!events.containsAll(Set.of("VoicechatServerStartedEvent", "VoicechatServerStoppedEvent", "PlayerConnectedEvent")))
            throw new IllegalStateException("Missing Voice Chat lifecycle events: " + events);
        System.out.println("MANHUNT_VOICECHAT_PLUGIN_OK Fabric entrypoint, official API, lifecycle registration");
    }
    public void onInitialize() {
        try {
            loader = getClass().getClassLoader();
            for (String name : List.of("me.jfenn.bingo.common.scoring.ScoredItemCheck", "me.jfenn.bingo.common.state.BingoState", "net.minecraft.server.network.ServerGamePacketListenerImpl", "net.minecraft.server.level.ServerPlayer", "me.jfenn.bingo.common.menu.MenuPageKt", "me.jfenn.bingo.common.menu.TeamsKt", "me.jfenn.bingo.common.menu.CardDifficultyKt",

                    "me.jfenn.bingo.common.game.GameService", "me.jfenn.bingo.common.timer.CountdownService",
                    "me.jfenn.bingo.common.options.OptionsService", "me.jfenn.bingo.common.game.GameOverService",
                    "me.jfenn.bingo.common.menu.GoalKt", "me.jfenn.bingo.common.menu.TimerKt", "me.jfenn.bingo.common.menu.SpawnDistanceKt", "me.jfenn.bingo.common.menu.SpawnDimensionKt",
                    "me.jfenn.bingo.common.menu.ButtonKt", "me.jfenn.bingo.common.menu.FeaturesKt", "me.jfenn.bingo.common.menu.GameModesKt",
                    "me.jfenn.bingo.common.map.CardViewService", "me.jfenn.bingo.common.scoring.GameMessageService",
                    "me.jfenn.bingo.common.scoring.ScoreUpdateService", "me.jfenn.bingo.common.scoreboard.ScoreboardController",
                    "me.jfenn.bingo.common.spawn.SpawnService", "me.jfenn.bingo.common.spawn.SpawnPreloadingController", "me.jfenn.bingo.common.spawn.SpawnKitService", "me.jfenn.bingo.common.spawn.PlayerController", "me.jfenn.bingo.common.menu.MenuInstance", "me.jfenn.bingo.impl.DisplayEntityImpl", "me.jfenn.bingo.common.card.objective.ItemObjectiveManager", "me.jfenn.coordshud.common.hud.HudController")) {
                Class.forName(name, false, loader); System.out.println("MANHUNT_TARGET_OK " + name);
            }
            voicePlugin(); privacy(); settings(); compactMenu(); starterGoals(); starterAdvancements(); cameraChannel();
            if (FabricLoader.getInstance().getEnvironmentType().name().equals("CLIENT")) {
                for (String target : List.of("net.minecraft.client.player.KeyboardInput", "net.minecraft.client.Camera", "net.minecraft.client.multiplayer.ClientPacketListener", "net.minecraft.client.renderer.extract.LevelExtractor", "net.minecraft.client.renderer.GameRenderer", "net.minecraft.client.gui.Hud", "net.minecraft.client.renderer.state.level.PlayerRenderState", "net.minecraft.client.gui.spectator.categories.TeleportToPlayerMenuCategory")) Class.forName(target, false, loader);
                iconFont();
                Object category = type("dev.yksir.bingomanhunt.client.ManhuntYaclConfig").getMethod("category").invoke(null);
                List<?> groups = ((List<?>) call(category, "groups")).stream().filter(group -> {
                    try { return !((List<?>) call(group, "options")).isEmpty(); }
                    catch (Exception e) { throw new RuntimeException(e); }
                }).toList();
                if (groups.size() != 4) throw new IllegalStateException("Unexpected add-on config groups: " + groups.size());
                for (String role : List.of("hunter", "prey")) type("dev.yksir.bingomanhunt.client.ManhuntYaclConfig").getMethod("roleCategory", String.class).invoke(null, role);
                Set<String> checkedDefaults = new HashSet<>();
                for (Object group : groups) for (Object option : (List<?>) call(group, "options")) {
                    Object contents = call(call(option, "name"), "getContents");
                    if (!contents.getClass().getName().endsWith("TranslatableContents")) continue;
                    String key = (String) call(contents, "getKey");
                    if (Set.of("bingo_manhunt.team_tp", "bingo_manhunt.team_chest").contains(key)) {
                        if (!Boolean.FALSE.equals(call(call(option, "binding"), "defaultValue"))) throw new IllegalStateException("Team feature reset must default off: " + key);
                        checkedDefaults.add(key);
                    }
                }
                if (checkedDefaults.size() != 2) throw new IllegalStateException("Missing team feature or camera option");
                Object cameraMode = groups.stream().flatMap(group -> {
                    try { return ((List<?>) call(group, "options")).stream(); }
                    catch (Exception e) { throw new RuntimeException(e); }
                }).filter(option -> {
                    try { return "bingo_manhunt.spectator_mode".equals(call(call(call(option, "name"), "getContents"), "getKey")); }
                    catch (Exception ignored) { return false; }
                }).findFirst().orElseThrow();
                if (!"normal".equals(call(call(cameraMode, "binding"), "defaultValue")))
                    throw new IllegalStateException("Spectator camera mode must default to observer mode");
                Object personal = groups.stream().flatMap(group -> {
                    try { return ((List<?>) call(group, "options")).stream(); }
                    catch (Exception e) { throw new RuntimeException(e); }
                }).filter(option -> {
                    try { return "bingo_manhunt.spectator_display".equals(call(call(call(option, "name"), "getContents"), "getKey")); }
                    catch (Exception ignored) { return false; }
                }).findFirst().orElseThrow();
                if (!"HANDS_HUD".equals(call(call(personal, "binding"), "defaultValue").toString()) || !Boolean.TRUE.equals(call(personal, "available")))
                    throw new IllegalStateException("Personal spectator display must default to hands + HUD and remain editable");
                System.out.println("MANHUNT_YACL_CONFIG_OK");
                nativeActions(); cardSelection(); spectatorRotation(); spectatorHands(); render(); System.out.println("MANHUNT_RENDER_PROBE_COMPLETE");
            } else System.out.println("MANHUNT_SERVER_PROBE_COMPLETE");
        } catch (Throwable error) { throw new RuntimeException("Manhunt render probe failed", error); }
    }
}
