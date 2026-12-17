package net.quantum.dungeons.gear;

import java.util.*;

/**
 * Identidad de un arma (u orbe) concreta. El objeto físico solo lleva su uid, la versión y la firma:
 * las estadísticas, la rareza, las estrellas, los encantamientos y el origen viven aquí, en el registro del servidor,
 * así que viajan con el objeto aunque se guarde, se venda o se intercambie.
 */
public class Pieza {
    public String uid = UUID.randomUUID().toString();
    public String def;
    public String rareza;
    public Map<String, Double> stats = new LinkedHashMap<>();
    public int estrellas;
    public String origen = "";
    public long fecha = System.currentTimeMillis();
    public boolean bloqueada;
    /** Versión del objeto físico: sube al entrar en una expedición; las copias con otra versión dejan de valer. */
    public int ver;
    /** Encantamientos aplicados: id -> nivel. */
    public Map<String, Integer> encantos = new LinkedHashMap<>();
    /** Último jugador que la tuvo (uuid) y cuándo se vio. */
    public String dueno = "";
    public long visto;
    /** Reciclada, vendida al sistema o anulada por duplicado: ya no existe como arma. */
    public boolean retirada;
    public String motivoRetiro = "";

    public Pieza() {}

    public Catalogo.Def d() { return Catalogo.get(def); }
    public Rareza rar() { return Rareza.de(rareza); }
    public static final int MAX_ESTRELLAS = 5;
    /** Bonificación de las estrellas sobre las estadísticas principales: 0/12/24/36/48/60 %. */
    public static double multEstrellas(int e) { return Reglas.multEstrellas(e); }
    /** Valor de una estadística con las estrellas aplicadas (solo a las principales; ver Stat.principal). */
    public double valor(Stat s) {
        double v = stats.getOrDefault(s.id, 0.0);
        return s.principal ? v * multEstrellas(estrellas) : v;
    }
    /** Calidad de la tirada: 0 (mínimo) a 100 (máximo), relativa a la rareza de la pieza. */
    public int calidad() {
        Catalogo.Def d = d();
        if (d == null || d.stats.isEmpty()) return 100;
        double m = rar().mult, t = 0; int n = 0;
        for (var e : d.stats.entrySet()) {
            double[] r = e.getValue(); Double v = stats.get(e.getKey());
            if (v == null) continue;
            double a = r[0] * m, b = r[1] * m;
            t += b - a <= 0 ? 1 : Math.max(0, Math.min(1, (v - a) / (b - a))); n++;
        }
        return n == 0 ? 100 : (int) Math.round(100 * t / n);
    }
    public String nombre() {
        Catalogo.Def d = d();
        return rar().color + (d == null ? def : d.nombre) + (estrellas > 0 ? " §e" + "★".repeat(estrellas) : "");
    }
    public int encanto(String id) { return encantos.getOrDefault(id, 0); }

    /** Crea una pieza nueva tirando sus estadísticas en el servidor (rareza de la propia definición). */
    public static Pieza tirar(Catalogo.Def d, Random r, String origen) { return tirar(d, Rareza.de(d.rareza), r, origen); }

    /** Crea una pieza de la rareza indicada: los rangos base del catálogo se multiplican por la rareza. */
    public static Pieza tirar(Catalogo.Def d, Rareza ra, Random r, String origen) {
        Pieza p = new Pieza();
        p.def = d.id; p.rareza = ra.id; p.origen = origen == null ? "" : origen;
        for (var e : d.stats.entrySet()) {
            Stat s = Stat.de(e.getKey());
            double m = s != null && s.principal ? ra.mult : 1 + (ra.mult - 1) * 0.35;
            double a = e.getValue()[0] * m, b = e.getValue()[1] * m;
            double v = a + (b - a) * r.nextDouble();
            p.stats.put(e.getKey(), s != null && s.porcentaje ? Math.round(v * 1000) / 1000.0 : Math.round(v * 10) / 10.0);
        }
        return p;
    }
    /** Igual que tirar, pero fijando la calidad (0..1) en lugar de tirarla: para migraciones. */
    public static Pieza conCalidad(Catalogo.Def d, Rareza ra, double q, String origen) {
        Pieza p = tirar(d, ra, new Random(0), origen);
        for (var e : d.stats.entrySet()) {
            Stat s = Stat.de(e.getKey());
            double m = s != null && s.principal ? ra.mult : 1 + (ra.mult - 1) * 0.35;
            double a = e.getValue()[0] * m, b = e.getValue()[1] * m, v = a + (b - a) * Math.max(0, Math.min(1, q));
            p.stats.put(e.getKey(), s != null && s.porcentaje ? Math.round(v * 1000) / 1000.0 : Math.round(v * 10) / 10.0);
        }
        return p;
    }
}
