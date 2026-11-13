package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.joml.Vector3d;

/** Adds a real Bingo lobby toggle, using its own visuals, permissions and ready-reset event. */
public final class LobbyTrackingOption {
    private static final String MENU = "me.jfenn.bingo.common.menu.";
    private static Object controller;
    private LobbyTrackingOption() {}
    public static void attach(Object instance) { controller = instance; }
    public static void detach() { controller = null; }
    /** Recreate the native menu when an already-open ordinary Bingo lobby enables Manhunt. */
    public static void refreshExistingMenu() {
        if (controller == null) return;
        Object menu = BingoAccess.field(controller, "menu");
        if (menu == null) return;
        try {
            Constructor<?> constructor = menu.getClass().getConstructors()[0];
            Object replacement = constructor.newInstance(BingoAccess.field(menu, "log"), BingoAccess.field(controller, "koinScope"),
                    BingoAccess.field(menu, "world"), BingoAccess.field(menu, "entityManager"),
                    BingoAccess.field(menu, "interactionEntityEvents"), BingoAccess.field(menu, "matrix"), BingoAccess.field(menu, "instanceTag"));
            Field field = controller.getClass().getDeclaredField("menu");
            field.setAccessible(true);
            BingoAccess.call(menu, "cleanup");
            field.set(controller, replacement);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot refresh the Bingo lobby menu", e);
        }
    }
    public static boolean enabled() {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.enabled();
    }
    public static void register(Object component, Vector3d origin, double width) {
        if (!enabled()) return;
        try {
            Class<?> propertyType = Class.forName(MENU + "MutableProperty");
            Object toggle = Proxy.newProxyInstance(propertyType.getClassLoader(), new Class<?>[]{propertyType}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getValue": return ManhuntRuntime.current().data.showTrackingBar;
                    case "setValue":
                        ManhuntRuntime.current().setTrackingBar((Boolean) args[2]);
                        BingoAccess.call(component, "markDirty");
                        return null;
                    case "toString": return "ManhuntTrackingBarProperty";
                    case "hashCode": return System.identityHashCode(proxy);
                    case "equals": return proxy == args[0];
                    default: throw new IllegalStateException("Unsupported Bingo property method: " + method);
                }
            });
            // The fifth row follows four compact native rows, within the original panel's height.
            Vector3d position = new Vector3d(origin).add(0, -0.4 - 5 * 0.42, 0);
            Object title = text("bingo_manhunt.show_tracking_bar");
            Object tooltip = text("bingo_manhunt.show_tracking_bar.hint");
            Method register = Class.forName(MENU + "ButtonKt").getDeclaredMethod("registerToggleButton$default",
                    Class.forName(MENU + "MenuComponent"), Vector3d.class, double.class, double.class,
                    Class.forName("me.jfenn.bingo.platform.text.IText"), Class.forName(MENU + "Property"),
                    propertyType, List.class, Class.forName("kotlin.jvm.functions.Function1"), int.class, Object.class);
            // Default only the computed label property (bit 4) and optional click callback (bit 7).
            register.invoke(null, component, position, width, 0.32, title, null, toggle, List.of(title, tooltip), null, 0x90, null);
        } catch (InvocationTargetException e) {
            ManhuntMod.LOG.error("Could not add the tracking toggle; keeping the other Bingo lobby options.", e.getCause());
        } catch (ReflectiveOperationException | IllegalStateException e) {
            ManhuntMod.LOG.error("Could not add the tracking toggle; keeping the other Bingo lobby options.", e);
        }
    }
    private static Object text(String key) {
        return BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, Component.translatable(key));
    }
}
