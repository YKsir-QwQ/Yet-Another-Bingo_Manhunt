package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.*;
import kotlin.jvm.internal.Reflection;
import me.jfenn.bingo.common.menu.MenuComponent;
import me.jfenn.bingo.common.options.OptionsService;
import me.jfenn.bingo.platform.*;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import org.joml.Vector3d;
import org.joml.Matrix4f;
import org.junit.jupiter.api.*;
import org.slf4j.LoggerFactory;
import static dev.yksir.bingomanhunt.BingoAccess.*;
import static org.junit.jupiter.api.Assertions.*;

/** Build the real native controls, record their entity initializers, and check geometry without a world. */
final class NativeLobbyGeometryTest {
    @org.junit.jupiter.api.io.TempDir static java.nio.file.Path directory;
    private static Object oldConfigDir;
    private Object scope;
    private ManhuntRuntime previous;
    @BeforeAll static void bootstrap() throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        var field = loader.getClass().getDeclaredField("configDir"); field.setAccessible(true); oldConfigDir = field.get(loader); field.set(loader, directory);
    }
    @AfterAll static void resetLoader() throws Exception {
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        var field = loader.getClass().getDeclaredField("configDir"); field.setAccessible(true); field.set(loader, oldConfigDir);
    }
    static Object allocate(String name) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return ((sun.misc.Unsafe) field.get(null)).allocateInstance(Class.forName(name));
    }
    private static Object emptyProxy(String name) throws Exception {
        Class<?> type = Class.forName(name);
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p,m,a) -> m.getReturnType() == boolean.class ? false : null);
    }
    private void bind(String name, Object instance) throws Exception {
        var api = Reflection.getOrCreateKotlinClass(Class.forName(name));
        var qualifier = ((me.jfenn.bingo.koin.core.scope.Scope) scope).getScopeQualifier();
        var definition = new me.jfenn.bingo.koin.core.definition.BeanDefinition<Object>(qualifier, api, null,
                (s, parameters) -> instance, me.jfenn.bingo.koin.core.definition.Kind.Singleton, List.of(), null);
        var factory = new me.jfenn.bingo.koin.core.instance.SingleInstanceFactory<>(definition);
        String key = me.jfenn.bingo.koin.core.definition.BeanDefinitionKt.indexKey(api, null, qualifier);
        call(call(call(scope, "getKoin"), "getInstanceRegistry"), "saveMapping", true, key, factory, false);
    }
    @BeforeEach void prepare() throws Exception {
        previous = ManhuntRuntime.current();
        var runtime = (ManhuntRuntime) allocate(ManhuntRuntime.class.getName());
        var data = ManhuntRuntime.class.getDeclaredField("data"); data.setAccessible(true); data.set(runtime, new ManhuntRuntime.Saved());
        var draft = ManhuntRuntime.class.getDeclaredField("tierDrafts"); draft.setAccessible(true); draft.set(runtime, new HashMap<>());
        var current = ManhuntRuntime.class.getDeclaredField("current"); current.setAccessible(true); current.set(null, runtime);
        Object koin = Class.forName("me.jfenn.bingo.koin.core.Koin").getConstructor().newInstance();
        scope = call(call(koin, "getScopeRegistry"), "getRootScope");
        Object factory = Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Class.forName("me.jfenn.bingo.platform.text.ITextFactory")}, (p,m,a) ->
                NativeLobbyUi.text(m.getName().equals("empty") ? Component.empty() : Component.literal(a != null && a.length > 0 && a[0] instanceof String text ? text : "native")));
        bind("me.jfenn.bingo.platform.text.ITextFactory", factory);
        var logger = LoggerFactory.getLogger("lobby-geometry-test");
        Object text = Class.forName("me.jfenn.bingo.common.text.TextProvider").getConstructors()[0].newInstance(logger, factory);
        bind("me.jfenn.bingo.common.text.TextProvider", text); bind("org.slf4j.Logger", logger);
        for (String api : List.of("me.jfenn.bingo.platform.event.IEventBus", "me.jfenn.bingo.platform.IPlayerManager", "me.jfenn.bingo.platform.IExecutors")) bind(api, emptyProxy(api));
        if (LobbyControls.PERMISSION.contains("IPermissionNode")) {
            String name = "me.jfenn.bingo.common.Permissions";
            Object permissions = allocate(name);
            for (var node : permissions.getClass().getDeclaredFields()) {
                if (!node.getType().getSimpleName().equals("IPermissionNode")) continue;
                node.setAccessible(true);
                node.set(permissions, emptyProxy(node.getType().getName()));
            }
            bind(name, permissions);
        } else {
            String api = "me.jfenn.bingo.integrations.permissions.IPermissionsApi";
            bind(api, emptyProxy(api));
        }
        for (String api : List.of("me.jfenn.bingo.common.event.InteractionEntityEvents", "me.jfenn.bingo.common.menu.tooltips.TooltipState")) bind(api, allocate(api));
        bind("net.minecraft.server.MinecraftServer", allocate("net.minecraft.server.dedicated.DedicatedServer"));
    }
    @AfterEach void restore() throws Exception {
        var current = ManhuntRuntime.class.getDeclaredField("current"); current.setAccessible(true); current.set(null, previous);
    }
    private Object page() throws Exception { return Class.forName("me.jfenn.bingo.common.menu.MenuComponent").getConstructors()[0].newInstance(scope); }
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> entities(Object page) throws Exception {
        List<Map<String,Object>> result = new ArrayList<>();
        for (Object handle : (List<?>) field(page, "entities")) {
            Map<String,Object> props = new HashMap<>(); String name = (String) call(call(handle, "getType"), "getName");
            Class<?> api = Class.forName("me.jfenn.bingo.platform.I" + switch(name) { case "BLOCK_DISPLAY" -> "BlockDisplayEntity"; case "TEXT_DISPLAY" -> "TextDisplayEntity"; default -> "InteractionEntity"; });
            Object entity = Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, (p,m,a) -> {
                if (m.getName().startsWith("set")) { props.put(m.getName().substring(3), a[0]); return null; }
                if (m.getName().equals("getTransformation")) return new Matrix4f();
                if (m.getName().startsWith("get")) return props.get(m.getName().substring(3));
                return null;
            });
            ((kotlin.jvm.functions.Function1<Object, ?>)call(handle, "getInit")).invoke(entity); result.add(props);
        }
        return result;
    }
    private static OptionsService optionsService() throws Exception {
        var service = (OptionsService) allocate(OptionsService.class.getName());
        var options = service.getClass().getDeclaredField("options");
        options.setAccessible(true);
        options.set(service, Class.forName("me.jfenn.bingo.common.options.BingoOptions").getConstructor().newInstance());
        return service;
    }
    @Test void allManhuntPagesAreConstructedBeforeTakingOverTheOriginalRoot() throws Exception {
        var parent = (MenuComponent) page();
        NativeLobbyUi.title(parent, new Vector3d(), 2.5, Component.literal("Bingo"));
        var original = List.copyOf((List<?>) field(parent, "entities"));
        assertFalse(original.isEmpty());
        assertThrows(IllegalStateException.class, () -> NativeLobbyUi.branchWhole(parent, () -> true,
                child -> { throw new IllegalStateException("unavailable add-on"); }));
        assertEquals(original, field(parent, "entities"));
        for (String type : List.of("me.jfenn.bingo.common.config.BingoConfig", "me.jfenn.bingo.common.card.CardService"))
            bind(type, allocate(type));
        String entities = "me.jfenn.bingo.platform.IEntityManager";
        bind(entities, emptyProxy(entities));
        LobbyNativePages.register(parent, new Vector3d(), optionsService(), new Object(),
                allocate("me.jfenn.bingo.common.state.BingoState"));
        assertTrue(((List<?>) field(parent, "entities")).isEmpty(),
                "Successful construction should move ordinary Bingo into its own branch");
        for (String name : List.of("getOnTick", "getOnUpdate", "getOnDespawn"))
            assertEquals(1, ((List<?>) field(call(parent, name), "listeners")).size());
    }
    private static String labelKey(Object page, double x, double y) throws Exception {
        Object label = entities(page).stream().filter(e -> e.containsKey("Value") &&
                new Vector3d(x, y, 0).distance((Vector3d) e.get("Pos")) < .0001).findFirst().orElseThrow().get("Value");
        return (String) call(call(call(label, "getValue"), "getContents"), "getKey");
    }
    @Test void homeRecomputesLifeAndVictorySummariesOnRedraw() throws Exception {
        var page = (MenuComponent) page();
        var service = optionsService();
        LobbyNativePages.root(page, new Vector3d(), service, new Object());
        assertEquals("bingo_manhunt.lobby.respawn", labelKey(page, -2.65, -2.83));
        assertEquals("bingo_manhunt.lobby.one_life", labelKey(page, 2.65, -2.83));
        var settings = ManhuntRuntime.current().data;
        settings.preyFreeRespawn = true;
        settings.hunterRespawnNearPrey = true;
        assertEquals("bingo_manhunt.lobby.respawn", labelKey(page, 2.65, -2.83));
        assertEquals("bingo_manhunt.hunter_near_respawn", labelKey(page, -2.65, -2.83));
        settings.hardcore = true;
        for (double x : new double[]{-2.65, 2.65})
            assertEquals("bingo_manhunt.lobby.one_life", labelKey(page, x, -2.83));
        call(field(service, "options"), "setWinCondition", singleton("me.jfenn.bingo.api.options.BingoWinCondition$Infinite"));
        assertEquals("bingo.options.win_condition.infinite", labelKey(page, 2.65, -.90));
        assertEquals("bingo_manhunt.lobby.goal", labelKey(page, -2.65, -.90));
    }
    @Test void manhuntHomeHasSymmetricTeamsAndOnlyNineInteractiveControls() throws Exception {
        var page = (MenuComponent) page();
        var origin = new Vector3d();
        LobbyNativePages.root(page, origin, optionsService(), new Object());
        assertEquals(new Vector3d(), origin);
        var entities = entities(page);
        var blocks = entities.stream().filter(e -> e.containsKey("BlockIdentifier") && !"minecraft:air".equals(e.get("BlockIdentifier"))).toList();
        assertEquals(9, entities.stream().filter(e -> e.containsKey("Width")).count(),
                "Two join, two configure, +/- time, start, options, exit");
        assertEquals(1, blocks.stream().filter(e -> "minecraft:red_concrete".equals(e.get("BlockIdentifier"))).count());
        assertEquals(1, blocks.stream().filter(e -> "minecraft:blue_concrete".equals(e.get("BlockIdentifier"))).count());
        for (var block : blocks) {
            var pos = (Vector3d) block.get("Pos");
            var size = (Matrix4f) block.get("Transformation");
            assertTrue(pos.x >= -3.91 && pos.x + size.m00() <= 3.91);
            assertTrue(pos.y >= -2.96 && pos.y + size.m11() <= -.19);
            if (Math.abs(pos.x + size.m00() / 2) < 1.3) continue;
            assertTrue(blocks.stream().anyMatch(other -> {
                var p = (Vector3d) other.get("Pos");
                return Math.abs(p.x + pos.x + size.m00()) < .0001 && Math.abs(p.y - pos.y) < .0001
                        && other.get("Transformation").equals(size);
            }), "Every faction control must have a matching control on the other side");
        }
    }
    @Test void bothFactionSettingsKeepAlignedHeadersCompactBoundsAndTheNativeBackButton() throws Exception {
        for (String role : List.of("hunter", "prey")) {
            Object page = page(); var method = LobbyNativePages.class.getDeclaredMethod("settings", Object.class, Vector3d.class, String.class); method.setAccessible(true); method.invoke(null, page, new Vector3d(), role);
            var entities = entities(page);
            var blocks = entities.stream().filter(e -> e.containsKey("BlockIdentifier") && !e.get("BlockIdentifier").equals("minecraft:air")).toList();
            long topTitles = blocks.stream().filter(e -> e.get("BlockIdentifier").equals("minecraft:lime_concrete") && Math.abs(((Vector3d)e.get("Pos")).y + .5) < .00001).count();
            assertEquals(4, topTitles, "All four primary columns must start at the native title baseline");
            for (var block : blocks) {
                var pos = (Vector3d) block.get("Pos"); var size = (Matrix4f) block.get("Transformation");
                assertTrue(pos.x >= -4.51 && pos.x + size.m00() <= 4.31, "Faction page exceeded the compact width");
                assertTrue(pos.y >= -3.01 && pos.y + size.m11() <= -.19, "Control outside the menu height");
            }
            assertTrue(blocks.stream().anyMatch(e -> { var size = (Matrix4f)e.get("Transformation"); return Math.abs(size.m00() - .8) < .00001 && Math.abs(size.m11() - 2.4) < .00001; }), "Missing native tall back button");
        }
    }
    @Test void returnToBingoUsesTheNativeSecondaryActionScaleAndBrightness() throws Exception {
        Object page = page();
        NativeLobbyUi.action(page, new Vector3d(), 2.5, .4, null, () -> Component.translatable("bingo_manhunt.lobby.back_to_bingo"), false, p -> {}, List::of, NativeLobbyUi.NATIVE_TEXT_SCALE);
        var entities = entities(page);
        assertEquals(3, entities.size(), "Secondary actions have no toggle diamonds");
        var text = entities.stream().filter(e -> e.containsKey("Value")).findFirst().orElseThrow();
        assertEquals(.7f, ((Matrix4f)text.get("Transformation")).m00(), .00001);
        var background = entities.stream().filter(e -> e.containsKey("BlockIdentifier")).findFirst().orElseThrow();
        assertEquals(8, ((IDisplayEntity.Brightness)background.get("Brightness")).getSky());
    }
    @Test void customDifficultyKeepsTheNativeFiveTierControlDimensions() throws Exception {
        for (String role : List.of("hunter", "prey")) {
            Object page = page(); var method = LobbyNativePages.class.getDeclaredMethod("tiers", Object.class, Vector3d.class, String.class); method.setAccessible(true); method.invoke(null, page, new Vector3d(), role);
            var entities = entities(page);
            assertEquals(10, entities.stream().filter(e -> e.containsKey("BlockIdentifier") && ((Matrix4f)e.get("Transformation")).m00() == .5f && ((Matrix4f)e.get("Transformation")).m11() == .425f).count());
            assertTrue(entities.stream().anyMatch(e -> e.containsKey("BlockIdentifier") && Math.abs(((Matrix4f)e.get("Transformation")).m00() - 2.9) < .00001 && Math.abs(((Matrix4f)e.get("Transformation")).m11() - .95) < .00001));
        }
    }
}
