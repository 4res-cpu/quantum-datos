package net.quantum.dungeons.reward;

import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.gear.Catalogo;
import net.quantum.dungeons.gear.Equipo;
import net.quantum.dungeons.gear.Rareza;
import net.quantum.dungeons.gui.Menu;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.util.*;

/**
 * Medidor de suerte (RNG) por jugador y piso, al estilo de Hypixel:
 * - eliges un arma del piso como objetivo;
 * - cada victoria suma tus puntos al progreso (visible);
 * - la probabilidad de que el objetivo aparezca en tu cofre sube con el progreso;
 * - al llegar al umbral está garantizado, y el progreso solo se vacía cuando reclamas el cofre que lo lleva.
 * El medidor nunca cambia tu rango ni qué cofres puedes abrir: solo añade el objetivo a uno que ya podías abrir.
 */
public final class Medidor {
    private Medidor() {}
    public static class Estado {
        public String objetivo = "";
        public double progreso;
        public int intentos;
        public long actualizado;
    }
    /** Configuración (rng.json → medidor). */
    public static class Config {
        public Map<String, Integer> umbral = new LinkedHashMap<>(Map.of("f1", 2000, "f2", 2600, "f3", 3200));
        /** Probabilidad base por victoria con el medidor vacío; con el medidor casi lleno se multiplica por (1 + subida). */
        public Map<String, Double> base = new LinkedHashMap<>(Map.of("f1", 0.02, "f2", 0.015, "f3", 0.01));
        public double subida = 3.0;
        public Map<String, String> rareza = new LinkedHashMap<>(Map.of("f1", "legendario", "f2", "legendario", "f3", "mitico"));
    }
    static Config cfg() { Config c = net.quantum.dungeons.gear.Drops.R.medidor; return c == null ? new Config() : c; }
    public static boolean tiene(String piso) { return cfg().umbral.containsKey(piso); }

    public static Estado estado(Perfil pf, String piso) {
        Estado e = pf.medidores.computeIfAbsent(piso, k -> new Estado());
        if (e.objetivo == null || e.objetivo.isEmpty() || Catalogo.get(e.objetivo) == null) e.objetivo = objetivoPorDefecto(pf, piso);
        return e;
    }
    public static List<Catalogo.Def> armasDe(String piso) {
        List<Catalogo.Def> l = new ArrayList<>();
        for (Catalogo.Def d : Catalogo.D.objetos.values()) if (d.arma() && d.piso.equals(piso)) l.add(d);
        return l;
    }
    static String objetivoPorDefecto(Perfil pf, String piso) {
        List<Catalogo.Def> l = armasDe(piso);
        for (Catalogo.Def d : l) if (d.clase.equals(pf.clase)) return d.id;
        return l.isEmpty() ? "" : l.get(0).id;
    }
    public static int umbral(String piso) { return cfg().umbral.getOrDefault(piso, 0); }
    /** Probabilidad de que el objetivo salga en esta victoria (1 si está lleno). Función pura: la usan las pruebas. */
    public static double probabilidad(double progreso, int umbral, double base, double subida) { return net.quantum.dungeons.gear.Reglas.probabilidad(progreso, umbral, base, subida); }
    /** Suma la victoria y decide si el objetivo sale. No reinicia el progreso: eso pasa al reclamar (cobrar). */
    public static String tirar(Perfil pf, String piso, int puntos, Random r) {
        if (!tiene(piso)) return null;
        Estado e = estado(pf, piso);
        if (e.objetivo.isEmpty()) return null;
        e.progreso = Math.min(umbral(piso), e.progreso + Math.max(0, puntos));
        e.intentos++; e.actualizado = System.currentTimeMillis();
        Datos.marcar();
        double p = probabilidad(e.progreso, umbral(piso), cfg().base.getOrDefault(piso, 0.01), cfg().subida);
        return r.nextDouble() < p ? e.objetivo : null;
    }
    public static Rareza rareza(String piso) { return Rareza.de(cfg().rareza.getOrDefault(piso, "legendario")); }
    public static void cobrar(Perfil pf, String piso) {
        Estado e = estado(pf, piso);
        Equipo.registro(pf, "medidor RNG " + piso + " cobrado (" + e.objetivo + ", " + (int) e.progreso + " pts, " + e.intentos + " intentos)");
        e.progreso = 0; e.intentos = 0; e.actualizado = System.currentTimeMillis();
        Datos.marcar();
    }

    public static String barra(double prog, int umbral) {
        int n = umbral <= 0 ? 0 : (int) Math.round(20 * Math.min(1, prog / umbral));
        return "§a" + "|".repeat(n) + "§8" + "|".repeat(20 - n);
    }
    public static void menu(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu("§dMedidor RNG", 3).marco(Items.BLACK_STAINED_GLASS_PANE);
        int slot = 11;
        for (String piso : List.of("f1", "f2", "f3")) {
            if (!tiene(piso)) continue;
            Estado e = estado(pf, piso);
            Catalogo.Def d = Catalogo.get(e.objetivo);
            int u = umbral(piso);
            double pr = probabilidad(e.progreso, u, cfg().base.getOrDefault(piso, 0.01), cfg().subida);
            String np = switch (piso) { case "f1" -> "Piso 1"; case "f2" -> "Piso 2"; default -> "Piso 3"; };
            var ic = d == null ? Menu.icono(Items.BARRIER, "§7" + np + ": sin armas") : Menu.icono(d.pila(), "§d" + np + " §8· " + rareza(piso).color + d.nombre,
                "§7Progreso: " + barra(e.progreso, u) + " §f" + (int) e.progreso + "§7/§f" + u,
                "§7Probabilidad en tu próxima victoria: §f" + String.format(Locale.ROOT, "%.1f", pr * 100) + "%",
                "§7Sale como " + rareza(piso).color + rareza(piso).nombre + " §7en tu mejor cofre disponible.",
                "§7Al llegar al máximo está §agarantizado§7.",
                "§8No cambia tu rango ni los cofres que puedes abrir.",
                "", "§eClic: siguiente objetivo §8· §eclic derecho: anterior", "§8El progreso se conserva.");
            final String fp = piso;
            m.poner(slot, ic, (pl, der, sh) -> { cambiar(pl, fp, der ? -1 : 1); menu(pl); });
            slot += 2;
        }
        m.poner(22, Menu.icono(Items.ARROW, "§7Volver"), (pl, d, sh) -> net.quantum.dungeons.gear.CofresFinales.pendientes(pl));
        m.abrir(p);
    }
    static void cambiar(ServerPlayerEntity p, String piso, int paso) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Estado e = estado(pf, piso);
        List<Catalogo.Def> l = armasDe(piso);
        if (l.isEmpty()) return;
        int i = 0; for (int k = 0; k < l.size(); k++) if (l.get(k).id.equals(e.objetivo)) i = k;
        Catalogo.Def n = l.get(Math.floorMod(i + paso, l.size()));
        e.objetivo = n.id;
        Datos.marcar();
        Txt.bar(p, "§dObjetivo del medidor: §f" + n.nombre);
    }
}
