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
                    "me.jfenn.bingo.common.spawn.SpawnService", "me.jfenn.bingo.common.spawn.SpawnPreloadingController", "me.jfenn.coordshud.common.hud.HudController")) {
                Class.forName(name, false, loader); System.out.println("MANHUNT_TARGET_OK " + name);
            }
            if (FabricLoader.getInstance().getEnvironmentType().name().equals("CLIENT")) {
                render(); System.out.println("MANHUNT_RENDER_PROBE_COMPLETE");
            } else System.out.println("MANHUNT_SERVER_PROBE_COMPLETE");
        } catch (Throwable error) { throw new RuntimeException("Manhunt render probe failed", error); }
    }
}
