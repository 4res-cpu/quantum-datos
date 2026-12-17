package net.quantum.dungeons.reward;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

/** Recompensas por rango: transaccionales (una sola vez por expedición y jugador) y configurables por comandos. */
public final class Recompensas {
    private Recompensas() {}
    /** Último resultado de cada jugador, para la pantalla de resultados. */
    public static class Resultado { public String piso, rango; public int[] puntos; public boolean victoria; public long xp, esencia; public java.util.List<net.minecraft.item.ItemStack> objetos = new java.util.ArrayList<>(); public boolean primera; }
    public static final java.util.Map<java.util.UUID, Resultado> ULTIMO = new java.util.HashMap<>();

    public static void dar(ServerPlayerEntity p, Instancia in, int puntos, String rango, boolean victoria) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        String clave = in.runId.toString();
        if (!pf.reclamadas.add(clave)) return; // idempotente: nunca se paga dos veces la misma expedición
        if (pf.reclamadas.size() > 300) pf.reclamadas.remove(pf.reclamadas.iterator().next());
        String piso = in.piso.id;
        int seg = in.segundos();
        pf.partidas++;
        pf.enemigos += in.kills;
        long xp = (long) (in.piso.xp * (victoria ? 1 : 0.3) * (0.5 + puntos / 300.0) * in.xpMult * in.dificultad.botin());
        pf.xp += xp;
        String cl = in.clases.getOrDefault(p.getUuid(), "asesino");
        pf.xpClase.merge(cl, xp, Long::sum);
        Resultado res = new Resultado(); res.piso = in.piso.nombre; res.rango = rango; res.victoria = victoria; res.puntos = net.quantum.dungeons.scoring.Puntuacion.calcular(in); res.xp = xp;
        ULTIMO.put(p.getUuid(), res);
        // esencia del piso (Espectral, Silvestre o Telúrica): una tercera parte si no hubo victoria
        String tipoEs = net.quantum.dungeons.gear.Migracion.esenciaDePiso(piso);
        long es = (long) (Botin.esencia(rango, in.piso.master) * in.dificultad.botin()) / (victoria ? 1 : 3);
        if (es > 0) pf.esencias.merge(tipoEs, es, Long::sum);
        res.esencia = es;
        // Créditos de Expedición por completar (solo con victoria; los enemigos ya dan los suyos)
        long ce = 0;
        if (victoria) {
            ce = Math.round((10 + 8 * net.quantum.dungeons.gear.CofresFinales.rangoIdx(rango)) * net.quantum.dungeons.gear.CofresFinales.multPiso(piso) * in.dificultad.botin());
            net.quantum.dungeons.progression.Creditos.ganar(pf, ce, "Victoria en " + in.piso.nombre + " (" + rango + ")");
        }
        if (victoria) {
            boolean primera = !pf.completados.containsKey(piso);
            pf.completados.merge(piso, 1, Integer::sum);
            pf.jefesDerrotados.merge(in.piso.jefe == null ? piso : in.piso.jefe, 1, Integer::sum);
            if (puntos > pf.mejorPuntuacion.getOrDefault(piso, 0)) pf.mejorPuntuacion.put(piso, puntos);
            if (seg < pf.mejorTiempo.getOrDefault(piso, Integer.MAX_VALUE)) pf.mejorTiempo.put(piso, seg);
            if (primera) { for (String c : Cfg.recompensas.primeraVez) ejecutar(c, p, in); Txt.msg(p, "&6" + Txt.ESTRELLA + " ¡Primera vez que completas &f" + in.piso.nombre + "&6!"); }
            for (Cfg.Rango r : Cfg.recompensas.rangos) if (r.rango.equals(rango)) { for (String c : r.comandos) ejecutar(c, p, in); break; }
            res.primera = primera;
            for (net.minecraft.item.ItemStack st : Botin.tirar(rango, in.piso.master, primera ? 2 : 1)) {
                res.objetos.add(st.copy());
                if (!p.getInventory().insertStack(st)) p.dropItem(st, false);
            }
            Retos.revisar(p, pf, in, rango);
            // el equipo de mazmorra sale de los cofres finales (personales, se reclaman en la sala del jefe o con /dungeons cofres)
            net.quantum.dungeons.gear.CofresFinales.generar(p, in, rango, puntos, primera && piso.equals("entrada"));
            Txt.msg(p, "&f" + Txt.REGALO + " &7Recompensa de rango " + cofre(rango) + "&7: &f" + res.objetos.size() + " objetos &8· &d+" + es + " Esencia " + tipoEs + " &8· &6+" + net.quantum.dungeons.progression.Creditos.fmt(ce));
        }
        pf.historial.add(0, (victoria ? "✔ " : "✘ ") + in.piso.nombre + " · " + rango + " · " + puntos + " pts · " + String.format("%02d:%02d", seg / 60, seg % 60));
        while (pf.historial.size() > 15) pf.historial.remove(pf.historial.size() - 1);
        int antes = Perfil.nivel(pf.xp - xp), ahora = pf.nivel();
        Txt.msg(p, "&b+" + xp + " XP de mazmorra &8(Nivel " + ahora + ")" + (ahora > antes ? " &a&l¡SUBES DE NIVEL!" : ""));
        Datos.guardarPerfiles();
    }

    public static String cofre(String rango) {
        return switch (rango) { case "S+" -> "§5§lCuántico"; case "S" -> "§b§lDiamante"; case "A" -> "§6§lOro"; case "B" -> "§7§lPlata"; case "C" -> "§c§lBronce"; default -> "§fComún"; };
    }

    static void ejecutar(String cmd, ServerPlayerEntity p, Instancia in) {
        MinecraftServer s = QuantumDungeons.server;
        int o = in.piso.orden % 10 + (in.piso.master ? 6 : 0);
        int tokens = 10 + o * 5, dinero = 400 * (o + 1);
        String c = cmd.replace("{jugador}", p.getGameProfile().getName())
            .replace("{tokens3}", "" + tokens * 2).replace("{tokens2}", "" + (int) (tokens * 1.5)).replace("{tokens}", "" + tokens)
            .replace("{dinero3}", "" + dinero * 2).replace("{dinero2}", "" + (int) (dinero * 1.5)).replace("{dinero}", "" + dinero).replace("{mitad}", "" + dinero / 2);
        try { s.getCommandManager().executeWithPrefix(s.getCommandSource().withSilent(), c); } catch (Throwable t) { QuantumDungeons.LOG.warn("[Dungeons] recompensa fallida: {}", c); }
    }
}
