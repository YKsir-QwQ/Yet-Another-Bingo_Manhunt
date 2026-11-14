package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.function.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3d;
import org.joml.Matrix4f;
import me.jfenn.bingo.common.menu.MenuComponent;
import me.jfenn.bingo.common.menu.*;
import me.jfenn.bingo.platform.EntityType;
import me.jfenn.bingo.platform.IDisplayEntity;
import me.jfenn.bingo.platform.ITextDisplayEntity;
import me.jfenn.bingo.platform.text.IText;

/** Calls Bingo's native controls, retaining its permissions, sounds and ready-reset behavior. */
public final class NativeLobbyUi {
    public static final float NATIVE_TEXT_SCALE = 0.7f;
    private static final String MENU = "me.jfenn.bingo.common.menu.";
    private NativeLobbyUi() {}
    public static Object text(Component component) {
        return BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, component.copy());
    }
    public static void button(Object component, Vector3d position, double width, double height,
                              Supplier<Component> label, BooleanSupplier active, boolean publicButton, Consumer<Object> click) {
        button(component, position, width, height, label, active, publicButton, click, java.util.List::of);
    }
    public static void button(Object component, Vector3d position, double width, double height,
                              Supplier<Component> label, BooleanSupplier active, boolean publicButton, Consumer<Object> click,
                              Supplier<java.util.List<Component>> tooltip) {
        button(component, position, width, height, label, active, publicButton, click, tooltip, 0f);
    }
    public static void button(Object component, Vector3d position, double width, double height,
                              Supplier<Component> label, BooleanSupplier active, boolean publicButton, Consumer<Object> click,
                              Supplier<java.util.List<Component>> tooltip, float textScale) {
        tile(component, position, width, height, label, active, publicButton, click, tooltip, textScale, null, null);
    }
    private static void tile(Object component, Vector3d position, double width, double height,
                             Supplier<Component> label, BooleanSupplier active, boolean publicButton, Consumer<Object> click,
                             Supplier<java.util.List<Component>> tooltip, float textScale, String icon, IDisplayEntity.Brightness brightness) {
        if (textScale == 0) textScale = LobbyLayout.TEXT_SCALE;
        Object labelProperty = BingoAccess.call(component, "computedProperty", function0(() -> text(label.get())));
        Object activeProperty = active == null ? new ConstantProperty<>(false) : BingoAccess.call(component, "computedProperty", function0(active::getAsBoolean));
        Object tooltipProperty = BingoAccess.call(component, "computedProperty", function0(() -> tooltip.get().stream().map(NativeLobbyUi::text).toList()));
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
        int defaults = (1 << 8) | (brightness == null ? 1 << 9 : 0) | (publicButton ? 0 : 1 << 12);
        invoke(MENU + "ButtonKt", "registerTileButton$default", new Class<?>[]{type(MENU + "MenuComponent"), Vector3d.class,
                        String.class, type("me.jfenn.bingo.platform.text.IText"), type(MENU + "Property"), float.class,
                        java.util.List.class, type(MENU + "Property"), type(MENU + "Property"), String.class,
                        type("me.jfenn.bingo.platform.IDisplayEntity$Brightness"), double.class, double.class,
                        type("kotlin.jvm.functions.Function1"), type("kotlin.jvm.functions.Function1"), int.class, Object.class},
                component, position, icon, text(label.get()), labelProperty, textScale, null, tooltipProperty, activeProperty, null, brightness,
                width, height, permission, callback, defaults, null);
    }
    /** Match Bingo's reset/defaults and other secondary action buttons. */
    public static void action(Object page, Vector3d position, double width, double height, String icon,
                              Supplier<Component> label, boolean publicButton, Consumer<Object> click, Supplier<java.util.List<Component>> tooltip, float scale) {
        tile(page, position, width, height, label, null, publicButton, click, tooltip, scale, icon, new IDisplayEntity.Brightness(0, 8));
    }
    public static void back(Object page, Vector3d origin, Consumer<Object> click) {
        action(page, new Vector3d(origin).add(-4.1, -2.6, 0), 0.8, 2.4, null,
                () -> Component.literal("⬅"), false, click, java.util.List::of, 3.5f);
    }
    public static void number(Object page, Vector3d position, double width, IntSupplier value, int minimum, IntSupplier maximum,
                              IntFunction<Component> format, IntConsumer change) {
        NumberInputKt.registerNumberInput((MenuComponent) page, position, width, 0.3,
                new DelegatedProperty<>(value::getAsInt, n -> { change.accept(n); return kotlin.Unit.INSTANCE; }),
                new ConstantProperty<>(minimum), new DelegatedProperty<>(maximum::getAsInt, n -> kotlin.Unit.INSTANCE), 1,
                n -> (IText) text(format.apply(n)), null, () -> true, "-", "+", (player, n) -> kotlin.Unit.INSTANCE);
    }
    public static void radio(Object page, Vector3d origin, double width, double height, Component title,
                             java.util.List<Component> options, IntSupplier selected, IntConsumer change) {
        RadioMenuKt.registerRadioMenu((MenuComponent) page, origin, width, height, (IText) text(title),
                options.stream().map(c -> (IText) text(c)).toList(), java.util.List.of(), Math.max(1, Math.min(3, options.size())),
                new DelegatedProperty<>(selected::getAsInt, i -> { change.accept(i); return kotlin.Unit.INSTANCE; }), (player, i) -> kotlin.Unit.INSTANCE);
    }
    public static void label(Object page, Vector3d position, Supplier<Component> label, float scale) {
        ((MenuComponent) page).registerEntity(EntityType.Companion.getTEXT_DISPLAY(), display -> {
            display.setPos(new Vector3d(position)); display.setValue((IText) text(label.get()));
            display.setBillboard(ITextDisplayEntity.Billboard.FIXED); display.setAlignment(ITextDisplayEntity.TextAlignment.CENTER);
            display.setBackground(0); display.setShadow(true); display.setTransformation(new Matrix4f().scale(scale));
            return kotlin.Unit.INSTANCE;
        });
    }
    public static void panel(Object page, Vector3d position, double width, double height) {
        ((MenuComponent) page).registerEntity(EntityType.Companion.getBLOCK_DISPLAY(), display -> {
            display.setPos(new Vector3d(position).add(-width / 2, 0, -0.051)); display.setBlockIdentifier("minecraft:gray_concrete");
            display.setBrightness(new IDisplayEntity.Brightness(0, 8)); display.setTransformation(new Matrix4f().scale((float) width, (float) height, 0.05f));
            return kotlin.Unit.INSTANCE;
        });
    }
    public static void title(Object component, Vector3d position, double width, Component title) {
        invoke(MENU + "TitlePanelKt", "registerTitlePanel$default", new Class<?>[]{type(MENU + "MenuComponent"), Vector3d.class,
                        double.class, double.class, type("me.jfenn.bingo.platform.text.IText"), type(MENU + "Property"),
                        type("me.jfenn.bingo.platform.text.ITextFactory"), int.class, Object.class},
                component, position, width, 0d, text(title), null, null, (1 << 2) | (1 << 4) | (1 << 5), null);
    }
    /** Tile backgrounds retain their selected state, without the native diamond toggle decorations. */
    @SuppressWarnings("unchecked")
    public static void textOnlyButton(Object component, Vector3d position, double width, double height,
                                     Supplier<Component> label, BooleanSupplier active, Consumer<Object> click,
                                     Supplier<java.util.List<Component>> tooltip) {
        textOnlyButton(component, position, width, height, label, active, click, tooltip, 0.4f);
    }
    @SuppressWarnings("unchecked")
    public static void textOnlyButton(Object component, Vector3d position, double width, double height,
                                     Supplier<Component> label, BooleanSupplier active, Consumer<Object> click,
                                     Supplier<java.util.List<Component>> tooltip, float textScale) {
        int start = entityCount(component);
        button(component, position, width, height, label, active, false, click, tooltip, textScale);
        var entities = (java.util.List<Object>) BingoAccess.field(component, "entities");
        // Pinned Bingo registerTileButton creates interaction, background, two toggle glyphs, then caption.
        if (entities.size() - start != 5) throw new IllegalStateException("Unsupported Bingo text button structure");
        entities.subList(start + 2, start + 4).clear();
    }
    public static void iconButton(Object component, Vector3d position, String icon, Component label, Component hint,
                                  BooleanSupplier active, Consumer<Object> click) {
        Object activeProperty = BingoAccess.call(component, "computedProperty", function0(active::getAsBoolean));
        Object labelProperty = BingoAccess.call(component, "computedProperty", function0(() -> text(label)));
        Object callback = function1(player -> {
            try { click.accept(player); }
            catch (RuntimeException e) {
                ServerPlayer target = player(player);
                if (target != null) target.sendSystemMessage(Component.literal("无法修改猎人游戏选项：" + e.getMessage()));
                ManhuntMod.LOG.error("Manhunt lobby option failed", e);
            }
            return BingoAccess.singleton("kotlin.Unit");
        });
        invoke(MENU + "ButtonKt", "registerIconButton$default", new Class<?>[]{type(MENU + "MenuComponent"), Vector3d.class,
                String.class, type("me.jfenn.bingo.platform.text.IText"), type(MENU + "Property"), java.util.List.class,
                type(MENU + "Property"), double.class, double.class, type("kotlin.jvm.functions.Function1"),
                type("kotlin.jvm.functions.Function1"), int.class, Object.class},
                component, position, icon.equals("𖦹") ? "" : icon, text(label), labelProperty,
                java.util.List.of(text(label.copy().withColor(0x55ff55)), text(hint)), activeProperty,
                1.2, 0.7, null, callback, 1 << 8, null);
        if (icon.equals("𖦹")) ((MenuComponent) component).registerEntity(EntityType.Companion.getTEXT_DISPLAY(), display -> {
            display.setPos(new Vector3d(position).add(0, 0.2, 0));
            display.setPitch(0); display.setYaw(0);
            display.setValue((IText) text(ManhuntUiText.dizzyGlyph().withColor(active.getAsBoolean() ? 0 : 0xaaaaaa)));
            display.setBillboard(ITextDisplayEntity.Billboard.FIXED);
            display.setAlignment(ITextDisplayEntity.TextAlignment.CENTER);
            display.setBackground(0); display.setTransformation(new Matrix4f().scale(1.6f));
            return kotlin.Unit.INSTANCE;
        });
    }
    @SuppressWarnings("unchecked")
    public static int entityCount(Object component) { return ((java.util.List<?>) BingoAccess.field(component, "entities")).size(); }
    /** Preserve the original controls in a child, and switch children without reconstructing the lobby. */
    @SuppressWarnings("unchecked")
    public static void branch(Object parent, int from, BooleanSupplier useReplacement, Consumer<Object> build) {
        branch(parent, from, useReplacement, build, false);
    }
    public static void branchWhole(Object parent, BooleanSupplier useReplacement, Consumer<Object> build) {
        branch(parent, 0, useReplacement, build, true);
    }
    @SuppressWarnings("unchecked")
    private static void branch(Object parent, int from, BooleanSupplier useReplacement, Consumer<Object> build, boolean moveListeners) {
        Object original, replacement;
        try {
            Object scope = BingoAccess.call(parent, "getKoinScope");
            var constructor = type(MENU + "MenuComponent").getConstructors()[0];
            original = constructor.newInstance(scope); replacement = constructor.newInstance(scope);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        // Build first: a failed add-on control must leave the original entity list intact.
        build.accept(replacement);
        var entities = (java.util.List<Object>) BingoAccess.field(parent, "entities");
        var transferred = new java.util.ArrayList<>(entities.subList(from, entities.size()));
        ((java.util.List<Object>) BingoAccess.field(original, "entities")).addAll(transferred);
        entities.subList(from, entities.size()).clear();
        if (moveListeners) for (String getter : java.util.List.of("getOnTick", "getOnUpdate", "getOnDespawn")) {
            var oldCallbacks = (java.util.List<Object>) BingoAccess.field(BingoAccess.call(parent, getter), "listeners");
            var callbacks = (java.util.List<Object>) BingoAccess.field(BingoAccess.call(original, getter), "listeners");
            callbacks.addAll(oldCallbacks); oldCallbacks.clear();
        }
        switchChildren(parent, () -> useReplacement.getAsBoolean() ? replacement : original, java.util.List.of(original, replacement));
    }
    public static Object child(Object parent) {
        try { return type(MENU + "MenuComponent").getConstructors()[0].newInstance(BingoAccess.call(parent, "getKoinScope")); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void switchChildren(Object parent, Supplier<Object> choose, java.util.Collection<Object> children) {
        Object[] selected = {null};
        Consumer<Object> select = tracker -> {
            Object next = choose.get();
            if (selected[0] != next) {
                if (selected[0] != null) BingoAccess.call(selected[0], "despawn");
                selected[0] = next; BingoAccess.call(next, "markDirty");
            }
        };
        listen(parent, "getOnTick", tracker -> { select.accept(tracker); BingoAccess.call(selected[0], "tick", tracker); });
        listen(parent, "getOnUpdate", tracker -> { select.accept(tracker); BingoAccess.call(selected[0], "spawn", tracker); });
        listen(parent, "getOnDespawn", unit -> {
            children.forEach(child -> BingoAccess.call(child, "despawn")); selected[0] = null;
        });
    }
    private static void listen(Object component, String getter, Consumer<Object> callback) {
        Object listener = BingoAccess.call(component, getter);
        try {
            listener.getClass().getMethod("invoke", type("kotlin.jvm.functions.Function1")).invoke(listener,
                    function1(value -> { callback.accept(value); return BingoAccess.singleton("kotlin.Unit"); }));
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static ServerPlayer player(Object handle) {
        var runtime = ManhuntRuntime.current();
        return runtime == null ? null : runtime.server.getPlayerList().getPlayer((java.util.UUID) BingoAccess.call(handle, "getUuid"));
    }
    public static Object service(Object component, String className) {
        try {
            Object kclass = type("kotlin.jvm.internal.Reflection").getMethod("getOrCreateKotlinClass", Class.class).invoke(null, type(className));
            return BingoAccess.call(BingoAccess.call(component, "getKoinScope"), "get", kclass, null, null);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static Object callback(Runnable runnable) { return function0(() -> { runnable.run(); return BingoAccess.singleton("kotlin.Unit"); }); }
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
