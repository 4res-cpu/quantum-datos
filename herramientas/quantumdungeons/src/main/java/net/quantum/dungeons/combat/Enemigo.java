package net.quantum.dungeons.combat;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Estado de combate de un Pokémon hostil de mazmorra (su vida real de Cobblemon no se toca). */
public class Enemigo {
    public final PokemonEntity e;
    public double hp, max, danio;
    public String rol = "melee";
    public String[] tipos = new String[0];
    public List<Accion> acciones = new ArrayList<>();
    public int cd = 40, cdEspecial = 120, accionIdx;
    public final Map<UUID, Double> amenaza = new HashMap<>();
    public UUID provocadoPor; public int provocadoHasta;
    public BlockPos casa;
    public Sala sala;
    public boolean jefe, clon, elite, guardian, invocado;
    public net.minecraft.util.math.Vec3d ultimaPos; public int quieto;
    public int invisibleHasta, escudoHasta, sinObjetivo, lentoHasta;
    public double potenciado = 1;
    public String nombre;
    public boolean cripta, mimic, puzle;
    public final java.util.Set<String> mods = new java.util.LinkedHashSet<>();
    public int quemaduraHasta, venenoHasta, paralizadoHasta;
    public double dot;
    public UUID ultimoGolpe;   // último jugador que le hizo daño (botín y reliquias)

    public Enemigo(PokemonEntity e) { this.e = e; }
    public boolean vivo() { return hp > 0 && e.isAlive() && !e.isRemoved(); }
    public void sumarAmenaza(UUID u, double a) { amenaza.merge(u, a, Double::sum); }
}
