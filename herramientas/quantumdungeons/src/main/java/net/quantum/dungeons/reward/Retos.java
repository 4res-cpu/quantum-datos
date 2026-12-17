package net.quantum.dungeons.reward;

import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.*;

/** Retos diarios y semanales: iguales para todo el servidor (se generan a partir de la fecha). */
public final class Retos {
    public record Reto(String clave, String texto, String piso, String tipo, int meta, long esencia) {}
    static final ZoneId ZONA = ZoneId.of("America/Bogota");

    static List<FloorDef> pisos(int maxOrden) {
        List<FloorDef> l = new ArrayList<>();
        for (FloorDef f : Cfg.PISOS.values()) if (!f.master && f.orden <= maxOrden) l.add(f);
        l.sort(Comparator.comparingInt(f -> f.orden));
        return l;
    }

    static Reto crear(String clave, long semilla, boolean semanal) {
        Random r = new Random(semilla);
        List<FloorDef> l = pisos(semanal ? 15 : 7);
        if (l.isEmpty()) return null;
        FloorDef f = l.get(r.nextInt(l.size()));
        String[] tipos = {"completar", "rango", "secretos", "criptas", "dificultad"};
        String t = tipos[r.nextInt(tipos.length)];
        int meta; String txt;
        switch (t) {
            case "rango" -> { meta = semanal ? 2 : 1; txt = "Completa " + f.nombre + " con rango " + (semanal ? "S" : "A") + " o mejor"; }
            case "secretos" -> { meta = semanal ? 8 : 4; txt = "Encuentra " + meta + " secretos en " + f.nombre; }
            case "criptas" -> { meta = semanal ? 5 : 3; txt = "Purifica " + meta + " criptas en " + f.nombre; }
            case "dificultad" -> { meta = semanal ? 3 : 2; txt = "Completa " + f.nombre + " en dificultad " + (semanal ? "Pesadilla" : "Difícil") + " o mayor"; }
            default -> { meta = 1; txt = "Completa " + f.nombre; }
        }
        return new Reto(clave, txt, f.id, t, meta, semanal ? 600 : 150);
    }

    public static Reto diario() {
        LocalDate d = LocalDate.now(ZONA);
        return crear("d-" + d, d.toEpochDay() * 31 + 7, false);
    }
    public static Reto semanal() {
        LocalDate d = LocalDate.now(ZONA);
        int sem = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), an = d.get(IsoFields.WEEK_BASED_YEAR);
        return crear("s-" + an + "-" + sem, an * 100L + sem, true);
    }

    static final List<String> NIVELES = List.of("exploracion", "normal", "dificil", "pesadilla", "cuantica");
    static final List<String> RANGOS = List.of("D", "C", "B", "A", "S", "S+");

    static boolean cumple(Reto r, Instancia in, String rango) {
        if (r == null || !in.piso.id.equals(r.piso())) return false;
        return switch (r.tipo()) {
            case "rango" -> RANGOS.indexOf(rango) >= (r.meta() == 2 ? 4 : 3);
            case "secretos" -> in.secretos >= r.meta();
            case "criptas" -> in.criptas >= r.meta();
            case "dificultad" -> NIVELES.indexOf(in.dificultad.id()) >= r.meta();
            default -> true;
        };
    }

    /** Se llama al ganar una expedición. */
    public static void revisar(ServerPlayerEntity p, Perfil pf, Instancia in, String rango) {
        for (Reto r : new Reto[]{diario(), semanal()}) {
            if (r == null || pf.retos.contains(r.clave()) || !cumple(r, in, rango)) continue;
            pf.retos.add(r.clave());
            while (pf.retos.size() > 40) pf.retos.remove(pf.retos.iterator().next());
            pf.esencias.merge(net.quantum.dungeons.gear.Migracion.esenciaDePiso(r.piso()), r.esencia(), Long::sum);
            net.quantum.dungeons.progression.Creditos.ganar(pf, r.esencia() * 2, "Reto completado: " + r.texto());
            Txt.title(p, "§6§l¡RETO COMPLETADO!", "§7" + r.texto(), 60);
            Txt.msg(p, "&6" + Txt.TROFEO + " Reto " + (r.clave().startsWith("d") ? "diario" : "semanal") + " completado: &f" + r.texto() + " &8· &d+" + r.esencia() + " Esencia &8· &6+" + net.quantum.dungeons.progression.Creditos.fmt(r.esencia() * 2));
        }
    }

    public static void mostrar(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Txt.raw(p, "&8&m        &r &6" + Txt.TROFEO + " &e&lRetos de mazmorras &8&m        ");
        for (Reto r : new Reto[]{diario(), semanal()}) {
            if (r == null) continue;
            boolean ok = pf.retos.contains(r.clave());
            Txt.raw(p, " " + (r.clave().startsWith("d") ? "&bDiario" : "&dSemanal") + " &8· " + (ok ? "&a✔ &7&m" : "&f") + r.texto() + (ok ? "" : " &8· &d+" + r.esencia() + " Esencia"));
        }
    }
}
