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

import java.util.Random;

/** Luces apagadas: cada lámpara cambia ella y sus vecinas. Hay que encenderlas todas. */
public class Luces extends Puzle {
    int x0, y, z0; final int n = 4; int clics;
    public Luces(Sala s) { super(s); }
    public String nombre() { return "Lámparas antiguas"; }
    public String instrucciones() { return "Enciende todas las lámparas. Cada clic cambia la lámpara y las de su cruz."; }
    public void construir(int cx, int base, int cz, Random r) {
        x0 = cx - n; z0 = cz - n; y = base + 1;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            Obras.bloque(new BlockPos(x0 + i * 2, y - 1, z0 + j * 2), Blocks.POLISHED_BLACKSTONE.getDefaultState());
            Obras.bloque(new BlockPos(x0 + i * 2, y, z0 + j * 2), Blocks.WAXED_COPPER_BULB.getDefaultState().with(net.minecraft.state.property.Properties.LIT, false));
        }
        // desordena desde el estado resuelto para que siempre tenga solución
        boolean[][] t = new boolean[n][n];
        for (boolean[] f : t) java.util.Arrays.fill(f, true);
        for (int k = 0; k < 6 + r.nextInt(4); k++) { int a = r.nextInt(n), b = r.nextInt(n); flip(t, a, b); }
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (t[i][j]) { final int ii = i, jj = j; Obras.bloque(new BlockPos(x0 + ii * 2, y, z0 + jj * 2), Blocks.WAXED_COPPER_BULB.getDefaultState().with(net.minecraft.state.property.Properties.LIT, true)); }
    }
    static void flip(boolean[][] t, int a, int b) {
        int[][] d = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : d) { int x = a + o[0], z = b + o[1]; if (x >= 0 && z >= 0 && x < t.length && z < t.length) t[x][z] = !t[x][z]; }
    }
    @Override public void iniciar(Instancia in) { in.avisoTodos("&e" + Txt.CRISTAL + " &f" + nombre() + ": &7" + instrucciones()); }
    @Override public boolean usar(Instancia in, ServerPlayerEntity p, BlockPos pos) {
        if (terminado || pos.getY() != y) return false;
        int i = pos.getX() - x0, j = pos.getZ() - z0;
        if (i < 0 || j < 0 || i % 2 != 0 || j % 2 != 0 || i / 2 >= n || j / 2 >= n) return false;
        int a = i / 2, b = j / 2;
        int[][] d = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : d) {
            int x = a + o[0], z = b + o[1];
            if (x < 0 || z < 0 || x >= n || z >= n) continue;
            BlockPos q = new BlockPos(x0 + x * 2, y, z0 + z * 2);
            var st = in.mundo().getBlockState(q);
            if (st.isOf(Blocks.WAXED_COPPER_BULB)) in.mundo().setBlockState(q, st.with(net.minecraft.state.property.Properties.LIT, !st.get(net.minecraft.state.property.Properties.LIT)), 2);
        }
        in.mundo().playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.8f, 1.2f);
        clics++;
        boolean todas = true;
        for (int x = 0; x < n && todas; x++) for (int z = 0; z < n; z++) { var st = in.mundo().getBlockState(new BlockPos(x0 + x * 2, y, z0 + z * 2)); if (!st.isOf(Blocks.WAXED_COPPER_BULB) || !st.get(net.minecraft.state.property.Properties.LIT)) { todas = false; break; } }
        if (todas) resolver(in, p);
        else if (clics == 25) in.avisoTodos("&8Pista: &7prueba a resolver fila por fila, desde arriba.");
        else if (clics >= 60) fallar(in, "demasiados intentos.");
        return true;
    }
}
