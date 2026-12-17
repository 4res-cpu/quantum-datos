package net.quantum.dungeons.puzzle;

import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Camino de cristal: pisa todas las baldosas una sola vez. Pisar una ya usada reinicia el tablero. */
public class Hielo extends Puzle {
    int x0, z0, y, n;
    final Map<UUID, BlockPos> ultima = new HashMap<>();
    int reinicios;

    public Hielo(Sala s) { super(s); }
    public String nombre() { return "Camino de cristal"; }
    public String instrucciones() { return "Pisa todas las baldosas celestes una sola vez, sin repetir. Empieza en el bloque dorado."; }

    public void construir(int cx, int base, int cz, Random r) {
        n = 5 + Math.min(2, r.nextInt(3));
        x0 = cx - n / 2; z0 = cz - n / 2; y = base;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) Obras.bloque(new BlockPos(x0 + x, y, z0 + z), Blocks.LIGHT_BLUE_CONCRETE.getDefaultState());
        Obras.bloque(new BlockPos(x0, y, z0 - 1), Blocks.GOLD_BLOCK.getDefaultState());
    }
    @Override public void iniciar(Instancia in) { in.avisoTodos("&d" + Txt.CRISTAL + " &f" + nombre() + ": &7" + instrucciones()); }
    boolean dentro(BlockPos p) { return p.getY() == y && p.getX() >= x0 && p.getX() < x0 + n && p.getZ() >= z0 && p.getZ() < z0 + n; }

    @Override public void tick(Instancia in) {
        if (terminado || in.tick % 2 != 0) return;
        for (ServerPlayerEntity p : in.vivos()) {
            BlockPos b = BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ());
            if (!dentro(b)) { ultima.remove(p.getUuid()); continue; }
            if (b.equals(ultima.get(p.getUuid()))) continue;
            ultima.put(p.getUuid(), b);
            var st = in.mundo().getBlockState(b);
            if (st.isOf(Blocks.LIGHT_BLUE_CONCRETE)) {
                in.mundo().setBlockState(b, Blocks.BLUE_CONCRETE.getDefaultState());
                in.mundo().playSound(null, b, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 0.7f, 1.4f);
                if (completo(in)) resolver(in, p);
            } else if (st.isOf(Blocks.BLUE_CONCRETE)) {
                reinicios++;
                for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) in.mundo().setBlockState(new BlockPos(x0 + x, y, z0 + z), Blocks.LIGHT_BLUE_CONCRETE.getDefaultState());
                ultima.clear();
                in.mundo().playSound(null, b, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1, 0.8f);
                in.avisoTodos("&c" + Txt.CRUZ + " &7Pisaste una baldosa usada: el tablero se reinicia." + (reinicios >= 3 ? " &8(pista: recorre en zigzag)" : ""));
                if (reinicios >= 8) fallar(in, "demasiados reinicios.");
            }
        }
    }
    boolean completo(Instancia in) {
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) if (!in.mundo().getBlockState(new BlockPos(x0 + x, y, z0 + z)).isOf(Blocks.BLUE_CONCRETE)) return false;
        return true;
    }
}
