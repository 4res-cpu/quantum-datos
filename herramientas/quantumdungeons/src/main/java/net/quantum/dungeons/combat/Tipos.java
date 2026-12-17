package net.quantum.dungeons.combat;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.Map;
import java.util.Set;

/** Tabla de tipos (gen 6+) y partículas por tipo. */
public final class Tipos {
    private Tipos() {}
    static final Map<String, Set<String>> FUERTE = Map.ofEntries(
        Map.entry("normal", Set.of()), Map.entry("fire", Set.of("grass", "ice", "bug", "steel")),
        Map.entry("water", Set.of("fire", "ground", "rock")), Map.entry("electric", Set.of("water", "flying")),
        Map.entry("grass", Set.of("water", "ground", "rock")), Map.entry("ice", Set.of("grass", "ground", "flying", "dragon")),
        Map.entry("fighting", Set.of("normal", "ice", "rock", "dark", "steel")), Map.entry("poison", Set.of("grass", "fairy")),
        Map.entry("ground", Set.of("fire", "electric", "poison", "rock", "steel")), Map.entry("flying", Set.of("grass", "fighting", "bug")),
        Map.entry("psychic", Set.of("fighting", "poison")), Map.entry("bug", Set.of("grass", "psychic", "dark")),
        Map.entry("rock", Set.of("fire", "ice", "flying", "bug")), Map.entry("ghost", Set.of("psychic", "ghost")),
        Map.entry("dragon", Set.of("dragon")), Map.entry("dark", Set.of("psychic", "ghost")),
        Map.entry("steel", Set.of("ice", "rock", "fairy")), Map.entry("fairy", Set.of("fighting", "dragon", "dark")));
    static final Map<String, Set<String>> DEBIL_CONTRA = Map.ofEntries(
        Map.entry("normal", Set.of("rock", "steel")), Map.entry("fire", Set.of("fire", "water", "rock", "dragon")),
        Map.entry("water", Set.of("water", "grass", "dragon")), Map.entry("electric", Set.of("electric", "grass", "dragon")),
        Map.entry("grass", Set.of("fire", "grass", "poison", "flying", "bug", "dragon", "steel")), Map.entry("ice", Set.of("fire", "water", "ice", "steel")),
        Map.entry("fighting", Set.of("poison", "flying", "psychic", "bug", "fairy")), Map.entry("poison", Set.of("poison", "ground", "rock", "ghost")),
        Map.entry("ground", Set.of("grass", "bug")), Map.entry("flying", Set.of("electric", "rock", "steel")),
        Map.entry("psychic", Set.of("psychic", "steel")), Map.entry("bug", Set.of("fire", "fighting", "poison", "flying", "ghost", "steel", "fairy")),
        Map.entry("rock", Set.of("fighting", "ground", "steel")), Map.entry("ghost", Set.of("dark")),
        Map.entry("dragon", Set.of("steel")), Map.entry("dark", Set.of("fighting", "dark", "fairy")),
        Map.entry("steel", Set.of("fire", "water", "electric", "steel")), Map.entry("fairy", Set.of("fire", "poison", "steel")));
    static final Map<String, Set<String>> INMUNE = Map.of(
        "normal", Set.of("ghost"), "fighting", Set.of("ghost"), "poison", Set.of("steel"), "ground", Set.of("flying"),
        "ghost", Set.of("normal"), "electric", Set.of("ground"), "psychic", Set.of("dark"), "dragon", Set.of("fairy"));

    public static double mult(String atk, String... def) {
        if (atk == null) return 1;
        double m = 1;
        for (String d : def) {
            if (d == null || d.isEmpty()) continue;
            if (INMUNE.getOrDefault(atk, Set.of()).contains(d)) m *= 0.25; // inmunidad suavizada: en tiempo real no anulamos del todo
            else if (FUERTE.getOrDefault(atk, Set.of()).contains(d)) m *= 2;
            else if (DEBIL_CONTRA.getOrDefault(atk, Set.of()).contains(d)) m *= 0.5;
        }
        return m;
    }

    public static ParticleEffect particula(String tipo) {
        if (tipo == null) return ParticleTypes.CRIT;
        return switch (tipo) {
            case "fire" -> ParticleTypes.FLAME;
            case "water" -> ParticleTypes.SPLASH;
            case "electric" -> ParticleTypes.ELECTRIC_SPARK;
            case "grass" -> ParticleTypes.HAPPY_VILLAGER;
            case "ice" -> ParticleTypes.SNOWFLAKE;
            case "ghost" -> ParticleTypes.SOUL;
            case "psychic", "poison" -> ParticleTypes.WITCH;
            case "dark" -> ParticleTypes.SQUID_INK;
            case "dragon" -> ParticleTypes.DRAGON_BREATH;
            case "ground" -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
            case "rock" -> ParticleTypes.POOF;
            case "steel" -> ParticleTypes.ENCHANTED_HIT;
            case "fairy" -> ParticleTypes.END_ROD;
            case "flying" -> ParticleTypes.CLOUD;
            case "bug" -> ParticleTypes.SPORE_BLOSSOM_AIR;
            default -> ParticleTypes.CRIT;
        };
    }
}
