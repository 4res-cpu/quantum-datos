package net.quantum.dungeons.gear;

import java.util.*;

/**
 * Encantamientos de mazmorra (recurso virtual: se desbloquean como recompensa y se aplican en la forja).
 * Tres niveles de categoría: básicos, avanzados y especiales. Todos tienen tope: nada de daño infinito,
 * inmunidad permanente ni recarga cero (ver TOPES).
 */
public final class Encantamientos {
    private Encantamientos() {}
    public static class Def {
        public final String id, nombre, categoria, texto;
        public final int maximo;
        /** Estadística que sube y cuánto por nivel; mult = true multiplica la estadística (porcentaje sobre el valor). */
        public final Stat stat; public final double porNivel; public final boolean mult;
        Def(String id, String nombre, String categoria, int maximo, Stat stat, double porNivel, boolean mult, String texto) {
            this.id = id; this.nombre = nombre; this.categoria = categoria; this.maximo = maximo; this.stat = stat; this.porNivel = porNivel; this.mult = mult; this.texto = texto;
        }
    }
    public static final Map<String, Def> DEFS = new LinkedHashMap<>();
    static void d(Def x) { DEFS.put(x.id, x); }
    static {
        d(new Def("filo_espectral", "Filo espectral", "basico", 3, Stat.DANIO_FISICO, 0.05, true, "+5% de daño físico por nivel."));
        d(new Def("vitalidad", "Vitalidad", "basico", 3, Stat.VIDA, 2, false, "+2 de vida por nivel."));
        d(new Def("restauracion", "Restauración", "basico", 3, Stat.REGENERACION, 0.3, false, "+0,3 de regeneración por nivel."));
        d(new Def("resonancia_critica", "Resonancia crítica", "avanzado", 3, Stat.PROB_CRITICO, 0.03, false, "+3% de probabilidad de crítico por nivel."));
        d(new Def("perforacion", "Perforación", "avanzado", 3, Stat.FUERZA, 0.04, false, "+4% de fuerza por nivel."));
        d(new Def("conductividad", "Conductividad", "avanzado", 3, Stat.DANIO_ELEMENTAL, 0.06, true, "+6% de daño elemental por nivel."));
        d(new Def("proteccion_ancestral", "Protección ancestral", "avanzado", 3, Stat.DEFENSA, 3, false, "+3 de defensa por nivel."));
        d(new Def("sobrecarga_elemental", "Sobrecarga elemental", "especial", 2, Stat.REDUCCION_RECARGA, 0.05, false, "-5% de recarga por nivel en la habilidad del arma."));
    }
    /** Topes de los totales (aplicados tras sumar todo). */
    public static final Map<Stat, Double> TOPES = Map.of(Stat.PROB_CRITICO, 0.60, Stat.REDUCCION_RECARGA, 0.35, Stat.ROBO_VIDA, 0.15, Stat.VELOCIDAD, 0.40);

    public static Def get(String id) { return DEFS.get(id); }
    /** Encantamientos de una categoría: 0 básico, 1 avanzado, 2 especial. */
    public static List<Def> deNivel(int n) {
        String c = n == 0 ? "basico" : n == 1 ? "avanzado" : "especial";
        List<Def> l = new ArrayList<>(); for (Def d : DEFS.values()) if (d.categoria.equals(c)) l.add(d); return l;
    }
    /** Huecos de encantamiento según rareza: 1/1/2/2/3/3. */
    public static int huecos(Rareza r) { return 1 + r.ordinal() / 2; }

    public static void aplicar(Pieza p, Equipo.Totales t) {
        for (var e : p.encantos.entrySet()) {
            Def d = get(e.getKey());
            if (d == null) continue;
            int n = Math.max(0, Math.min(d.maximo, e.getValue()));
            if (d.mult) t.v.computeIfPresent(d.stat, (k, v) -> v * (1 + d.porNivel * n));
            else t.sumar(d.stat, d.porNivel * n);
        }
        for (var e : TOPES.entrySet()) t.v.computeIfPresent(e.getKey(), (k, v) -> Math.min(v, e.getValue()));
    }
    /** null si se puede aplicar; si no, el motivo. */
    public static String puede(Pieza p, String id, int nivel, int desbloqueado) {
        Def d = get(id);
        if (d == null) return "Encantamiento desconocido.";
        if (nivel < 1 || nivel > d.maximo) return "Nivel no válido.";
        if (desbloqueado < nivel) return "Aún no has desbloqueado " + d.nombre + " " + romano(nivel) + ".";
        int actual = p.encanto(id);
        if (actual >= nivel) return "El arma ya tiene ese nivel.";
        if (actual == 0 && p.encantos.size() >= huecos(p.rar())) return "El arma no tiene huecos libres (" + huecos(p.rar()) + ").";
        if (d.categoria.equals("especial") && actual == 0 && p.encantos.keySet().stream().anyMatch(x -> get(x) != null && get(x).categoria.equals("especial"))) return "Solo cabe un encantamiento especial por arma.";
        return null;
    }
    public static String romano(int n) { return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n); }; }
}
