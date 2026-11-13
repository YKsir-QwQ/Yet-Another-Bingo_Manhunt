package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3d;

/** Native entry on the original Bingo lobby's game-mode panel. */
public final class LobbyManhuntOption {
    private static final String MENU = "me.jfenn.bingo.common.menu.";
    private LobbyManhuntOption() {}
    public static void register(Object component, Vector3d origin) {
        try {
            Class<?> function = Class.forName("kotlin.jvm.functions.Function1");
            Object click = Proxy.newProxyInstance(function.getClassLoader(), new Class<?>[]{function}, (proxy, method, args) -> {
                if (method.getName().equals("invoke")) {
                    var runtime = ManhuntRuntime.current();
                    if (runtime == null) throw new IllegalStateException("Bingo 尚未初始化");
                    // Resolve the clicking player through the existing server roster.
                    var id = (java.util.UUID) BingoAccess.call(args[0], "getUuid");
                    ServerPlayer player = runtime.server.getPlayerList().getPlayer(id);
                    runtime.enable();
                    if (player != null) runtime.openLobby(player);
                    return BingoAccess.singleton("kotlin.Unit");
                }
                return objectMethod(proxy, method, args);
            });
            Class<?> getterType = Class.forName("kotlin.jvm.functions.Function0");
            Object getter = Proxy.newProxyInstance(getterType.getClassLoader(), new Class<?>[]{getterType}, (proxy, method, args) -> {
                if (method.getName().equals("invoke")) return LobbyTrackingOption.enabled();
                return objectMethod(proxy, method, args);
            });
            Object active = BingoAccess.call(component, "computedProperty", getter);
            Object title = text("bingo_manhunt.mode");
            Method register = Class.forName(MENU + "ButtonKt").getDeclaredMethod("registerTileButton$default",
                    Class.forName(MENU + "MenuComponent"), Vector3d.class, String.class,
                    Class.forName("me.jfenn.bingo.platform.text.IText"), Class.forName(MENU + "Property"), float.class,
                    List.class, Class.forName(MENU + "Property"), Class.forName(MENU + "Property"), String.class,
                    Class.forName("me.jfenn.bingo.platform.IDisplayEntity$Brightness"), double.class, double.class,
                    function, function, int.class, Object.class);
            int defaults = (1 << 3) | (1 << 4) | (1 << 6) | (1 << 8) | (1 << 9) | (1 << 12);
            // Share the existing bottom row with the original More Features button.
            register.invoke(null, component, new Vector3d(origin).add(-0.65, -2.6, 0), null, title, null, 0f,
                    List.of(title, text("bingo_manhunt.mode.hint")), null, active, null, null, 1.2, 0.4,
                    null, click, defaults, null);
        } catch (InvocationTargetException e) {
            ManhuntMod.LOG.error("Could not add the Manhunt entry; keeping the Bingo menu. Use /manhunt lobby.", e.getCause());
        } catch (ReflectiveOperationException | IllegalStateException e) {
            ManhuntMod.LOG.error("Could not add the Manhunt entry; keeping the Bingo menu. Use /manhunt lobby.", e);
        }
    }
    private static Object text(String key) {
        return BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, Component.translatable(key));
    }
    private static Object objectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> "ManhuntLobbyEntry";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> throw new IllegalStateException("Unsupported Kotlin callback: " + method);
        };
    }
}
