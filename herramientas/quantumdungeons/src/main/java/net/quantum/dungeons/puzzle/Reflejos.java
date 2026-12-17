package net.quantum.dungeons.puzzle;

import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Reflejos: se ilumina una diana de un anillo; hay que golpearla (clic derecho) antes de que cambie. 12 aciertos para ganar. */
public class Reflejos extends Puzle {
    final List<BlockPos> dianas = new ArrayList<>();
    int activa = -1, aciertos, fallos, hasta, inicio = -1;
    final Random r = new Random();
    public Reflejos(Sala s) { super(s); }
    public String nombre() { return "Prueba de reflejos"; }
    public String instrucciones() { return "Golpea (clic derecho) la diana encendida antes de que se apague. 12 aciertos; 5 fallos y pierdes."; }
    public void construir(int cx, int base, int cz, Random rr) {
        for (int k = 0; k < 10; k++) {
            double a = Math.PI * 2 * k / 10;
            BlockPos p = new BlockPos(cx + (int) Math.round(Math.cos(a) * 7), base + 1 + (k % 2), cz + (int) Math.round(Math.sin(a) * 7));
            Obras.bloque(p.down(p.getY() - base), Blocks.POLISHED_BLACKSTONE.getDefaultState());
            if (p.getY() > base + 1) Obras.bloque(p.down(), Blocks.POLISHED_BLACKSTONE_WALL.getDefaultState());
            Obras.bloque(p, Blocks.TARGET.getDefaultState());
            dianas.add(p);
        }
    }
    @Override public void iniciar(Instancia in) { in.avisoTodos("&6" + Txt.ESTRELLA + " &f" + nombre() + ": &7" + instrucciones()); inicio = in.tick + 60; }
    void encender(Instancia in) {
        if (activa >= 0) in.mundo().setBlockState(dianas.get(activa), Blocks.TARGET.getDefaultState());
        activa = r.nextInt(dianas.size());
        in.mundo().setBlockState(dianas.get(activa), Blocks.GLOWSTONE.getDefaultState());
        hasta = in.tick + Math.max(22, 50 - aciertos * 2);
        in.mundo().playSound(null, dianas.get(activa), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.BLOCKS, 0.8f, 1.6f);
    }
    @Override public void tick(Instancia in) {
        if (terminado || inicio < 0 || in.tick < inicio) return;
        if (activa < 0) { encender(in); return; }
        if (in.tick > hasta) {
            fallos++;
            in.avisoTodos("&c" + Txt.CRUZ + " &7Diana perdida &8(" + fallos + "/5)");
            if (fallos >= 5) { in.mundo().setBlockState(dianas.get(activa), Blocks.TARGET.getDefaultState()); fallar(in, "demasiadas dianas perdidas."); return; }
            encender(in);
        }
    }
    @Override public boolean usar(Instancia in, ServerPlayerEntity p, BlockPos pos) {
        if (terminado || !dianas.contains(pos)) return false;
        if (activa >= 0 && dianas.get(activa).equals(pos)) {
            aciertos++;
            in.mundo().spawnParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
            Txt.bar(p, "§a✔ Acierto " + aciertos + "/12");
            if (aciertos >= 12) { in.mundo().setBlockState(pos, Blocks.TARGET.getDefaultState()); resolver(in, p); return true; }
            encender(in);
        }
        return true;
    }
}
