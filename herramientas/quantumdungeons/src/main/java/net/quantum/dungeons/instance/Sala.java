package net.quantum.dungeons.instance;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.*;

/** Nodo del grafo de salas de una instancia. */
public class Sala {
    public enum Tipo { ENTRADA, COMBATE, PUZLE, SECRETO, MINIBOSS, GUARDIAN, JEFE }
    public enum Estado { OCULTA, DESCUBIERTA, ACTIVA, LIMPIA }
    public final int gx, gz;
    public final Tipo tipo;
    public Estado estado = Estado.OCULTA;
    public net.minecraft.block.BlockState muro, sueloB;
    public BlockPos min, max;      // interior
    public int bx0, bx1, bz0, bz1;   // muros exteriores (para unir pasillos)
    public String plantilla;       // sala NBT usada (null = generada)
    public final Set<Sala> vecinos = new LinkedHashSet<>();
    public final List<BlockPos> spawns = new ArrayList<>();
    public final List<BlockPos> secretos = new ArrayList<>();
    public final Set<BlockPos> secretosHallados = new HashSet<>();
    public final List<BlockPos> cristales = new ArrayList<>();
    public final List<Integer> secuencia = new ArrayList<>();
    public int progresoPuzle;
    public int oleada;
    public BlockPos paredFalsa;     // sala secreta: entrada bloqueada
    public BlockPos botonSecreto;
    public final Set<UUID> enemigos = new HashSet<>();
    public net.quantum.dungeons.puzzle.Puzle puzle;
    public final List<BlockPos> criptas = new ArrayList<>();

    public Sala(int gx, int gz, Tipo t) { this.gx = gx; this.gz = gz; this.tipo = t; }
    public Box caja() { return new Box(min.getX(), min.getY() - 1, min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1); }
    public boolean dentro(double x, double y, double z) { return x >= min.getX() && x <= max.getX() + 1 && z >= min.getZ() && z <= max.getZ() + 1 && y >= min.getY() - 2 && y <= max.getY() + 2; }
    public BlockPos centro() { return new BlockPos((min.getX() + max.getX()) / 2, min.getY(), (min.getZ() + max.getZ()) / 2); }
    public String icono() {
        return switch (tipo) { case ENTRADA -> "§a■"; case COMBATE -> "§7■"; case PUZLE -> "§d■"; case SECRETO -> "§b■"; case MINIBOSS -> "§6■"; case GUARDIAN -> "§4■"; case JEFE -> "§c■"; };
    }
}
