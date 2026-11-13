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
        Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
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
            Object views = uninitialized("me.jfenn.bingo.common.map.CardViewService");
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
    static void setView(long seconds) throws Exception {
        String json = "{\"enabled\":true,\"phase\":\"PLAYING\",\"seals\":[" + seconds + ",0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0]}";
        Object gson = defaults("com.google.gson.Gson");
        Object view = type("com.google.gson.Gson").getMethod("fromJson", String.class, Class.class).invoke(gson, json, type("dev.yksir.bingomanhunt.ManhuntRuntime$View"));
        type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, view);
    }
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
        List<List<?>> tooltips = new ArrayList<>(); List<Integer> fills = new ArrayList<>();
        Object service = proxy("me.jfenn.bingo.client.platform.renderer.IDrawService", (p, m, a) -> switch (m.getName()) {
            case "getMatrices" -> matrix;
            case "drawTooltip" -> { tooltips.add(List.copyOf((List<?>) a[0])); yield null; }
            case "fill" -> { fills.add((Integer) a[4]); yield null; }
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
            System.out.println("MANHUNT_REAL_RENDER_OK gui=" + gui);
        }
        type("dev.yksir.bingomanhunt.client.ManhuntClient").getField("view").set(null, null);
    }
    public void onInitialize() {
        try {
            loader = getClass().getClassLoader();
            for (String name : List.of("me.jfenn.bingo.common.menu.MenuPageKt", "me.jfenn.bingo.common.menu.TeamsKt", "me.jfenn.bingo.common.menu.CardDifficultyKt",

                    "me.jfenn.bingo.common.game.GameService", "me.jfenn.bingo.common.timer.CountdownService",
                    "me.jfenn.bingo.common.menu.ButtonKt", "me.jfenn.bingo.common.menu.FeaturesKt", "me.jfenn.bingo.common.menu.GameModesKt",
                    "me.jfenn.bingo.common.map.CardViewService", "me.jfenn.bingo.common.scoring.GameMessageService",
                    "me.jfenn.bingo.common.scoring.ScoreUpdateService", "me.jfenn.bingo.common.scoreboard.ScoreboardController",
                    "me.jfenn.bingo.common.spawn.SpawnService", "me.jfenn.bingo.common.spawn.SpawnPreloadingController", "me.jfenn.coordshud.common.hud.HudController")) {
                Class.forName(name, false, loader); System.out.println("MANHUNT_TARGET_OK " + name);
            }
            privacy();
            if (FabricLoader.getInstance().getEnvironmentType().name().equals("CLIENT")) {
                Object category = type("dev.yksir.bingomanhunt.client.ManhuntYaclConfig").getMethod("category").invoke(null);
                List<?> groups = ((List<?>) call(category, "groups")).stream().filter(group -> {
                    try { return !((List<?>) call(group, "options")).isEmpty(); }
                    catch (Exception e) { throw new RuntimeException(e); }
                }).toList();
                if (groups.size() != 3) throw new IllegalStateException("Unexpected add-on config groups: " + groups.size());
                System.out.println("MANHUNT_YACL_CONFIG_OK");
                render(); System.out.println("MANHUNT_RENDER_PROBE_COMPLETE");
            } else System.out.println("MANHUNT_SERVER_PROBE_COMPLETE");
        } catch (Throwable error) { throw new RuntimeException("Manhunt render probe failed", error); }
    }
}
