package net.quantum.dungeons.instance;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.Deque;

/** Cola de colocación de bloques repartida entre ticks para no congelar el servidor. */
public final class Obras {
    private Obras() {}
    public interface Op { int ejecutar(ServerWorld w); }
    static final Deque<Op> COLA = new ArrayDeque<>();
    public static int presupuesto = 12000;

    public static void bloque(BlockPos p, BlockState s) { COLA.add(w -> { w.setBlockState(p, s, Block.NOTIFY_LISTENERS); return 1; }); }
    public static void caja(BlockPos a, BlockPos b, BlockState s, boolean soloSiNoAire) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        for (int y = y0; y <= y1; y++) {
            final int yy = y;
            COLA.add(w -> {
                int n = 0;
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                    m.set(x, yy, z);
                    if (soloSiNoAire && w.getBlockState(m).isAir()) continue;
                    w.setBlockState(m, s, Block.NOTIFY_LISTENERS); n++;
                }
                return Math.max(1, n);
            });
        }
    }
    public static void tarea(Runnable r) { COLA.add(w -> { r.run(); return 1; }); }
    public static boolean vacia() { return COLA.isEmpty(); }
    public static int pendientes() { return COLA.size(); }

    public static void tick(ServerWorld w) {
        if (w == null) return;
        int gastado = 0;
        while (!COLA.isEmpty() && gastado < presupuesto) {
            try { gastado += COLA.poll().ejecutar(w); } catch (Throwable t) { t.printStackTrace(); gastado += 100; }
        }
    }
}
