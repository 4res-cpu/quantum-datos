package net.quantum.dungeons.combat;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.instance.Instancia;

import java.util.Map;
import java.util.UUID;

/** IA de los Pokémon hostiles: amenaza, persecución, roles y uso de sus movimientos reales. Se ejecuta cada 4 ticks por enemigo. */
public final class Ia {
    private Ia() {}

    public static void pensar(Instancia in, Enemigo en) {
        PokemonEntity e = en.e;
        if (en.guardian) {
            ServerPlayerEntity c = cercano(in, e, 30);
            if (c != null) e.getLookControl().lookAt(c, 30, 30);
            if (en.casa != null && e.squaredDistanceTo(Vec3d.ofCenter(en.casa)) > 4) e.requestTeleport(en.casa.getX() + 0.5, en.casa.getY(), en.casa.getZ() + 0.5);
            return;
        }
        en.cd -= 4; en.cdEspecial -= 4;
        Entity obj = objetivo(in, en);
        if (obj == null) {
            if (++en.sinObjetivo > 50 && en.casa != null && e.squaredDistanceTo(Vec3d.ofCenter(en.casa)) > 9) e.getNavigation().startMovingTo(en.casa.getX() + 0.5, en.casa.getY(), en.casa.getZ() + 0.5, 1.0);
            return;
        }
        en.sinObjetivo = 0;
        double dist = Math.sqrt(e.squaredDistanceTo(obj));
        // emboscada: invisible hasta tener a alguien cerca
        if (en.rol.equals("emboscada") && e.isInvisible() && !en.jefe) {
            if (dist < 6) { e.setInvisible(false); in.mundo().playSound(null, e.getBlockPos(), SoundEvents.ENTITY_PHANTOM_SWOOP, SoundCategory.HOSTILE, 1, 1); }
            else { e.getNavigation().startMovingTo(obj, 1.1); return; }
        }
        double vel = switch (en.rol) { case "veloz" -> 1.6; case "tanque" -> 0.9; default -> 1.2; };
        if (en.mods.contains("veloz")) vel *= 1.35;
        if (en.mods.contains("frenetico") && en.hp < en.max * 0.5) vel *= 1.3;
        if (en.lentoHasta > in.tick) vel *= 0.5;
        if (en.paralizadoHasta > in.tick) { e.getNavigation().stop(); return; }
        boolean distancia = en.rol.equals("distancia") || en.rol.equals("sanador") || en.rol.equals("invocador");
        // Los jefes a distancia conservan su rol; los ataques especiales los maneja JefeVivo.
        double ideal = distancia ? 6 : 1.8;
        boolean quiereMoverse = dist > ideal + 1;
        if (quiereMoverse) e.getNavigation().startMovingTo(obj, vel);
        else if (distancia && dist < 2.5 && e.getRandom().nextInt(3) == 0) {
            // retrocede solo un poco (nunca huye de la sala)
            Vec3d atras = e.getPos().subtract(obj.getPos()).normalize().multiply(3).add(e.getPos());
            if (en.sala == null || en.sala.dentro(atras.x, atras.y, atras.z)) e.getNavigation().startMovingTo(atras.x, atras.y, atras.z, vel);
        } else if (e.getNavigation().isIdle() && e.getRandom().nextInt(4) == 0) {
            // rodea al objetivo en vez de quedarse quieto: así se ven las animaciones de caminar
            double ang = e.getRandom().nextDouble() * Math.PI * 2, r = distancia ? 6 + e.getRandom().nextDouble() * 3 : 1.5 + e.getRandom().nextDouble() * 1.5;
            e.getNavigation().startMovingTo(obj.getX() + Math.cos(ang) * r, obj.getY(), obj.getZ() + Math.sin(ang) * r, vel * 0.8);
        }
        e.getLookControl().lookAt(obj, 30, 30);
        desatascar(in, en, obj, dist, quiereMoverse, vel);
        if (e.getRandom().nextInt(120) == 0) Fx.animar(in.mundo(), e, "cry");
        if (en.jefe) return; // el jefe ataca con su propio motor de fases
        roles(in, en, obj, dist);
        if (en.cd > 0 || en.acciones.isEmpty()) return;
        Accion a = en.acciones.get(en.accionIdx++ % en.acciones.size());
        double alcance = switch (a.forma()) { case MELEE -> 3.0; case EMBESTIDA -> 8; case AREA -> a.area() + 0.5; case PROYECTIL, LASER -> 16; default -> 99; };
        if (dist > alcance) { if (a.forma() == Accion.Forma.MELEE && !distancia) return; a = Accion.convertir("ataque", a.tipo(), "special", Math.max(40, a.poder())); }
        double d = en.danio * (0.6 + a.poder() / 150.0) * en.potenciado;
        in.ejecutar(a, e, obj, d, false, null, en);
        en.cd = (int) (Math.max(Cfg.combate.recargaEnemigoTicks, a.recarga()) * (en.rol.equals("veloz") ? 0.7 : en.rol.equals("tanque") ? 1.3 : 1) * (en.mods.contains("veloz") ? 0.8 : 1) * (en.mods.contains("frenetico") && en.hp < en.max * 0.5 ? 0.6 : 1));
    }

    /** Los voladores bajan a pelear y nadie se queda congelado: si la ruta falla, se empuja directo hacia el objetivo. */
    static void desatascar(Instancia in, Enemigo en, Entity obj, double dist, boolean quiereMoverse, double vel) {
        PokemonEntity e = en.e;
        Vec3d p = e.getPos();
        double dy = p.y - obj.getY();
        // volador muy alto o lejos del suelo: baja hacia la altura del jugador
        if (!e.isOnGround() && dy > 1.5) e.setVelocity(e.getVelocity().x, Math.max(-0.6, -0.15 * dy), e.getVelocity().z);
        if (en.ultimaPos != null && quiereMoverse && p.squaredDistanceTo(en.ultimaPos) < 0.04) en.quieto += 4; else en.quieto = 0;
        en.ultimaPos = p;
        if (en.quieto >= 16) {
            Vec3d dir = obj.getPos().subtract(p); dir = new Vec3d(dir.x, 0, dir.z).normalize().multiply(0.35 * vel);
            e.setVelocity(dir.x, e.isOnGround() ? 0.42 : e.getVelocity().y, dir.z);
            e.velocityModified = true;
        }
        if (en.quieto >= 100 && dist > 6) {
            // atascado de verdad: aparece cerca del objetivo con un efecto
            Vec3d d = obj.getRotationVector().multiply(-2.5).add(obj.getPos());
            in.mundo().spawnParticles(ParticleTypes.PORTAL, p.x, p.y + 1, p.z, 25, 0.4, 0.6, 0.4, 0.3);
            e.requestTeleport(d.x, obj.getY(), d.z);
            in.mundo().spawnParticles(ParticleTypes.PORTAL, d.x, obj.getY() + 1, d.z, 25, 0.4, 0.6, 0.4, 0.3);
            en.quieto = 0;
        }
    }

    static void roles(Instancia in, Enemigo en, Entity obj, double dist) {
        if (en.cdEspecial > 0) return;
        switch (en.rol) {
            case "sanador" -> {
                Enemigo peor = null;
                for (Enemigo o : in.enemigos.values()) if (o.vivo() && !o.guardian && o.hp < o.max && (peor == null || o.hp / o.max < peor.hp / peor.max) && o.e.squaredDistanceTo(en.e) < 256) peor = o;
                if (peor != null) {
                    double cura = peor.max * (in.piso.modificadores.contains("curacion_reducida") ? 0.1 : 0.2);
                    peor.hp = Math.min(peor.max, peor.hp + cura); in.etiqueta(peor);
                    Instancia.linea(in.mundo(), en.e.getPos().add(0, 1, 0), peor.e.getPos().add(0, 1, 0), ParticleTypes.HEART);
                }
                en.cdEspecial = 120;
            }
            case "invocador" -> {
                if (in.invocados < 6 && en.sala != null) {
                    Enemigo n = in.generarEnemigo(en.sala, in.elegirEnemigo(), en.e.getBlockPos(), false);
                    if (n != null) { n.invocado = true; n.max *= 0.5; n.hp = n.max; in.invocados++; }
                }
                en.cdEspecial = 260;
            }
            case "explosivo" -> {
                if (dist < 3) {
                    Vec3d c = en.e.getPos();
                    Instancia.circulo(in.mundo(), c, 3.5, ParticleTypes.FLAME, 24);
                    in.mundo().playSound(null, en.e.getBlockPos(), SoundEvents.ENTITY_CREEPER_PRIMED, SoundCategory.HOSTILE, 1, 1);
                    en.cdEspecial = 9999; en.cd = 9999;
                    in.despues(20, () -> {
                        if (!en.vivo()) return;
                        in.mundo().spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
                        in.golpearEn(c.add(0, 0.5, 0), 3.5, en.danio * 3, "normal", false, null, en, null);
                        en.hp = 0; in.quitarEnemigo(en, true);
                    });
                } else en.cdEspecial = 8;
            }
            case "emboscada" -> {
                if (dist > 5) { en.e.setInvisible(true); in.despues(50, () -> { if (en.vivo()) en.e.setInvisible(false); }); }
                en.cdEspecial = 200;
            }
            default -> en.cdEspecial = 400;
        }
    }

    /** Objetivo por amenaza (provocación del tanque > amenaza acumulada > el más cercano). */
    static Entity objetivo(Instancia in, Enemigo en) {
        double radio = Cfg.general.radioAggro + (en.jefe ? 30 : 0);
        if (en.provocadoPor != null && en.provocadoHasta > in.tick) {
            Entity t = resolver(in, en.provocadoPor);
            if (t != null) return t;
        }
        Entity mejor = null; double max = -1;
        for (Map.Entry<UUID, Double> a : en.amenaza.entrySet()) {
            Entity t = resolver(in, a.getKey());
            if (t == null || t.squaredDistanceTo(en.e) > radio * radio * 4) continue;
            if (a.getValue() > max) { max = a.getValue(); mejor = t; }
        }
        if (mejor != null) return mejor;
        double best = radio * radio;
        for (ServerPlayerEntity p : in.vivos()) { double d = p.squaredDistanceTo(en.e); if (d < best) { best = d; mejor = p; } }
        for (PokemonEntity a : in.aliados.values()) { double d = a.squaredDistanceTo(en.e); if (d < best * 0.8) { best = d; mejor = a; } }
        return mejor;
    }

    static Entity resolver(Instancia in, UUID u) {
        ServerPlayerEntity p = QuantumDungeons.server.getPlayerManager().getPlayer(u);
        if (p != null) return in.fantasmas.contains(u) || !p.isAlive() || p.getServerWorld() != in.mundo() ? null : p;
        PokemonEntity a = in.aliados.get(u);
        return a != null && a.isAlive() ? a : null;
    }
    static ServerPlayerEntity cercano(Instancia in, LivingEntity e, double r) {
        ServerPlayerEntity m = null; double b = r * r;
        for (ServerPlayerEntity p : in.vivos()) { double d = p.squaredDistanceTo(e); if (d < b) { b = d; m = p; } }
        return m;
    }
}
