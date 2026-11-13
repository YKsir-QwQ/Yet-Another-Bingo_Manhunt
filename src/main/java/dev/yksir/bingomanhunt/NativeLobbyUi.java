package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.function.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3d;

/** Calls Bingo's native controls, retaining its permissions, sounds and ready-reset behavior. */
public final class NativeLobbyUi {
    private static final String MENU = "me.jfenn.bingo.common.menu.";
    private NativeLobbyUi() {}
    public static Object text(Component component) {
        return BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, component.copy());
    }
    public static void button(Object component, Vector3d position, double width, double height,
                              Supplier<Component> label, BooleanSupplier active, boolean publicButton, Consumer<Object> click) {
        Object labelProperty = BingoAccess.call(component, "computedProperty", function0(() -> text(label.get())));
        Object activeProperty = BingoAccess.call(component, "computedProperty", function0(active::getAsBoolean));
        Object callback = function1(player -> {
            try { click.accept(player); }
            catch (RuntimeException e) {
                ServerPlayer target = player(player);
                if (target != null) target.sendSystemMessage(Component.literal("无法修改猎人游戏选项：" + e.getMessage()));
                ManhuntMod.LOG.error("Manhunt lobby option failed", e);
            }
            return BingoAccess.singleton("kotlin.Unit");
        });
        Object permission = publicButton ? function1(player -> true) : null;
        int defaults = (1 << 4) | (1 << 6) | (1 << 8) | (1 << 9) | (publicButton ? 0 : 1 << 12);
        invoke(MENU + "ButtonKt", "registerTileButton$default", new Class<?>[]{type(MENU + "MenuComponent"), Vector3d.class,
                        String.class, type("me.jfenn.bingo.platform.text.IText"), type(MENU + "Property"), float.class,
                        java.util.List.class, type(MENU + "Property"), type(MENU + "Property"), String.class,
                        type("me.jfenn.bingo.platform.IDisplayEntity$Brightness"), double.class, double.class,
                        type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function1"), int.class, Object.class},
                component, position, null, text(label.get()), labelProperty, 0f, null, null, activeProperty, null, null,
                width, height, permission, callback, defaults, null);
    }
    public static ServerPlayer player(Object handle) {
        var runtime = ManhuntRuntime.current();
        return runtime == null ? null : runtime.server.getPlayerList().getPlayer((java.util.UUID) BingoAccess.call(handle, "getUuid"));
    }
    private static Object function0(Supplier<Object> supplier) {
        Class<?> type = type("kotlin.jvm.functions.Function0");
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) ->
                method.getName().equals("invoke") ? supplier.get() : objectMethod(proxy, method, args));
    }
    private static Object function1(Function<Object, Object> function) {
        Class<?> type = type("kotlin.jvm.functions.Function1");
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) ->
                method.getName().equals("invoke") ? function.apply(args[0]) : objectMethod(proxy, method, args));
    }
    private static Object objectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> "ManhuntNativeControl";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> throw new IllegalStateException("Unsupported Kotlin callback: " + method);
        };
    }
    private static Class<?> type(String name) {
        try { return Class.forName(name); }
        catch (ClassNotFoundException e) { throw new IllegalStateException("Missing Bingo API type " + name, e); }
    }
    private static void invoke(String owner, String method, Class<?>[] types, Object... args) {
        try { type(owner).getDeclaredMethod(method, types).invoke(null, args); }
        catch (InvocationTargetException e) { throw new IllegalStateException("Bingo native control failed: " + method, e.getCause()); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported Bingo control: " + method, e); }
    }
}
