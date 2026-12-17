package net.quantum.dungeons.puzzle;

import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Mayor o menor: derrota a los Pokémon en orden de vida máxima (ascendente o descendente). */
public class Orden extends Puzle {
    final List<Enemigo> vivos = new ArrayList<>();
    boolean ascendente;
    public Orden(Sala s) { super(s); ascendente = new Random().nextBoolean(); }
    public String nombre() { return "Mayor o menor"; }
    public String instrucciones() { return "Derrota a los Pokémon en orden de " + (ascendente ? "MENOS a MÁS" : "MÁS a MENOS") + " vida máxima (mira su ❤)."; }

    public void construir(int cx, int base, int cz, Random r) {
        ascendente = r.nextBoolean();
    }
    @Override public void iniciar(Instancia in) {
        in.avisoTodos("&d" + Txt.ESPADAS + " &f" + nombre() + ": &7" + instrucciones());
        Random r = new Random();
        List<Double> hps = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            FloorDef.EnemyDef d = in.elegirEnemigo();
            BlockPos p = !s.spawns.isEmpty() ? s.spawns.get(i % s.spawns.size()) : s.centro().up();
            Enemigo e = in.generarEnemigo(s, d, p, false);
            if (e == null) continue;
            double hp;
            do { hp = Math.round(e.max * (0.5 + r.nextDouble() * 1.5)); } while (hps.contains(hp));
            hps.add(hp);
            e.max = e.hp = hp; e.puzle = true; e.danio *= 0.5;
            in.etiqueta(e);
            vivos.add(e);
        }
    }
    @Override public void muerte(Instancia in, Enemigo e) {
        if (terminado || !vivos.contains(e)) return;
        double esperado = ascendente ? vivos.stream().mapToDouble(x -> x.max).min().orElse(e.max) : vivos.stream().mapToDouble(x -> x.max).max().orElse(e.max);
        vivos.remove(e);
        if (e.max != esperado) {
            for (Enemigo x : new ArrayList<>(vivos)) { x.hp = x.max; in.etiqueta(x); }
            fallar(in, "orden incorrecto.");
            return;
        }
        if (vivos.isEmpty()) resolver(in, null);
        else in.avisoTodos("&a" + Txt.CHECK + " &7Bien. Quedan " + vivos.size() + ".");
    }
}
