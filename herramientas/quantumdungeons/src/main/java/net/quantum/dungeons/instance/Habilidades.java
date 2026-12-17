package net.quantum.dungeons.instance;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.combat.Proyectil;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.gear.Catalogo;
import net.quantum.dungeons.gear.Equipo;
import net.quantum.dungeons.gear.Pieza;
import net.quantum.dungeons.red.Red;
import org.joml.Vector3f;

import java.util.*;

/**
 * Habilidad propia de cada arma (agacharse + clic derecho; con armas cuerpo a cuerpo basta el clic derecho).
 * Cada una tiene su recarga (del catálogo, reducida por Reducción de recarga con su tope), su aviso visual y sus límites:
 * ninguna da inmunidad, daño infinito ni recarga cero. El daño sale de las estadísticas del arma (danioJugador),
 * así que las estrellas y los encantamientos cuentan solo dentro de la mazmorra.
 */
public final class Habilidades {
    private Habilidades() {}

    /** Efectos temporales de armas por jugador: efecto -> tick de fin. */
    static Map<String, Integer> efectos(Instancia in, UUID u) { return in.efectosArma.computeIfAbsent(u, k -> new HashMap<>()); }
    public static boolean activo(Instancia in, UUID u, String ef) { Integer t = efectos(in, u).get(ef); return t != null && t > in.tick; }

    public static void usar(Instancia in, ServerPlayerEntity p) {
        if (in.fantasmas.contains(p.getUuid()) || in.estado != Instancia.Estado.JUGANDO) return;
        Equipo.Totales t = Equipo.de(p.getUuid());
        Pieza pz = t.piezaArma; Catalogo.Def d = t.arma;
        if (pz == null || d == null || d.habilidadId == null || d.habilidadId.isEmpty()) { Txt.bar(p, "§7Esta arma no tiene habilidad."); return; }
        Integer cd = in.cdArma.get(p.getUuid());
        if (cd != null && cd > in.tick) { Txt.bar(p, "§c" + Txt.RELOJ + " " + d.nombre + ": §f" + ((cd - in.tick + 19) / 20) + " s"); return; }
        if (!ejecutar(in, p, d.habilidadId)) return;
        int rec = Math.max(60, in.recarga(p.getUuid(), d.cdHabilidad));
        in.cdArma.put(p.getUuid(), in.tick + rec);
        Txt.bar(p, d.rar().color + "✦ " + d.nombre + " §7— recarga " + rec / 20 + " s");
        String clip = clipHabilidad(d.modelo);
        if (clip != null) Red.animArma(p, pz.uid, clip);
    }

    /**
     * Clip del modelo 3D que acompaña a la habilidad. Solo clips que existen en el .animation.json de cada arma
     * entregado por Quantum; los modelos sin animaciones (death_*, gravewake, trollhunters) y el tridente (solo idle)
     * no reciben clip.
     */
    public static String clipHabilidad(String modelo) {
        if (modelo == null) return null;
        return switch (modelo) {
            case "anvilfall_warhammer", "stormfold_katana" -> "heavy_attack";
            case "emberheart_fire_staff", "rimefrost_wand", "stormcall_rune_orb" -> "cast";
            case "boltfeeder_crossbow" -> "rapid_fire";
            case "frostfang_greatsword" -> "spin";
            default -> null;
        };
    }

    static List<Enemigo> cerca(Instancia in, Vec3d c, double r) {
        List<Enemigo> l = new ArrayList<>();
        for (Enemigo e : in.enemigos.values()) if (e.vivo() && !e.guardian && e.e.getPos().squaredDistanceTo(c) <= r * r) l.add(e);
        l.sort(Comparator.comparingDouble(e -> e.e.getPos().squaredDistanceTo(c)));
        return l;
    }
    static List<Enemigo> cono(Instancia in, ServerPlayerEntity p, double r, double coseno) {
        Vec3d dir = p.getRotationVector().multiply(1, 0, 1).normalize();
        List<Enemigo> l = new ArrayList<>();
        for (Enemigo e : cerca(in, p.getPos(), r)) { Vec3d v = e.e.getPos().subtract(p.getPos()).multiply(1, 0, 1); if (v.lengthSquared() < 1 || v.normalize().dotProduct(dir) >= coseno) l.add(e); }
        return l;
    }
    static Enemigo mirado(Instancia in, ServerPlayerEntity p, double r) {
        Vec3d o = p.getEyePos(), dir = p.getRotationVector();
        Enemigo mejor = null; double md = 1e9;
        for (Enemigo e : cerca(in, p.getPos(), r)) {
            Vec3d v = e.e.getPos().add(0, e.e.getHeight() / 2, 0).subtract(o);
            double a = v.dotProduct(dir); if (a <= 0) continue;
            double lat = v.subtract(dir.multiply(a)).length();
            if (lat < 1.6 + e.e.getWidth() / 2 && a < md) { md = a; mejor = e; }
        }
        return mejor;
    }
    static void golpe(Instancia in, ServerPlayerEntity p, Enemigo e, double escala, boolean elemental, String tipo) {
        double[] r = in.danioJugador(p, e, elemental, escala, 0);
        in.danarEnemigo(e, r[0], tipo, p.getUuid(), r[1] > 0);
        in.alGolpear(p, e, r[0], r[1] > 0, false);
    }
    static void anillo(ServerWorld w, Vec3d c, double r, ParticleEffect pe) {
        for (int i = 0; i < 28; i++) { double a = i * Math.PI * 2 / 28; w.spawnParticles(pe, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0); }
    }
    static DustParticleEffect polvo(int rgb) { return new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), 1.4f); }
    static void sonido(Instancia in, ServerPlayerEntity p, SoundEvent s, float pitch) { in.mundo().playSound(null, p.getBlockPos(), s, SoundCategory.PLAYERS, 0.9f, pitch); }
    static void curarGrupo(Instancia in, ServerPlayerEntity p, double r, double cura) {
        double c = cura * in.curacion(p.getUuid());
        for (ServerPlayerEntity m : in.vivos()) if (m.squaredDistanceTo(p) <= r * r) { m.heal((float) c); in.mundo().spawnParticles(ParticleTypes.HEART, m.getX(), m.getY() + 2, m.getZ(), 2, 0.3, 0.2, 0.3, 0); }
        for (PokemonEntity a : in.aliados.values()) if (a.isAlive() && a.squaredDistanceTo(p) <= r * r) a.heal((float) c);
    }
    static void proyectil(Instancia in, ServerPlayerEntity p, Vec3d dir, double danio, String tipo, double vel, double radio, boolean crit) {
        Proyectil pr = new Proyectil(p.getEyePos().add(dir.multiply(0.6)), dir.multiply(vel), 30, danio, tipo == null ? "normal" : tipo, true);
        pr.autor = p.getUuid(); pr.radio = radio; pr.critico = crit; pr.distancia = true;
        in.proyectiles.add(pr);
    }

    /** Devuelve false si no se pudo usar (sin objetivo, sin maná): entonces no gasta recarga. */
    static boolean ejecutar(Instancia in, ServerPlayerEntity p, String id) {
        ServerWorld w = in.mundo(); UUID u = p.getUuid(); Vec3d pos = p.getPos();
        switch (id) {
            case "corte_gladiador" -> { for (Enemigo e : cerca(in, pos, 3.5)) golpe(in, p, e, 1.1, false, null); anillo(w, pos, 3.5, ParticleTypes.SWEEP_ATTACK); sonido(in, p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f); }
            case "esfera_vacio" -> {
                if (!in.gastarMana(p, 15)) return false;
                Vec3d c = pos.add(p.getRotationVector().multiply(1, 0, 1).normalize().multiply(5));
                for (Enemigo e : cerca(in, c, 6)) { if (!e.jefe) e.e.setVelocity(c.subtract(e.e.getPos()).normalize().multiply(0.6).add(0, 0.2, 0)); e.e.velocityModified = true; golpe(in, p, e, 0.8, true, "psychic"); }
                anillo(w, c, 6, ParticleTypes.PORTAL); anillo(w, c, 3, ParticleTypes.REVERSE_PORTAL); sonido(in, p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.6f);
            }
            case "embestida_ignea", "corte_relampago" -> {
                boolean rayo = id.equals("corte_relampago");
                Vec3d dir = p.getRotationVector().multiply(1, 0, 1).normalize();
                Vec3d dest = pos.add(dir.multiply(6));
                if (!w.isSpaceEmpty(p, p.getBoundingBox().offset(dest.subtract(pos)))) dest = pos.add(dir.multiply(3));
                if (!w.isSpaceEmpty(p, p.getBoundingBox().offset(dest.subtract(pos)))) { Txt.bar(p, "§cNo hay espacio para avanzar."); return false; }
                for (Enemigo e : in.enemigos.values()) {
                    if (!e.vivo() || e.guardian) continue;
                    Vec3d v = e.e.getPos().subtract(pos); double a = v.dotProduct(dir);
                    if (a > -0.5 && a < 6.5 && v.subtract(dir.multiply(a)).length() < 1.8) { golpe(in, p, e, rayo ? 1.3 : 1.2, rayo, rayo ? "electric" : "fire"); if (!rayo) e.quemaduraHasta = in.tick + 80; }
                }
                for (int i = 0; i < 12; i++) { Vec3d q = pos.add(dir.multiply(i * 0.5)); w.spawnParticles(rayo ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME, q.x, q.y + 1, q.z, 4, 0.2, 0.3, 0.2, 0.02); }
                p.networkHandler.requestTeleport(dest.x, dest.y, dest.z, p.getYaw(), p.getPitch());
                sonido(in, p, rayo ? SoundEvents.ITEM_TRIDENT_THUNDER.value() : SoundEvents.ITEM_FIRECHARGE_USE, 1.4f);
            }
            case "flecha_tormenta" -> {
                Enemigo e = mirado(in, p, 24);
                if (e == null) { Txt.bar(p, "§7Apunta a un enemigo."); return false; }
                Set<Enemigo> hechos = new HashSet<>(); Enemigo act = e; double esc = 1.4;
                for (int i = 0; i < 3 && act != null; i++) {
                    golpe(in, p, act, esc, true, "electric"); hechos.add(act); esc *= 0.75;
                    Vec3d a = act.e.getPos(); Enemigo sig = null;
                    for (Enemigo o : cerca(in, a, 7)) if (!hechos.contains(o)) { sig = o; break; }
                    if (sig != null) { Vec3d b = sig.e.getPos(); for (int k = 0; k <= 8; k++) { Vec3d q = a.lerp(b, k / 8.0); w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y + 1, q.z, 2, 0.05, 0.05, 0.05, 0); } }
                    act = sig;
                }
                sonido(in, p, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 1.6f);
            }
            case "savia" -> { curarGrupo(in, p, 8, 6); anillo(w, pos, 8, ParticleTypes.HAPPY_VILLAGER); sonido(in, p, SoundEvents.BLOCK_AZALEA_LEAVES_PLACE, 1f); }
            case "tumba" -> {
                Enemigo e = mirado(in, p, 12);
                if (e == null) { Txt.bar(p, "§7Apunta a un enemigo."); return false; }
                in.marcado.put(e.e.getUuid(), in.tick + 120);
                Fx.numero(w, e.e, "§5☠ Marcado"); w.spawnParticles(ParticleTypes.SOUL, e.e.getX(), e.e.getY() + 1.5, e.e.getZ(), 15, 0.4, 0.5, 0.4, 0.02);
                sonido(in, p, SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 0.7f);
            }
            case "terror" -> { for (Enemigo e : cerca(in, pos, 6)) { e.lentoHasta = in.tick + 60; e.cd += 20; Fx.numero(w, e.e, "§8😱 Terror"); } anillo(w, pos, 6, ParticleTypes.SMOKE); sonido(in, p, SoundEvents.ENTITY_WARDEN_ROAR, 1.6f); }
            case "guardia" -> { in.buffDefensa.put(u, 12.0); in.buffDefensaHasta.put(u, in.tick + 80); p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 80, 0, false, true)); anillo(w, pos, 1.5, ParticleTypes.ENCHANTED_HIT); sonido(in, p, SoundEvents.ITEM_SHIELD_BLOCK, 0.8f); }
            case "drenaje" -> {
                List<Enemigo> l = cerca(in, pos, 8);
                if (l.isEmpty()) { Txt.bar(p, "§7No hay enemigos cerca."); return false; }
                double total = 0;
                for (Enemigo e : l.subList(0, Math.min(3, l.size()))) { double[] r = in.danioJugador(p, e, true, 0.7, 0); in.danarEnemigo(e, r[0], "ghost", u, r[1] > 0); total += r[0]; Vec3d a = e.e.getPos(); for (int k = 0; k <= 6; k++) { Vec3d q = a.lerp(pos, k / 6.0); w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y + 1, q.z, 1, 0, 0, 0, 0); } }
                p.heal((float) Math.min(8, total * 0.3));
                sonido(in, p, SoundEvents.ENTITY_VEX_CHARGE, 0.7f);
            }
            case "escarcha" -> {
                if (!in.gastarMana(p, 12)) return false;
                for (Enemigo e : cono(in, p, 7, 0.6)) { golpe(in, p, e, 0.9, true, "ice"); e.lentoHasta = in.tick + 80; if (!e.jefe) e.paralizadoHasta = in.tick + 30; }
                Vec3d dir = p.getRotationVector(); for (int i = 1; i <= 7; i++) { Vec3d q = p.getEyePos().add(dir.multiply(i)); w.spawnParticles(ParticleTypes.SNOWFLAKE, q.x, q.y, q.z, 6, i * 0.15, 0.2, i * 0.15, 0.01); }
                sonido(in, p, SoundEvents.BLOCK_GLASS_BREAK, 1.5f);
            }
            case "hachazo" -> {
                Enemigo e = mirado(in, p, 4);
                if (e == null) { Txt.bar(p, "§7Acércate a un enemigo."); return false; }
                golpe(in, p, e, 1.8, false, null); if (!e.jefe) e.paralizadoHasta = in.tick + 30;
                Fx.numero(w, e.e, "§6✷ Aturdido"); w.spawnParticles(ParticleTypes.CRIT, e.e.getX(), e.e.getY() + 1, e.e.getZ(), 20, 0.4, 0.4, 0.4, 0.2);
                sonido(in, p, SoundEvents.ITEM_AXE_STRIP, 0.6f);
            }
            case "lluvia_noche" -> {
                var hit = p.raycast(24, 0, false);
                Vec3d c = hit.getPos();
                double[] r = in.danioJugador(p, null, false, 0.7, 0);
                Random rnd = new Random();
                for (int i = 0; i < 5; i++) {
                    Vec3d o = c.add(rnd.nextGaussian() * 1.5, 10, rnd.nextGaussian() * 1.5);
                    Proyectil pr = new Proyectil(o, new Vec3d(0, -1.6, 0), 14, r[0], "dark", true);
                    pr.autor = u; pr.radio = 1.4; pr.distancia = true; in.proyectiles.add(pr);
                }
                anillo(w, c, 2.5, ParticleTypes.SQUID_INK); sonido(in, p, SoundEvents.ENTITY_ARROW_SHOOT, 0.6f);
            }
            case "segador" -> { efectos(in, u).put("segador", in.tick + 120); w.spawnParticles(ParticleTypes.SOUL, pos.x, pos.y + 1, pos.z, 20, 0.5, 0.6, 0.5, 0.02); sonido(in, p, SoundEvents.ENTITY_WITHER_AMBIENT, 1.4f); }
            case "sombra" -> { efectos(in, u).put("sombra", in.tick + 60); p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 60, 0, false, false)); for (Enemigo e : cerca(in, pos, 12)) e.amenaza.remove(u); w.spawnParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1, pos.z, 20, 0.4, 0.6, 0.4, 0.02); sonido(in, p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f); }
            case "llamarada" -> {
                if (!in.gastarMana(p, 14)) return false;
                double[] r = in.danioJugador(p, null, true, 1.6, 0);
                Proyectil pr = new Proyectil(p.getEyePos().add(p.getRotationVector().multiply(0.6)), p.getRotationVector().multiply(1.1), 30, r[0], "fire", true);
                pr.autor = u; pr.radio = 3.0; pr.critico = r[1] > 0; pr.distancia = true; in.proyectiles.add(pr);
                sonido(in, p, SoundEvents.ENTITY_BLAZE_SHOOT, 0.8f);
            }
            case "yunque" -> { for (Enemigo e : cerca(in, pos, 5)) { golpe(in, p, e, 1.3, false, null); if (!e.jefe) { e.e.setVelocity(e.e.getPos().subtract(pos).normalize().multiply(0.8).add(0, 0.5, 0)); e.e.velocityModified = true; } } w.spawnParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.2, pos.z, 3, 1.5, 0, 1.5, 0); anillo(w, pos, 5, ParticleTypes.CLOUD); sonido(in, p, SoundEvents.BLOCK_ANVIL_LAND, 0.7f); }
            case "rafaga" -> { Random rnd = new Random(); for (int i = 0; i < 5; i++) { Vec3d d = p.getRotationVector().add(rnd.nextGaussian() * 0.05, rnd.nextGaussian() * 0.04, rnd.nextGaussian() * 0.05).normalize(); double[] r = in.danioJugador(p, null, false, 0.55, 0); proyectil(in, p, d, r[0], "electric", 2.2, 1.0, r[1] > 0); } sonido(in, p, SoundEvents.ITEM_CROSSBOW_SHOOT, 1.5f); }
            case "raices" -> { for (Enemigo e : cerca(in, pos, 6)) { if (!e.jefe) e.paralizadoHasta = in.tick + 40; e.lentoHasta = in.tick + 60; Fx.numero(w, e.e, "§2🌿 Atrapado"); w.spawnParticles(ParticleTypes.COMPOSTER, e.e.getX(), e.e.getY() + 0.3, e.e.getZ(), 12, 0.4, 0.2, 0.4, 0); } curarGrupo(in, p, 6, 3); sonido(in, p, SoundEvents.BLOCK_ROOTS_PLACE, 0.8f); }
            case "giro_glacial" -> { for (Enemigo e : cerca(in, pos, 4.5)) { golpe(in, p, e, 1.2, true, "ice"); e.lentoHasta = in.tick + 80; } anillo(w, pos, 4.5, ParticleTypes.SNOWFLAKE); anillo(w, pos, 3, ParticleTypes.SWEEP_ATTACK); sonido(in, p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f); }
            case "resonar" -> { efectos(in, u).put("resonar", in.tick + 100); anillo(w, pos, 1.5, ParticleTypes.NOTE); sonido(in, p, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1f); }
            case "marea" -> {
                if (!in.gastarMana(p, 15)) return false;
                for (Enemigo e : cono(in, p, 8, 0.4)) { golpe(in, p, e, 0.8, true, "water"); if (!e.jefe) { e.e.setVelocity(e.e.getPos().subtract(pos).normalize().multiply(1.1).add(0, 0.3, 0)); e.e.velocityModified = true; } }
                curarGrupo(in, p, 8, 4);
                Vec3d dir = p.getRotationVector().multiply(1, 0, 1).normalize(); for (int i = 1; i <= 8; i++) { Vec3d q = pos.add(dir.multiply(i)); w.spawnParticles(ParticleTypes.SPLASH, q.x, q.y + 0.5, q.z, 15, i * 0.2, 0.3, i * 0.2, 0.1); }
                sonido(in, p, SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.9f);
            }
            case "amanecer" -> { for (ServerPlayerEntity m : in.vivos()) if (m.squaredDistanceTo(p) <= 100) { m.setAbsorptionAmount(Math.min(12, m.getAbsorptionAmount() + 8)); w.spawnParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + 1, m.getZ(), 10, 0.4, 0.6, 0.4, 0.02); } anillo(w, pos, 10, polvo(0xFFE08A)); sonido(in, p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.4f); }
            case "virote_muerte" -> {
                Vec3d o = p.getEyePos(), dir = p.getRotationVector();
                int n = 0;
                for (Enemigo e : in.enemigos.values()) {
                    if (!e.vivo() || e.guardian) continue;
                    Vec3d v = e.e.getPos().add(0, e.e.getHeight() / 2, 0).subtract(o); double a = v.dotProduct(dir);
                    if (a > 0 && a < 24 && v.subtract(dir.multiply(a)).length() < 1.3 + e.e.getWidth() / 2) { golpe(in, p, e, 1.6, true, "ghost"); n++; }
                }
                for (int i = 1; i <= 24; i++) { Vec3d q = o.add(dir.multiply(i)); w.spawnParticles(ParticleTypes.SCULK_SOUL, q.x, q.y, q.z, 1, 0, 0, 0, 0); }
                sonido(in, p, SoundEvents.ITEM_CROSSBOW_SHOOT, 0.5f);
                if (n == 0) Txt.bar(p, "§7El virote no alcanzó a nadie.");
            }
            default -> { Txt.bar(p, "§7Esta arma no tiene habilidad."); return false; }
        }
        return true;
    }

    /** Multiplicador del golpe cuerpo a cuerpo por efectos de armas activos (segador, sombra) y repetición de resonancia. */
    public static double alGolpear(Instancia in, ServerPlayerEntity p, Enemigo en) {
        double m = 1;
        UUID u = p.getUuid();
        if (activo(in, u, "segador") && en.hp < en.max * 0.35) m *= 1.4;
        if (activo(in, u, "sombra")) { m *= 1.5; efectos(in, u).remove("sombra"); p.removeStatusEffect(StatusEffects.INVISIBILITY); }
        return m;
    }
    public static boolean resonando(Instancia in, UUID u) { return activo(in, u, "resonar"); }
}
