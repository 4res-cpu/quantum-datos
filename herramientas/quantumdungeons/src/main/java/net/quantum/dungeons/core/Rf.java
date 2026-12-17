package net.quantum.dungeons.core;

import java.lang.reflect.Method;

/** Acceso tolerante a la API Kotlin de Cobblemon (getters) sin atarse a firmas exactas al compilar. */
public final class Rf {
    private Rf() {}
    public static Object call(Object o, String name, Object... args) {
        if (o == null) return null;
        try {
            for (Method m : o.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == args.length) { m.setAccessible(true); return m.invoke(o, args); }
            }
        } catch (Throwable ignored) {}
        return null;
    }
    public static double num(Object o, String name, double def) {
        Object r = call(o, name);
        return r instanceof Number n ? n.doubleValue() : def;
    }
    public static String str(Object o, String name, String def) {
        Object r = call(o, name);
        return r == null ? def : r.toString();
    }
    /** Pokemon.getStat(Stats.X) por reflexión. */
    public static double stat(Object pokemon, String stat, double def) {
        try {
            Class<?> c = Class.forName("com.cobblemon.mod.common.api.pokemon.stats.Stats");
            Object st = c.getField(stat).get(null);
            for (Method m : pokemon.getClass().getMethods()) {
                if (m.getName().equals("getStat") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(st)) {
                    Object r = m.invoke(pokemon, st);
                    if (r instanceof Number n) return n.doubleValue();
                }
            }
        } catch (Throwable ignored) {}
        return def;
    }
}
