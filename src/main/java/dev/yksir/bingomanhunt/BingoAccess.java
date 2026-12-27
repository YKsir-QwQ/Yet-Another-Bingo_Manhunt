package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Isolates Bingo's Kotlin-internal, name-mangled JVM methods. Fail loudly on API drift. */
public final class BingoAccess {
    private BingoAccess() {}
    private record MethodKey(Class<?> type, String name) {}
    private static final Map<MethodKey, List<Method>> METHODS = new ConcurrentHashMap<>();
    public static Object field(Object target, String name) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(target); }
            catch (NoSuchFieldException ignored) {}
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
        throw new IllegalStateException("Missing Bingo field: " + target.getClass().getName() + "." + name);
    }
    public static Object call(Object target, String name, Object... args) {
        var candidates = METHODS.computeIfAbsent(new MethodKey(target.getClass(), name), key -> {
            var methods = new ArrayList<Method>();
            for (Method m : target.getClass().getMethods())
                if (m.getName().equals(name) || m.getName().startsWith(name + "$") || m.getName().startsWith(name + "-")) methods.add(m);
            for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass())
                for (Method m : c.getDeclaredMethods())
                    if (m.getName().equals(name) || m.getName().startsWith(name + "$") || m.getName().startsWith(name + "-")) {
                        m.setAccessible(true); if (!methods.contains(m)) methods.add(m);
                    }
            methods.sort(Comparator.comparing(m -> !m.getName().equals(name)));
            return methods;
        });
        for (Method m : candidates) {
            if (m.getParameterCount() != args.length) continue;
            boolean matches = true;
            for (int i = 0; i < args.length; i++) {
                Class<?> type = m.getParameterTypes()[i];
                if (args[i] != null && !box(type).isInstance(args[i])) matches = false;
            }
            if (!matches) continue;
            try { return m.invoke(target, args); }
            catch (InvocationTargetException e) { throw new IllegalStateException("Bingo call failed: " + m, e.getCause()); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
        throw new IllegalStateException("Unsupported Bingo method: " + target.getClass().getName() + "." + name);
    }
    private static Class<?> box(Class<?> c) {
        if (c == int.class) return Integer.class;
        if (c == long.class) return Long.class;
        if (c == boolean.class) return Boolean.class;
        return c;
    }
    public static Object construct(String type, Class<?>[] types, Object... args) {
        try { return Class.forName(type).getConstructor(types).newInstance(args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported Bingo class: " + type, e); }
    }
    /** Kotlin may return either a boxed inline value or its underlying String. */
    public static String teamKeyId(Object key) {
        return key == null ? null : key instanceof String id ? id : (String) call(key, "getId");
    }
    public static Object staticCall(String type, String name) {
        try { return Class.forName(type).getMethod(name).invoke(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static Object staticField(String type, String name) {
        try { return Class.forName(type).getField(name).get(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static Object singleton(String type) { return staticField(type, "INSTANCE"); }
    @SuppressWarnings("unchecked")
    public static List<Object> list(Object target, String property) { return (List<Object>) call(target, property); }
    @SuppressWarnings("unchecked")
    public static Map<Object, Object> map(Object target, String property) { return (Map<Object, Object>) call(target, property); }
}
