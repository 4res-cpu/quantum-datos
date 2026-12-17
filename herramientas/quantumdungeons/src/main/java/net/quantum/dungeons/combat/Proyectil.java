package net.quantum.dungeons.combat;

import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** Proyectil lógico (partículas + colisión por distancia, sin entidades). */
public class Proyectil {
    public Vec3d pos, vel;
    public int vida;
    public double danio, radio = 1.3;
    public String tipo;
    public boolean aliado;          // true: golpea enemigos; false: golpea jugadores y Pokémon aliados
    public UUID autor;              // jugador dueño (para amenaza) o enemigo
    public Enemigo origen;
    public boolean critico, distancia;   // disparos de armas de mazmorra
    public Proyectil(Vec3d p, Vec3d v, int vida, double d, String tipo, boolean aliado) { pos = p; vel = v; this.vida = vida; danio = d; this.tipo = tipo; this.aliado = aliado; }
}
