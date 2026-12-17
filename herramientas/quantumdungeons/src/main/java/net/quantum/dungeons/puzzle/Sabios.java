package net.quantum.dungeons.puzzle;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.combat.Spawner;
import net.quantum.dungeons.core.Rf;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Tres Sabios: tres Pokémon psíquicos hablan; exactamente uno miente. Abre el cofre correcto. */
public class Sabios extends Puzle {
    static final String[][] SABIOS = {{"alakazam", "Kadabrius"}, {"slowking", "Reyzón"}, {"xatu", "Oráculo"}, {"hypno", "Hipnor"}, {"bronzong", "Campanón"}, {"sigilyph", "Glifo"}};
    final List<BlockPos> cofres = new ArrayList<>(), pedestales = new ArrayList<>();
    final String[] nombres = new String[3], especies = new String[3], frases = new String[3];
    int correcto;

    public Sabios(Sala s) { super(s); }
    public String nombre() { return "Tres Sabios"; }
    public String instrucciones() { return "Habla con los tres sabios (clic derecho). Solo uno miente. Abre el cofre del sabio correcto."; }

    public void construir(int cx, int base, int cz, Random r) {
        List<String[]> l = new ArrayList<>(Arrays.asList(SABIOS));
        Collections.shuffle(l, r);
        for (int i = 0; i < 3; i++) {
            nombres[i] = l.get(i)[1]; especies[i] = l.get(i)[0];
            BlockPos ped = new BlockPos(cx - 7 + i * 7, base + 1, cz - 4);
            Obras.bloque(ped, Blocks.CHISELED_POLISHED_BLACKSTONE.getDefaultState());
            pedestales.add(ped.up());
            BlockPos c = new BlockPos(cx - 7 + i * 7, base + 1, cz + 3);
            Obras.bloque(c, Blocks.BARREL.getDefaultState());
            cofres.add(c);
        }
        generar(r);
    }

    /** Frases con exactamente un mentiroso y solución única. */
    void generar(Random r) {
        for (int intento = 0; intento < 500; intento++) {
            int c = r.nextInt(3), mentiroso = r.nextInt(3);
            int[][] f = new int[3][2]; // {tipo, objetivo}: 0 = "está en el de X", 1 = "no está en el mío", 2 = "no está en el de X"
            boolean ok = true;
            for (int i = 0; i < 3 && ok; i++) {
                boolean verdad = i != mentiroso;
                List<int[]> op = new ArrayList<>();
                for (int t = 0; t < 3; t++) for (int x = 0; x < 3; x++) if (valor(t, x, i, c) == verdad && !(t == 1 && x != i) && !(t != 1 && x == i && t == 2)) op.add(new int[]{t, x});
                if (op.isEmpty()) ok = false; else f[i] = op.get(r.nextInt(op.size()));
            }
            if (!ok) continue;
            Set<Integer> soluciones = new HashSet<>();
            for (int cc = 0; cc < 3; cc++) {
                int falsas = 0;
                for (int i = 0; i < 3; i++) if (!valor(f[i][0], f[i][1], i, cc)) falsas++;
                if (falsas == 1) soluciones.add(cc);
            }
            if (soluciones.size() != 1 || !soluciones.contains(c)) continue;
            correcto = c;
            for (int i = 0; i < 3; i++) frases[i] = switch (f[i][0]) {
                case 0 -> "El premio está en el cofre de " + nombres[f[i][1]] + ".";
                case 1 -> "El premio no está en mi cofre.";
                default -> "El premio no está en el cofre de " + nombres[f[i][1]] + ".";
            };
            return;
        }
        correcto = 0; frases[0] = "Mi cofre es el correcto."; frases[1] = "El premio está en el cofre de " + nombres[0] + "."; frases[2] = "El premio no está en el cofre de " + nombres[1] + ".";
    }
    static boolean valor(int tipo, int x, int quien, int c) {
        return switch (tipo) { case 0 -> c == x; case 1 -> c != quien; default -> c != x; };
    }

    @Override public void iniciar(Instancia in) {
        for (int i = 0; i < 3; i++) {
            BlockPos p = pedestales.get(i);
            Spawner.creando = true;
            PokemonEntity e;
            try { e = Spawner.crear(in.mundo(), especies[i], "", 50, p); } finally { Spawner.creando = false; }
            if (e == null) continue;
            e.removeCommandTag(Spawner.TAG);
            e.addCommandTag("qd_npc");
            e.setAiDisabled(true);
            e.setInvulnerable(true);
            Rf.call(e.getPokemon(), "setNickname", Txt.t("§d§l" + nombres[i] + " §7(clic derecho)"));
            registrar(e);
        }
        in.avisoTodos("&d" + Txt.LIBRO + " &f" + nombre() + ": &7" + instrucciones());
    }
    @Override public boolean usarEntidad(Instancia in, ServerPlayerEntity p, Entity e) {
        int i = aux.indexOf(e);
        if (i < 0 || terminado) return false;
        Txt.raw(p, "&d" + nombres[i] + "&8: &f«" + frases[i] + "»");
        return true;
    }
    @Override public boolean usar(Instancia in, ServerPlayerEntity p, BlockPos pos) {
        int i = cofres.indexOf(pos);
        if (i < 0) return false;
        if (terminado) return true;
        if (i == correcto) resolver(in, p); else fallar(in, p.getGameProfile().getName() + " abrió el cofre equivocado.");
        return true;
    }
}
