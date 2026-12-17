package net.quantum.dungeons.scoring;

import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Sala;

/** Puntuación estilo Hypixel (~300): Habilidad + Exploración + Velocidad + Bonus. */
public final class Puntuacion {
    private Puntuacion() {}

    /** {habilidad, exploracion, velocidad, bonus, total} */
    public static int[] calcular(Instancia in) {
        int total = 0, limpias = 0;
        for (Sala s : in.salas.values()) { if (s.tipo == Sala.Tipo.SECRETO) continue; total++; if (s.estado == Sala.Estado.LIMPIA) limpias++; }
        int hab = 100 - in.muertes * Cfg.general.penalizacionMuerte - in.fallosPuzle * 8;
        if (in.estado == Instancia.Estado.FIN && !in.jefeMuerto) hab -= 30;
        hab = Math.max(0, Math.min(100, hab));
        double salasPct = total == 0 ? 0 : (double) limpias / total;
        double secPct = in.totalSecretos == 0 ? 1 : Math.min(1, (double) in.secretos / Math.max(1, Math.ceil(in.totalSecretos * 0.8)));
        int exp = (int) Math.round(60 * salasPct + 40 * secPct);
        int seg = in.segundos(), par = in.piso.tiempoPar;
        int vel = seg <= par ? 100 : (int) Math.max(0, 100 - (seg - par) * 100.0 / par);
        if (in.estado != Instancia.Estado.FIN) vel = Math.min(vel, 100);
        int bonus = Math.min(24, (in.minibossMuerto ? 5 : 0) + Math.min(7, in.kills / 6) + (in.jefeMuerto ? 5 : 0) + Math.min(5, in.criptas) + (in.mimicMuerto ? 2 : 0));
        // terminar rápido sin explorar no da S+: la velocidad no cuenta entera si no se exploró
        if (salasPct < 0.8) vel = (int) (vel * salasPct);
        return new int[]{hab, exp, vel, bonus, hab + exp + vel + bonus};
    }

    static final String ORDEN = "D C B A S S+";
    public static String limitar(String r, String max) {
        if (max == null || max.isEmpty()) return r;
        java.util.List<String> o = java.util.List.of(ORDEN.split(" "));
        return o.indexOf(r) > o.indexOf(max) && o.contains(max) ? max : r;
    }
    public static String rango(int pts) {
        String r = "D";
        for (Cfg.Rango x : Cfg.recompensas.rangos) if (pts >= x.minimo) { r = x.rango; break; }
        return r;
    }
    public static String color(String rango) {
        for (Cfg.Rango x : Cfg.recompensas.rangos) if (x.rango.equals(rango)) return x.color.replace('&', '§');
        return "§7";
    }

    static String barra(int v) {
        int n = Math.max(0, Math.min(10, v / 10));
        return (v >= 80 ? "§a" : v >= 50 ? "§e" : "§c") + "▮".repeat(n) + "§8" + "▮".repeat(10 - n);
    }
    public static void mostrar(ServerPlayerEntity p, Instancia in, int[] pts, String rango) {
        int seg = in.segundos();
        String c = color(rango);
        Txt.raw(p, "&8&m                                                  ");
        Txt.raw(p, "   " + (in.victoria ? "&6&l" + Txt.TROFEO + " EXPEDICIÓN COMPLETADA" : "&c&l" + Txt.CRUZ + " EXPEDICIÓN FALLIDA") + " &8· &5" + in.piso.nombre);
        Txt.raw(p, "   &7Dificultad: " + in.dificultad.color() + in.dificultad.nombre() + " &8· &7Tiempo: &f" + String.format("%02d:%02d", seg / 60, seg % 60) + " &8/ &7" + in.piso.tiempoPar / 60 + " min");
        Txt.raw(p, "");
        Txt.raw(p, "   &c" + Txt.ESPADAS + " Habilidad    " + barra(pts[0]) + " &f" + pts[0] + " &8(muertes " + in.muertes + " · puzles fallados " + in.fallosPuzle + ")");
        Txt.raw(p, "   &b" + Txt.LUPA + " Exploración  " + barra(pts[1]) + " &f" + pts[1] + " &8(secretos " + in.secretos + "/" + in.totalSecretos + " · puzles " + in.puzlesResueltos + ")");
        Txt.raw(p, "   &e" + Txt.RELOJ + " Velocidad    " + barra(pts[2]) + " &f" + pts[2]);
        Txt.raw(p, "   &d" + Txt.ESTRELLA + " Bonus        &f+" + pts[3] + " &8(enemigos " + in.kills + " · criptas " + in.criptas + (in.mimicMuerto ? " · mimic" : "") + (in.minibossMuerto ? " · miniboss" : "") + ")");
        Txt.raw(p, "");
        Txt.raw(p, "   &7Puntuación &f&l" + pts[4] + "   &7Rango " + c + "&l&n" + rango + "&r" + (rango.startsWith("S") ? "  &6&l✦ ¡EXCELENTE! ✦" : ""));
        Txt.raw(p, "&8&m                                                  ");
    }
}
