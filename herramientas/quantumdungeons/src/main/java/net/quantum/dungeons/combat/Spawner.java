package net.quantum.dungeons.combat;

import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.core.Rf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Crea Pokémon hostiles reales de Cobblemon marcados como enemigos de mazmorra. */
public final class Spawner {
    private Spawner() {}
    public static final String TAG = "qd_enemy";
    public static boolean creando;

    public static PokemonEntity crear(ServerWorld w, String especie, String props, int nivel, BlockPos pos) {
        Species sp = PokemonSpecies.getByName(especie.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
        if (sp == null) return null;
        Pokemon pk = sp.create(Math.max(1, Math.min(100, nivel)));
        if (props != null && !props.isBlank()) {
            try { PokemonProperties pp = PokemonProperties.Companion.parse(props); Rf.call(pp, "apply", pk); } catch (Throwable ignored) {}
        }
        pk.getPersistentData().putBoolean("quantumdungeons", true);
        PokemonEntity e = new PokemonEntity(w, pk, CobblemonEntities.POKEMON);
        e.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, w.random.nextFloat() * 360, 0);
        e.setPersistent();
        e.addCommandTag(TAG);
        creando = true;
        boolean ok;
        try { ok = w.spawnEntity(e); } finally { creando = false; }
        if (!ok) return null;
        return e;
    }

    public static String[] tipos(Pokemon pk) {
        List<String> t = new ArrayList<>();
        for (String m : new String[]{"getPrimaryType", "getSecondaryType"}) {
            Object o = Rf.call(pk, m);
            String n = Rf.str(o, "getName", "");
            if (!n.isEmpty()) t.add(n.toLowerCase(Locale.ROOT));
        }
        return t.toArray(new String[0]);
    }
    public static boolean esEnemigo(net.minecraft.entity.Entity e) { return e != null && e.getCommandTags().contains(TAG); }
}
