package net.quantum.dungeons.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/**
 * Daño de mazmorra: tipo propio que ignora armadura y encantamientos del survival.
 * La defensa la pone solo el equipo de mazmorra (Instancia.danarObjetivo).
 */
public final class Danio {
    private Danio() {}
    public static final RegistryKey<DamageType> GOLPE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("quantumdungeons", "golpe"));
    public static DamageSource de(ServerWorld w, Entity atacante) {
        try {
            var reg = w.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE);
            var e = reg.getEntry(GOLPE);
            if (e.isPresent()) return new DamageSource(e.get(), atacante);
        } catch (Throwable ignored) {}
        return atacante != null && atacante instanceof net.minecraft.entity.LivingEntity l ? w.getDamageSources().mobAttack(l) : w.getDamageSources().magic();
    }
}
