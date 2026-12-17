package net.quantum.dungeons.boss;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.combat.*;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.GengarClasico;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Motor de jefes: fases por vida, ataques anunciados, invocaciones, clones, escudos y enrage. */
public class JefeVivo {
    final Instancia in;
    final BossDef def;
    final Sala sala;
    Enemigo jefe;
    ServerBossBar barra;
    int fase = -1, proximo, inicio, invisibleHasta;
    boolean enrage, terminado;
    int fxTick = -1, fxPoints;
    final List<UUID> clones = new ArrayList<>(), invocados = new ArrayList<>();
    Mecanica mec;
    String formaActual = "";
    final Random r = new Random();

    public JefeVivo(Instancia in, BossDef def, Sala sala) { this.in = in; this.def = def; this.sala = sala; }
    public boolean activo() { return jefe != null && !terminado; }
    boolean esGengar() { return GengarClasico.JEFE.equals(def.id); }

    public void empezar() {
        BlockPos c = sala.centro().up();
        PokemonEntity e = Spawner.crear(in.mundo(), def.especie, def.props, def.nivel, c);
        if (e == null) { in.avisoTodos("&cNo se pudo crear el jefe (" + def.especie + "). Revisa la configuración."); in.terminar(false); return; }
        jefe = new Enemigo(e);
        jefe.jefe = true; jefe.sala = sala; jefe.casa = c; jefe.rol = "melee";
        double grupo = 1 + 0.42 * Math.max(0, in.miembros.size() - 1);
        jefe.max = jefe.hp = def.hp * in.piso.multHp * net.quantum.dungeons.core.Cfg.general.dificultadVida * in.dificultad.vida() * grupo;
        jefe.danio = def.danio * in.piso.multDanio * net.quantum.dungeons.core.Cfg.general.dificultadDanio * in.dificultad.danio();
        Instancia.encoger(e.getPokemon(), e);
        jefe.rol = def.estiloAlpha && !def.especie.equals("aegislash") ? "distancia" : "melee";
        Fx.animar(in.mundo(), e, "cry");
        for (ServerPlayerEntity p : in.jugadores()) p.playSoundToPlayer(SoundEvents.MUSIC_DRAGON.value(), SoundCategory.MUSIC, 0.9f, 1f);
        jefe.tipos = Spawner.tipos(e.getPokemon());
        jefe.acciones = Accion.deMoveset(e.getPokemon());
        jefe.nombre = def.nombre;
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 20 * 60 * 30, 0, false, false));
        net.quantum.dungeons.core.Rf.call(e.getPokemon(), "setNickname", Txt.t("§c§l" + def.nombre));
        in.enemigos.put(e.getUuid(), jefe);
        sala.enemigos.add(e.getUuid());
        BossBar.Color col; try { col = BossBar.Color.valueOf(def.color); } catch (Exception x) { col = BossBar.Color.PURPLE; }
        barra = new ServerBossBar(Txt.t("§l" + def.nombre), col, BossBar.Style.NOTCHED_10);
        for (ServerPlayerEntity p : in.jugadores()) {
            barra.addPlayer(p);
            Txt.title(p, "§c§l" + def.nombre, "§7" + in.piso.nombre, 60);
            p.playSoundToPlayer(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 0.8f, 0.9f);
        }
        for (String l : def.dialogoInicio) in.avisoTodos(l);
        inicio = in.tick;
        proximo = in.tick + 60;
        formaActual = def.props == null ? "" : def.props.trim();
        mec = Mecanica.de(def.mecanica, this);
        comprobarFase();
    }

    public boolean inmune() {
        if (mec != null && mec.inmune()) return true;
        if (fase < 0 || fase >= def.fases.size()) return false;
        BossDef.Fase f = def.fases.get(fase);
        if (!f.inmuneHastaInvocados) return false;
        invocados.removeIf(u -> { Enemigo e = in.enemigos.get(u); return e == null || !e.vivo(); });
        return !invocados.isEmpty();
    }

    public void tick() {
        if (!activo()) return;
        if (mec != null && jefe.vivo()) mec.tick();
        if (!jefe.vivo()) { if (jefe.hp <= 0) muerto(); else { in.avisoTodos("&cEl jefe desapareció. Expedición anulada sin botín de victoria."); in.terminar(false); } return; }
        if (in.tick % 20 == 0) {
            for (ServerPlayerEntity p : in.jugadores()) if (!barra.getPlayers().contains(p)) barra.addPlayer(p);
            if (!enrage && def.enrageSegundos > 0 && in.tick - inicio > def.enrageSegundos * 20) {
                enrage = true;
                in.avisoTodos("&4&l" + Txt.BOMBA + " ¡" + def.nombre + " ENTRA EN FURIA! &cDemasiado tiempo.");
                jefe.danio *= 2.5;
            }
            // reubica clones y al jefe para el juego de "¿cuál es el verdadero?"
            if (!clones.isEmpty() && in.tick % 120 == 0) barajar();
            actualizarBarra();
        }
        if (invisibleHasta > 0 && in.tick >= invisibleHasta) {
            invisibleHasta = 0; jefe.e.setInvisible(false);
            ServerPlayerEntity v = victima();
            if (v != null) {
                jefe.e.requestTeleport(v.getX() + 1, v.getY(), v.getZ() + 1);
                if (esGengar()) { anim("physical"); CombatFx.ghostRing(this,v.getPos(),2.5,true); }
                in.golpearEn(v.getPos().add(0, 1, 0), 2.5, jefe.danio * 1.5, tipo(), false, null, jefe, null);
            }
            in.mundo().spawnParticles(ParticleTypes.LARGE_SMOKE, jefe.e.getX(), jefe.e.getY() + 1, jefe.e.getZ(), 30, 0.6, 0.8, 0.6, 0.02);
        }
        if (in.tick < proximo || fase < 0) return;
        BossDef.Fase f = def.fases.get(fase);
        if (f.ataques.isEmpty()) return;
        atacar(f.ataques.get(r.nextInt(f.ataques.size())));
        proximo = in.tick + Math.max(def.estiloAlpha ? 44 : 10, (int) (f.intervalo / (enrage ? 1.35 : 1.0) / Math.sqrt(in.dificultad.danio())));
    }

    void comprobarFase() {
        double pct = jefe.hp / jefe.max;
        int nueva = fase;
        for (int i = 0; i < def.fases.size(); i++) if (pct <= def.fases.get(i).hpBajo + 1e-6 && i > nueva) nueva = i;
        if (nueva == fase) return;
        fase = nueva;
        BossDef.Fase fx0 = def.fases.get(fase);
        if (fx0.forma != null && !fx0.forma.isBlank()) forma(fx0.forma);
        if (mec != null) mec.fase(fase);
        if (esGengar()) {
            if (fase > 0) anim("cry");
            for (int k=0;k<3;k++) { final int paso=k;
                despuesAlpha(k*8,()->CombatFx.aura(this,jefe.e.getPos(),paso/2.0,false));
            }
        }
        if (def.estiloAlpha) {
            proximo = Math.max(proximo, in.tick + 55);
            jefe.e.getNavigation().stop();
            anim("cry");
            Vec3d c = jefe.e.getPos();
            for (int k = 0; k < 3; k++) {
                final int paso = k;
                despuesAlpha(k * 8, () -> {
                    Instancia.circulo(in.mundo(), c.add(0, .35, 0), 2 + paso * 2.0, ParticleTypes.END_ROD, 32);
                    CombatFx.aura(this,c,paso/2.0,false);
                });
            }
        }
        BossDef.Fase f = def.fases.get(fase);
        if (!f.mensaje.isEmpty()) in.avisoTodos(f.mensaje);
        for (ServerPlayerEntity p : in.jugadores()) {
            if (!f.nombre.isEmpty()) Txt.title(p, "", "§c" + Txt.JEFE + " Fase " + (fase + 1) + ": §f" + f.nombre, 40);
            p.playSoundToPlayer(SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 0.7f, 1.1f);
        }
        if (f.invocar != null && !f.invocar.isEmpty()) {
            for (int i = 0; i < f.invocarN; i++) {
                FloorDef.EnemyDef d = new FloorDef.EnemyDef(f.invocar, i % 2 == 0 ? "melee" : "distancia", 1);
                BlockPos p = puntoSeguro(i);
                Enemigo inv = in.generarEnemigo(sala, d, p, true);
                if (inv != null) { inv.invocado = true; invocados.add(inv.e.getUuid()); }
            }
            if (f.inmuneHastaInvocados && !invocados.isEmpty()) { in.avisoTodos("&b" + Txt.ESCUDO + " &7El jefe es &binmune&7 mientras sus guardianes sigan en pie."); jefe.escudoHasta = 0; }
        }
        for (UUID u : new ArrayList<>(clones)) { Enemigo c = in.enemigos.get(u); if (c != null) in.quitarEnemigo(c, false); }
        clones.clear();
        for (int i = 0; i < f.clones; i++) {
            PokemonEntity e = Spawner.crear(in.mundo(), def.especie, def.props, def.nivel, sala.centro().add(r.nextInt(17) - 8, 1, r.nextInt(17) - 8));
            if (e == null) continue;
            Enemigo c = new Enemigo(e);
            c.clon = true; c.hp = c.max = 1; c.danio = jefe.danio * 0.35; c.sala = sala; c.nombre = def.nombre; c.rol = "distancia";
            c.tipos = jefe.tipos; c.acciones = jefe.acciones; c.casa = e.getBlockPos();
            net.quantum.dungeons.core.Rf.call(e.getPokemon(), "setNickname", Txt.t("§c§l" + def.nombre));
            in.enemigos.put(e.getUuid(), c); sala.enemigos.add(e.getUuid()); clones.add(e.getUuid());
        }
        if (f.clones > 0) {
            in.avisoTodos("&5" + Txt.LUPA + " &7Pista: el verdadero &fbrilla&7 y suelta humo al atacar; los clones se desvanecen de un golpe.");
            barajar();
        }
    }

    void barajar() {
        List<Enemigo> todos = new ArrayList<>();
        todos.add(jefe);
        for (UUID u : clones) { Enemigo c = in.enemigos.get(u); if (c != null && c.vivo()) todos.add(c); }
        List<Vec3d> pos = new ArrayList<>();
        for (Enemigo e : todos) pos.add(e.e.getPos());
        Collections.shuffle(pos, r);
        for (int i = 0; i < todos.size(); i++) {
            Vec3d p = pos.get(i);
            todos.get(i).e.requestTeleport(p.x, p.y, p.z);
            in.mundo().spawnParticles(ParticleTypes.PORTAL, p.x, p.y + 1, p.z, 15, 0.4, 0.6, 0.4, 0.3);
        }
        CombatFx.ghostMirrors(this,pos);
        in.mundo().playSound(null, jefe.e.getBlockPos(), SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.HOSTILE, 1, 1);
    }

    String tipo() { return jefe.tipos.length > 0 ? jefe.tipos[0] : "normal"; }
    ServerPlayerEntity victima() {
        List<ServerPlayerEntity> v = in.vivos();
        if (def.estiloAlpha) v.removeIf(p -> !sala.dentro(p.getX(), p.getY(), p.getZ()));
        return v.isEmpty() ? null : v.get(r.nextInt(v.size()));
    }

    void atacar(String ataque) {
        ServerWorld w = in.mundo();
        ServerPlayerEntity v = victima();
        if (v == null) return;
        Vec3d bp = jefe.e.getPos();
        double d = jefe.danio * jefe.potenciado;
        String t = tipo();
        // El patrón Alpha ya elige su clip de aviso/impacto; no lo sobrescribas con el genérico.
        if (mec != null && mec.atacar(ataque, v, d)) return;
        if (AtaquesAlpha.ejecutar(this, ataque, v, d)) return;
        anim(switch (ataque) { case "embestida", "onda", "terremoto" -> "physical"; case "curar", "escudo", "invisible", "invocar", "clones" -> "status"; default -> "special"; });
        switch (ataque) {
            case "portales" -> {
                // estilo Hoopa: anillos que se abren alrededor de cada jugador y disparan desde varios ángulos
                in.avisoTodos("&d" + Txt.ESTRELLA + " ¡Se abren portales! &7Muévete: disparan desde todos lados.");
                in.sonarTodos(SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.5f, 1.6f);
                for (ServerPlayerEntity p : in.vivos()) for (int k = 0; k < 4; k++) {
                    double a = Math.PI / 2 * k + r.nextDouble();
                    Vec3d o = p.getPos().add(Math.cos(a) * 7, 2 + r.nextInt(3), Math.sin(a) * 7);
                    Instancia.circulo(w, o, 1.2, ParticleTypes.PORTAL, 24);
                    CombatFx.ghostPortal(this,o,p.getPos().add(0,1,0),false);
                    in.despues(18 + k * 6, () -> {
                        Instancia.circulo(w, o, 1.2, ParticleTypes.REVERSE_PORTAL, 24);
                        Vec3d dir = p.getPos().add(0, 1, 0).subtract(o).normalize();
                        CombatFx.ghostPortal(this,o,p.getPos().add(0,1,0),true);
                        CombatFx.ghostTrail(this,o,o.add(dir.multiply(3)),true);
                        Proyectil pr = new Proyectil(o, dir.multiply(0.9), 30, d * 0.8, t, false); pr.origen = jefe; in.proyectiles.add(pr);
                    });
                }
            }
            case "meteoro" -> {
                in.avisoTodos("&c" + Txt.BOMBA + " ¡Meteoro! &7Aléjate de la marca roja.");
                for (ServerPlayerEntity p : in.vivos()) {
                    Vec3d c = p.getPos();
                    for (int k = 0; k < 3; k++) { final int kk = k; in.despues(k * 10, () -> {
                        Instancia.circulo(w, c, 5 - kk, ParticleTypes.FLAME, 40);
                        CombatFx.ghostFall(this,c,5,kk/4.0,false);
                    }); }
                    if (esGengar()) for (int k=3;k<=4;k++) { final int paso=k;
                        despuesAlpha(k*10,()->CombatFx.ghostFall(this,c,5,paso/4.5,false));
                    }
                    in.despues(45, () -> {
                        CombatFx.ghostFall(this,c,5,1,true);
                        w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
                        w.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1, 0.8f);
                        in.golpearEn(c.add(0, 0.5, 0), 5, d * 2.2, t, false, null, jefe, null);
                    });
                }
            }
            case "vortice" -> {
                Vec3d c = bp;
                in.avisoTodos("&5" + Txt.ESTRELLA + " ¡Vórtice! &7Te arrastra hacia el jefe: corre en contra.");
                for (int k = 0; k < 6; k++) { final int paso=k; in.despues(k * 6, () -> {
                    Instancia.circulo(w, c, 9, ParticleTypes.WITCH, 50);
                    CombatFx.ghostVortex(this,c,9,paso/5.0,false);
                    for (ServerPlayerEntity p : in.vivos()) {
                        Vec3d tir = c.subtract(p.getPos()); double dl = tir.length();
                        if (dl > 1.5 && dl < 18) { Vec3d v2 = tir.normalize().multiply(0.35); p.addVelocity(v2.x, 0.05, v2.z); p.velocityModified = true; }
                    }
                }); }
                in.despues(40, () -> { CombatFx.ghostRing(this,c,4.5,true); w.spawnParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0); in.golpearEn(c.add(0, 1, 0), 4.5, d * 1.8, t, false, null, jefe, null); });
            }
            case "proyectil" -> {
                for (int i = -1; i <= 1; i++) {
                    Vec3d dir = v.getPos().add(0, 1, 0).subtract(bp.add(0, 1.5, 0)).normalize().rotateY((float) (i * 0.25));
                    CombatFx.ghostTrail(this,bp.add(0,1.5,0),bp.add(0,1.5,0).add(dir.multiply(3)),true);
                    Proyectil p = new Proyectil(bp.add(0, 1.5, 0), dir.multiply(0.75), 40, d, t, false); p.origen = jefe; in.proyectiles.add(p);
                }
                w.spawnParticles(ParticleTypes.LARGE_SMOKE, bp.x, bp.y + 1, bp.z, 8, 0.3, 0.3, 0.3, 0.02);
            }
            case "circulo" -> {
                for (ServerPlayerEntity p : in.vivos()) {
                    Vec3d c = p.getPos();
                    Instancia.circulo(w, c, 3, ParticleTypes.FLAME, 28);
                    CombatFx.ghostRing(this,c,3,false);
                    in.despues(25, () -> { CombatFx.ghostRing(this,c,3,true); w.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 3, 1, 0.2, 1, 0); in.golpearEn(c.add(0, 0.5, 0), 3, d * 1.3, t, false, null, jefe, null); });
                }
            }
            case "lluvia" -> {
                for (int i = 0; i < 6 + in.vivos().size() * 2; i++) {
                    Vec3d c = Vec3d.ofCenter(sala.centro()).add(r.nextInt(31) - 15, 0.5, r.nextInt(31) - 15);
                    Instancia.circulo(w, c, 2.5, ParticleTypes.SOUL_FIRE_FLAME, 20);
                    CombatFx.ghostFall(this,c,2.5,0,false);
                    if (esGengar()) despuesAlpha(20+i*3,()->CombatFx.ghostFall(this,c,2.5,.8,false));
                    in.despues(30 + i * 3, () -> { CombatFx.ghostFall(this,c,2.5,1,true); w.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0); in.golpearEn(c, 2.5, d, t, false, null, jefe, null); });
                }
            }
            case "onda" -> {
                Vec3d c = bp;
                in.sonarTodos(SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 0.8f, 1);
                for (int k = 1; k <= 7; k++) {
                    final double rad = k * 2.5;
                    in.despues(20 + k * 4, () -> {
                        Instancia.circulo(w, c, rad, ParticleTypes.CLOUD, (int) (rad * 8));
                        for (ServerPlayerEntity p : in.vivos()) {
                            double dist = Math.sqrt(p.squaredDistanceTo(c.x, p.getY(), c.z));
                            if (Math.abs(dist - rad) < 1.3 && p.isOnGround()) in.danarObjetivo(p, d, t, jefe); // saltar la onda la esquiva
                        }
                    });
                }
                in.avisoTodos("&e" + Txt.FLECHA + " ¡Onda expansiva! &7Salta para esquivarla.");
            }
            case "embestida" -> {
                Vec3d dest = v.getPos();
                Instancia.linea(w, bp.add(0, 0.3, 0), dest.add(0, 0.3, 0), ParticleTypes.END_ROD);
                CombatFx.ghostTrail(this,bp.add(0,.3,0),dest.add(0,.3,0),false);
                in.despues(16, () -> {
                    if (!jefe.vivo()) return;
                    jefe.e.requestTeleport(dest.x, dest.y, dest.z);
                    CombatFx.ghostRing(this,dest,3,true);
                    w.spawnParticles(ParticleTypes.EXPLOSION, dest.x, dest.y + 0.5, dest.z, 2, 0.5, 0.2, 0.5, 0);
                    in.golpearEn(dest.add(0, 0.8, 0), 3, d * 1.4, t, false, null, jefe, null);
                });
            }
            case "laser" -> {
                Vec3d o = bp.add(0, 1.4, 0), dir = v.getPos().add(0, 1, 0).subtract(o).normalize();
                Vec3d fin = o.add(dir.multiply(28));
                Instancia.linea(w, o, fin, ParticleTypes.END_ROD);
                CombatFx.ghostTrail(this,o,fin,false);
                in.sonarTodos(SoundEvents.ENTITY_GUARDIAN_ATTACK, 0.8f, 1.2f);
                in.despues(22, () -> {
                    Instancia.linea(w, o, fin, ParticleTypes.ELECTRIC_SPARK);
                    CombatFx.ghostTrail(this,o,fin,true);
                    for (double k = 0; k <= 28; k += 1) in.golpearEn(o.add(dir.multiply(k)), 1.3, d / 2.5, t, false, null, jefe, null);
                });
            }
            case "invocar" -> {
                for (int i = 0; i < 2; i++) { Enemigo n = in.generarEnemigo(sala, in.elegirEnemigo(), sala.centro().add(r.nextInt(13) - 6, 1, r.nextInt(13) - 6), false); if (n != null) n.invocado = true; }
                in.avisoTodos("&5" + def.nombre + " &7invoca refuerzos.");
            }
            case "clones" -> barajar();
            case "invisible" -> {
                if (esGengar()) CombatFx.aura(this,bp,.7,false);
                jefe.e.setInvisible(true); invisibleHasta = in.tick + 70;
                in.avisoTodos("&8" + def.nombre + " &7se desvanece... &f¡cuidado!");
                in.sonarTodos(SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 1, 0.8f);
            }
            case "curar" -> {
                jefe.hp = Math.min(jefe.max, jefe.hp + jefe.max * (in.piso.modificadores.contains("curacion_reducida") ? 0.03 : 0.06));
                w.spawnParticles(ParticleTypes.HEART, bp.x, bp.y + 2, bp.z, 10, 0.6, 0.6, 0.6, 0.1);
                in.avisoTodos("&a" + def.nombre + " &7se regenera. &f¡Interrúmpelo con daño!");
            }
            case "escudo" -> {
                jefe.escudoHasta = in.tick + 100;
                in.avisoTodos("&b" + Txt.ESCUDO + " " + def.nombre + " &7levanta un escudo (5 s).");
                w.spawnParticles(ParticleTypes.ENCHANT, bp.x, bp.y + 1, bp.z, 60, 1, 1, 1, 1);
            }
            default -> {
                if (!jefe.acciones.isEmpty()) in.ejecutar(jefe.acciones.get(r.nextInt(jefe.acciones.size())), jefe.e, v, d, false, null, jefe);
            }
        }
        if (!clones.isEmpty()) w.spawnParticles(ParticleTypes.SMOKE, bp.x, bp.y + 1, bp.z, 10, 0.3, 0.5, 0.3, 0.01);
    }

    /** Evita saltar fases obligatorias con un golpe enorme. El daño posterior sigue normalmente. */
    public double limitarDanio(double d) {
        if (!def.estiloAlpha || fase < 0 || fase + 1 >= def.fases.size()) return d;
        double umbral = jefe.max * def.fases.get(fase + 1).hpBajo;
        return Math.min(d, Math.max(0, jefe.hp - umbral));
    }

    /** Una transición, victoria o abandono cancela cualquier ataque pendiente de esa fase. */
    void despuesAlpha(int ticks, Runnable ejecuta) {
        int faseActual = fase;
        in.despues(ticks, () -> {
            if (activo() && jefe.vivo() && fase == faseActual && in.estado == Instancia.Estado.JUGANDO) ejecuta.run();
        });
    }

    BlockPos puntoSeguro(int i) {
        if (!sala.spawns.isEmpty()) return sala.spawns.get(Math.floorMod(i, sala.spawns.size()));
        for (int k = 0; k < 24; k++) {
            BlockPos p = sala.centro().add(r.nextInt(13) - 6, 0, r.nextInt(13) - 6);
            if (sala.dentro(p.getX(), p.getY(), p.getZ()) && in.mundo().isAir(p) && in.mundo().isAir(p.up())
                && !in.mundo().isAir(p.down())) return p;
        }
        return sala.centro().up();
    }

    public void actualizarBarra() {
        if (barra == null || jefe == null) return;
        if (jefe.vivo()) comprobarFase();
        barra.setPercent((float) Math.max(0, Math.min(1, jefe.hp / jefe.max)));
        String f = fase >= 0 && fase < def.fases.size() && !def.fases.get(fase).nombre.isEmpty() ? " §8- §7" + def.fases.get(fase).nombre : "";
        barra.setName(Txt.t("§c§l" + def.nombre + " §f" + (int) Math.max(0, jefe.hp) + "§7/" + (int) jefe.max + f + (mec != null ? mec.estado() : "") + (inmune() ? " §b[INMUNE]" : "") + (enrage ? " §4[FURIA]" : "")));
    }

    public void muerto() {
        if (terminado || jefe == null || jefe.hp > 0 || in.estado != Instancia.Estado.JUGANDO) return;
        terminado = true;
        if (mec != null) mec.fin();
        Vec3d p = jefe.e.getPos();
        if (def.estiloAlpha || esGengar()) CombatFx.aura(this,p,1,true);
        in.mundo().spawnParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1, p.z, 2, 0.5, 0.5, 0.5, 0);
        in.sonarTodos(SoundEvents.ENTITY_WITHER_DEATH, 0.8f, 1.2f);
        in.avisoTodos("&6" + Txt.TROFEO + " &e¡" + def.nombre + " ha sido derrotado!");
        for (UUID u : new ArrayList<>(in.enemigos.keySet())) { Enemigo e = in.enemigos.get(u); if (e != null) in.quitarEnemigo(e, e == jefe); }
        cerrarBarra();
        in.jefeMuerto = true;
        sala.estado = Sala.Estado.LIMPIA;
        in.terminar(true);
    }
    public void cerrarBarra() { if (mec != null) mec.fin(); if (barra != null) { barra.clearPlayers(); barra.setVisible(false); } }
    public String motivoInmune() { return mec != null && mec.inmune() ? mec.motivo() : "Derrota primero a sus guardianes."; }

    /** Pide un clip que exista para el modelo y la forma actuales. */
    /**
     * Clip nativo del jefe. Solo se envían clips que el modelo registra de verdad: Gengar (GengarModel de Cobblemon 1.8.4)
     * solo registra "cry" como animación de acción, así que sus ataques usan "cry" con un mínimo de 3 s entre gritos.
     */
    private long ultimoGrito;
    void anim(String clase) {
        if (jefe == null) return;
        String c = mec != null ? mec.anim(clase) : clase;
        if (esGengar()) c = "cry";
        if ("cry".equals(c)) { long t = in.mundo().getTime(); if (t - ultimoGrito < 60) return; ultimoGrito = t; }
        Fx.animar(in.mundo(), jefe.e, c);
    }

    // ------------------------------------------------------------------ formas
    /**
     * Cambia la forma del jefe (p. ej. percent_cells=complete). Crea la nueva entidad con las propiedades combinadas y,
     * si sus aspectos de Cobblemon cambian de verdad, la sustituye conservando vida, daño, amenaza, último golpe y
     * estado. La vida, el registro de daño y la victoria no se reinician porque viven en este objeto y en la instancia.
     */
    void forma(String forma) {
        if (jefe == null || !jefe.vivo()) return;
        String props = combinar(def.props, forma);
        if (props.equals(formaActual)) return;
        Vec3d p = jefe.e.getPos();
        PokemonEntity e = Spawner.crear(in.mundo(), def.especie, props, def.nivel, BlockPos.ofFloored(p));
        if (e == null) { net.quantum.dungeons.QuantumDungeons.LOG.warn("[Dungeons] {}: no se pudo crear la forma '{}'", def.id, props); return; }
        Set<String> antes = aspectos(jefe.e), despues = aspectos(e);
        if (despues.equals(antes)) {
            e.discard();
            formaActual = props;
            net.quantum.dungeons.QuantumDungeons.LOG.warn("[Dungeons] {}: '{}' no cambia los aspectos ({}); se mantiene la entidad", def.id, forma, antes);
            return;
        }
        e.refreshPositionAndAngles(p.x, p.y, p.z, jefe.e.getYaw(), 0);
        Instancia.encoger(e.getPokemon(), e);
        Enemigo n = new Enemigo(e);
        Enemigo o = jefe;
        n.jefe = true; n.sala = o.sala; n.casa = o.casa; n.rol = o.rol; n.hp = o.hp; n.max = o.max; n.danio = o.danio;
        n.tipos = o.tipos; n.acciones = o.acciones; n.nombre = o.nombre; n.potenciado = o.potenciado; n.escudoHasta = o.escudoHasta;
        n.cd = o.cd; n.cdEspecial = o.cdEspecial; n.provocadoPor = o.provocadoPor; n.provocadoHasta = o.provocadoHasta;
        n.invisibleHasta = o.invisibleHasta; n.lentoHasta = o.lentoHasta; n.quemaduraHasta = o.quemaduraHasta; n.venenoHasta = o.venenoHasta;
        n.paralizadoHasta = o.paralizadoHasta; n.dot = o.dot; n.mods.addAll(o.mods); n.amenaza.putAll(o.amenaza); n.ultimoGolpe = o.ultimoGolpe;
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 20 * 60 * 30, 0, false, false));
        net.quantum.dungeons.core.Rf.call(e.getPokemon(), "setNickname", Txt.t("§c§l" + def.nombre));
        in.enemigos.remove(o.e.getUuid()); sala.enemigos.remove(o.e.getUuid());
        in.mundo().spawnParticles(ParticleTypes.FLASH, p.x, p.y + 1, p.z, 1, 0, 0, 0, 0);
        in.mundo().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.x, p.y + 1.5, p.z, 50, 1, 1.2, 1, 0.3);
        o.e.discard();
        in.enemigos.put(e.getUuid(), n); sala.enemigos.add(e.getUuid());
        jefe = n;
        formaActual = props;
        anim("cry");
        net.quantum.dungeons.QuantumDungeons.LOG.info("[Dungeons] {} cambia a la forma '{}' (aspectos {})", def.id, forma, despues);
    }

    static Set<String> aspectos(PokemonEntity e) {
        try { return new HashSet<>(e.getPokemon().getAspects()); } catch (Throwable t) { return new HashSet<>(); }
    }

    static String combinar(String base, String forma) { return net.quantum.dungeons.gear.Reglas.combinar(base, forma); }
    public Entity entidad() { return jefe == null ? null : jefe.e; }
}
