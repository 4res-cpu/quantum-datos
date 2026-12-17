package net.quantum.dungeons.gear;

import java.util.*;

/**
 * Reglas puras del RPG (sin Minecraft): las usan el servidor y las pruebas automáticas (tests/RpgSmoke.java),
 * así lo que se prueba es exactamente lo que corre en el servidor.
 */
public final class Reglas {
    private Reglas() {}
    public static final int MAX_ESTRELLAS = 5;

    /** 0–5 estrellas: +0/12/24/36/48/60 % solo a las estadísticas principales. */
    public static double multEstrellas(int e) { return 1 + 0.12 * Math.max(0, Math.min(MAX_ESTRELLAS, e)); }

    /** Probabilidad del objetivo del medidor RNG en una victoria; 1 al llegar al umbral. */
    public static double probabilidad(double progreso, int umbral, double base, double subida) {
        if (umbral <= 0) return 0;
        if (progreso >= umbral) return 1;
        return Math.min(1, base * (1 + subida * Math.max(0, progreso) / umbral));
    }

    /** Un nivel de cofre (0 = madera … 5 = astral) solo se abre con un rango igual o superior. */
    public static boolean cofreDisponible(int rangoIdx, int nivelIdx) { return rangoIdx >= nivelIdx; }

    /** Coste de la siguiente estrella: {esencia, CE}; null si ya tiene el máximo. */
    public static long[] costoEstrella(int estrellas, int[] esencia, int[] ce, double factor) {
        if (estrellas >= MAX_ESTRELLAS) return null;
        int n = Math.max(0, estrellas);
        return new long[]{Math.round(esencia[Math.min(n, esencia.length - 1)] * factor), Math.round(ce[Math.min(n, ce.length - 1)] * factor)};
    }

    /**
     * Esencia devuelta al reciclar: la de la rareza más la mitad de la esencia gastada en sus estrellas.
     * Así subir estrellas para reciclar siempre pierde esencia (no hay bucle de ganancia).
     */
    public static long rendimiento(int esenciaRareza, int estrellas, int[] esenciaEstrella, double factor, double reciclaje) {
        double invertido = 0;
        for (int k = 0; k < Math.min(MAX_ESTRELLAS, Math.max(0, estrellas)); k++) invertido += Math.round(esenciaEstrella[Math.min(k, esenciaEstrella.length - 1)] * factor);
        return Math.max(1, Math.round((esenciaRareza + 0.5 * invertido) * reciclaje));
    }

    /** Junta las propiedades base del jefe con las de la forma; las claves de la forma sustituyen a las de la base. */
    public static String combinar(String base, String forma) {
        Set<String> claves = new HashSet<>();
        for (String t : forma.trim().split("\\s+")) if (t.contains("=")) claves.add(t.substring(0, t.indexOf('=')));
        StringBuilder b = new StringBuilder();
        if (base != null) for (String t : base.trim().split("\\s+")) {
            if (t.isEmpty() || (t.contains("=") && claves.contains(t.substring(0, t.indexOf('='))))) continue;
            b.append(t).append(' ');
        }
        return b.append(forma.trim()).toString().trim();
    }

    /**
     * Piezas de armadura que cuentan para los bonos de conjunto. Cada pieza es {hueco, tipo, conjunto, uid}:
     * solo cuenta si está en su hueco, una vez por uid y una por hueco (una copia duplicada no suma dos veces).
     */
    public static java.util.Map<String, Integer> contarConjuntos(java.util.List<String[]> piezas) {
        java.util.Map<String, Integer> m = new java.util.TreeMap<>();
        java.util.Set<String> uids = new java.util.HashSet<>(), huecos = new java.util.HashSet<>();
        for (String[] p : piezas) {
            if (p == null || p.length < 4 || p[0] == null || !p[0].equals(p[1]) || p[3] == null) continue;
            if (!uids.add(p[3]) || !huecos.add(p[0])) continue;
            if (p[2] != null && !p[2].isEmpty()) m.merge(p[2], 1, Integer::sum);
        }
        return m;
    }
}
