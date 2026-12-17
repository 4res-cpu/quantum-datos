package net.quantum.dungeons.instance;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.boss.JefeVivo;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.combat.*;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Rf;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.scoring.Puntuacion;
import net.quantum.dungeons.security.Objetos;
import net.quantum.dungeons.gear.*;

import java.util.*;

/** Una expedición: un grupo, un piso, su grafo de salas, sus enemigos y su puntuación. */
public class Instancia {
    public enum Estado { CONSTRUYENDO, JUGANDO, FIN }
    public final int id, slot;
    public final UUID runId = UUID.randomUUID();
    public final FloorDef piso;
    public final long semilla;
    public final BlockPos origen;
    public final List<UUID> miembros;
    public final Map<UUID, String> clases;
    public final Map<UUID, String> nombres = new HashMap<>();
    public final Map<String, Sala> salas = new LinkedHashMap<>();
    public final List<Sala> orden = new ArrayList<>();
    public final Map<String, List<BlockPos>> puertas = new HashMap<>();
    public String puertaMiniboss, puertaJefe;
    public final List<int[]> cajas = new ArrayList<>();
    public final Map<UUID, Enemigo> enemigos = new LinkedHashMap<>();
    public final List<Proyectil> proyectiles = new ArrayList<>();
    final List<Object[]> efectos = new ArrayList<>(); // {Integer tick, Runnable}
    public final Set<UUID> fantasmas = new HashSet<>();
    public final Map<UUID, int[]> cds = new HashMap<>();
    public final Map<UUID, Integer> furia = new HashMap<>(), marcado = new HashMap<>();
    // Pokémon aliados (estado temporal: la vida real del Pokémon del survival no se modifica)
    public final Map<UUID, double[]> aliadoHp = new HashMap<>();
    public final Map<UUID, Integer> aliadoCd = new HashMap<>(), aliadoEscudo = new HashMap<>();
    public final Map<UUID, List<Accion>> aliadoAcciones = new HashMap<>();
    public final Map<UUID, Integer> aliadoIdx = new HashMap<>();
    public final Set<UUID> aliadoDebilitado = new HashSet<>();
    public final Map<UUID, PokemonEntity> aliados = new HashMap<>();     // entidad -> Pokémon fuera
    public final Map<UUID, UUID> aliadoDueno = new HashMap<>();           // entidad -> jugador
    public final Map<UUID, String> modoAliado = new HashMap<>();          // jugador -> atacar/seguir/quieto
    public int tick, muertes, fallosPuzle, kills, revividos, secretos, totalSecretos, invocados;
    public boolean minibossMuerto, jefeMuerto;
    public double bendFuerza = 1, bendDefensa = 1, xpMult = 1;
    public final Map<String, Integer> bendiciones = new LinkedHashMap<>();
    public Dificultad dificultad = Dificultad.de("normal");
    public int puzlesResueltos, criptas;
    public boolean mimicMuerto;
    BlockPos mimicPos;
    final Map<BlockPos, Entity> cofres = new HashMap<>();
    static int libres(ServerWorld w, BlockPos b) { int n = 0; for (var d : net.minecraft.util.math.Direction.Type.HORIZONTAL) if (w.getBlockState(b.offset(d)).isAir()) n++; return n; }
    void abrirCofre(BlockPos b) { Entity c = cofres.remove(b); if (c != null) Fx.quitar(c); if (mundo().getBlockState(b).isOf(Blocks.BARRIER)) mundo().setBlockState(b, Blocks.AIR.getDefaultState()); mundo().playSound(null, b, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 1, 1); }
    final Map<UUID, Integer> combo = new HashMap<>();
    public Estado estado = Estado.CONSTRUYENDO;
    public int finTick = -1, ticksFin;
    public boolean victoria;
    public JefeVivo jefe;
    // ---- equipo, maná, botín y orbes
    public final Map<UUID, double[]> mana = new HashMap<>();                // {actual, máximo}
    public final Map<UUID, Integer> buffFuerzaHasta = new HashMap<>(), buffDefensaHasta = new HashMap<>();
    public final Map<UUID, Double> buffFuerza = new HashMap<>(), buffDefensa = new HashMap<>();
    public final Set<UUID> alientoUsado = new HashSet<>();
    public final Map<UUID, Integer> ultimoGolpeRecibido = new HashMap<>(), egidaListo = new HashMap<>(), cdDisparo = new HashMap<>(), humoHasta = new HashMap<>(), cdAccion = new HashMap<>();
    public final List<Drops.Drop> drops = new ArrayList<>();
    public final List<Orbes.Activo> orbes = new ArrayList<>();
    public final Map<UUID, Integer> cdOrbe = new HashMap<>(), cdArma = new HashMap<>();
    /** Efectos temporales de las habilidades de armas: jugador -> efecto -> tick de fin. */
    public final Map<UUID, Map<String, Integer>> efectosArma = new HashMap<>();
    public CofresFinales.Mesa mesa;
    public int cinematicaHasta;   // durante una cinemática nadie recibe daño
    final Set<ChunkPos> forzados = new HashSet<>();
    public net.minecraft.component.type.MapIdComponent mapaId;
    ItemStack mapa;

    public Instancia(int id, int slot, FloorDef piso, List<UUID> miembros, Map<UUID, String> clases, long semilla) {
        this.id = id; this.slot = slot; this.piso = piso; this.miembros = new ArrayList<>(miembros); this.clases = new HashMap<>(clases); this.semilla = semilla;
        this.origen = new BlockPos(((slot % 4) - 2) * Cfg.general.separacionInstancias - 300, Cfg.general.alturaBase, (slot / 4) * Cfg.general.separacionInstancias - 300); // todo dentro del borde (±10000)
    }

    public ServerWorld mundo() { return QuantumDungeons.mundo(); }
    public List<ServerPlayerEntity> jugadores() {
        List<ServerPlayerEntity> l = new ArrayList<>();
        MinecraftServer s = QuantumDungeons.server;
        if (s == null) return l;
        for (UUID u : miembros) { ServerPlayerEntity p = s.getPlayerManager().getPlayer(u); if (p != null && p.getServerWorld() == mundo()) l.add(p); }
        return l;
    }
    public List<ServerPlayerEntity> vivos() { List<ServerPlayerEntity> l = jugadores(); l.removeIf(p -> fantasmas.contains(p.getUuid()) || !p.isAlive()); return l; }
    public Clases.Def clase(UUID u) { return Clases.DEFS.getOrDefault(clases.getOrDefault(u, "asesino"), Clases.DEFS.get("asesino")); }
    public Sala salaEn(double x, double y, double z) { for (Sala s : salas.values()) if (s.min != null && s.dentro(x, y, z)) return s; return null; }
    public boolean contiene(double x, double z) {
        for (int[] c : cajas) if (x >= c[0] && x <= c[3] + 1 && z >= c[2] && z <= c[5] + 1) return true;
        return false;
    }
    public void despues(int ticks, Runnable r) { efectos.add(new Object[]{tick + ticks, r}); }
    public int segundos() { return tick / 20; }

    // ------------------------------------------------------------------ inicio
    public void construida() {
        ServerWorld w = mundo();
        for (int[] c : cajas) for (int cx = c[0] >> 4; cx <= c[3] >> 4; cx++) for (int cz = c[2] >> 4; cz <= c[5] >> 4; cz++) {
            ChunkPos cp = new ChunkPos(cx, cz);
            if (forzados.add(cp)) w.setChunkForced(cx, cz, true);
        }
        Sala e = orden.get(0);
        e.estado = Sala.Estado.LIMPIA;
        for (Sala v : e.vecinos) if (v.estado == Sala.Estado.OCULTA) v.estado = Sala.Estado.DESCUBIERTA;
        validarSecretos(w);
        for (Sala s : salas.values()) totalSecretos += s.secretos.size();
        List<BlockPos> barriles = new ArrayList<>();
        for (Sala s : salas.values()) if (s.tipo == Sala.Tipo.COMBATE) for (BlockPos b : s.secretos) if (w.getBlockState(b).isOf(Blocks.BARREL)) barriles.add(b);
        // objetos sueltos que haya dejado la colocación (antorchas, carteles...)
        for (int[] c : cajas) for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, new net.minecraft.util.math.Box(c[0], c[1], c[2], c[3] + 1, c[4] + 1, c[5] + 1), x -> true)) it.discard();
        Random rc = new Random(semilla ^ 77);
        for (Sala s : salas.values()) for (BlockPos b : s.secretos) if (w.getBlockState(b).isOf(Blocks.BARREL) && w.getBlockState(b.up()).isAir() && libres(w, b) >= 2) {
            w.setBlockState(b, Blocks.BARRIER.getDefaultState());
            int mod = rc.nextInt(10) < 7 ? 72201 : (rc.nextInt(4) == 0 ? 72203 : 72202);
            Entity c = Fx.cofre(w, b, mod, rc.nextInt(4) * 90f);
            if (c != null) cofres.put(b, c);
        }
        if (!barriles.isEmpty()) mimicPos = barriles.get(new Random(semilla).nextInt(barriles.size()));
        estado = Estado.JUGANDO;
        tick = 0;
        mapa = Mapa.crear(this, w);
        BlockPos c = e.centro();
        for (ServerPlayerEntity p : jugadoresOnline()) entrarJugador(p, c);
        for (ServerPlayerEntity p : jugadores()) {
            Txt.title(p, "§5§l" + piso.nombre, "§7" + piso.tema, 60);
            p.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.MASTER, 0.5f, 1.2f);
            Txt.msg(p, "&fExpedición iniciada. &7Clase: " + clase(p.getUuid()).color + clase(p.getUuid()).nombre + " &8· &7Saca tu Pokémon (R) y lucha a su lado.");
            Txt.raw(p, "&8  " + Txt.FLECHA + " &7Teclas: &dZ&7 habilidad · &dX&7 definitiva · &dV&7 orden a tu Pokémon · &dG&7 orbe · &e/dungeons equipo");
            if (!net.quantum.dungeons.red.Red.tieneCliente(p)) Txt.raw(p, "&8  " + Txt.FLECHA + " &7Sin el mod: &dF&7 = habilidad · &dagachado + F&7 = definitiva · &e/dungeons pokemon|orbe");
            if (Equipo.de(p.getUuid()).arma == null) Txt.raw(p, "&8  " + Txt.FLECHA + " &7Aún no tienes arma: tu Pokémon es tu fuerza. &fLos enemigos sueltan tu primer equipo.");
        }
    }
    public List<ServerPlayerEntity> jugadoresOnline() {
        List<ServerPlayerEntity> l = new ArrayList<>();
        for (UUID u : miembros) { ServerPlayerEntity p = QuantumDungeons.server.getPlayerManager().getPlayer(u); if (p != null) l.add(p); }
        return l;
    }
    public void entrarJugador(ServerPlayerEntity p, BlockPos c) {
        nombres.put(p.getUuid(), p.getGameProfile().getName());
        if (!Datos.retornos.containsKey(p.getUuid()) && p.getServerWorld() != mundo()) {
            Datos.Retorno r = new Datos.Retorno();
            r.dim = p.getServerWorld().getRegistryKey().getValue().toString(); r.x = p.getX(); r.y = p.getY(); r.z = p.getZ();
            r.yaw = p.getYaw(); r.pitch = p.getPitch(); r.modo = p.interactionManager.getGameMode().getName();
            Datos.retornos.put(p.getUuid(), r); Datos.guardarRetornos();
        }
        p.teleport(mundo(), c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, p.getYaw(), 0);
        p.changeGameMode(fantasmas.contains(p.getUuid()) ? GameMode.SPECTATOR : GameMode.ADVENTURE);
        prepararEquipo(p);
        if (mapa != null && !net.quantum.dungeons.red.Red.tieneCliente(p)) { ItemStack m = mapa.copy(); if (p.getOffHandStack().isEmpty()) p.setStackInHand(net.minecraft.util.Hand.OFF_HAND, m); else Objetos.dar(p, m); }
        cds.putIfAbsent(p.getUuid(), new int[]{0, 0});
    }

    /** Sin kits: solo el equipo persistente del jugador (arma visible, vida y velocidad del equipo, maná). */
    public void prepararEquipo(ServerPlayerEntity p) {
        Objetos.retirar(p);
        Equipo.darArma(p);
        net.quantum.dungeons.gear.Armas.renovar(p);
        net.quantum.dungeons.gear.Armas.activa(p);
        Equipo.invalidar(p.getUuid());
        Equipo.Totales t = Equipo.de(p.getUuid());
        Equipo.aplicarAtributos(p, t);
        double max = 100 + t.get(Stat.MANA);
        double[] m = mana.computeIfAbsent(p.getUuid(), k -> new double[]{max, max});
        m[1] = max; m[0] = Math.min(m[0], max);
    }
    public double manaDe(UUID u) { double[] m = mana.get(u); return m == null ? 0 : m[0]; }
    public boolean gastarMana(ServerPlayerEntity p, double n) {
        double[] m = mana.get(p.getUuid());
        if (m == null || m[0] < n) { Txt.bar(p, "§b" + Txt.CRISTAL + " Te falta maná §7(" + (m == null ? 0 : (int) m[0]) + "/" + (int) n + ")"); return false; }
        m[0] -= n; return true;
    }

    // ------------------------------------------------------------------ tick
    /** Jugadores desconectados durante la expedición: tienen 2 minutos para volver. */
    public final Map<UUID, Integer> ausentes = new HashMap<>();
    public void desconectado(UUID u) {
        ausentes.put(u, tick + 20 * 120);
        avisoTodos("&e" + nombres.getOrDefault(u, "Un jugador") + " &7se desconectó. Tiene &f2 minutos &7para volver a la expedición.");
    }
    void revisarAusentes() {
        for (var e : new ArrayList<>(ausentes.entrySet())) {
            if (QuantumDungeons.jugador(e.getKey()) != null) { ausentes.remove(e.getKey()); continue; }
            if (tick < e.getValue()) continue;
            UUID u = e.getKey(); ausentes.remove(u);
            miembros.remove(u); fantasmas.remove(u); Orbes.quitarDe(this, u);
            net.quantum.dungeons.party.Grupos.salir(u);
            avisoTodos("&c" + nombres.getOrDefault(u, "Un jugador") + " &7no volvió a tiempo y salió de la expedición.");
            if (jugadores().isEmpty() && estado == Estado.JUGANDO) terminar(false);
        }
    }
    public void tick() {
        if (tick % 20 == 0 && !ausentes.isEmpty()) revisarAusentes();
        if (estado == Estado.CONSTRUYENDO) return;
        tick++;
        ServerWorld w = mundo();
        // los efectos pueden programar otros efectos: se separan primero los que tocan y luego se ejecutan
        List<Runnable> toca = new ArrayList<>();
        for (Iterator<Object[]> it = efectos.iterator(); it.hasNext(); ) {
            Object[] e = it.next();
            if ((Integer) e[0] <= tick) { it.remove(); toca.add((Runnable) e[1]); }
        }
        for (Runnable r : toca) try { r.run(); } catch (Throwable t) { t.printStackTrace(); }
        if (estado == Estado.FIN) {
            CofresFinales.tick(this);
            Drops.tick(this, w);
            if (tick % 10 == 0) hud();
            if (tick % 20 == 0 && mesa != null && finTick - tick > 200 && todosReclamaron()) { finTick = tick + 200; avisoTodos("&7Todos han abierto su cofre. Regresáis en 10 s."); }
            if (tick >= finTick) QuantumDungeons.instancias.cerrar(this);
            return;
        }
        if (efectos.size() > 400) efectos.subList(0, efectos.size() - 400).clear();
        proyectiles(w);
        if (tick % 10 == 0) explorar();
        if (tick % 2 == 0) flechas(w);
        for (Enemigo en : new ArrayList<>(enemigos.values())) {
            if (!en.vivo()) { quitarEnemigo(en, false); continue; }
            if ((tick + en.e.getId()) % 4 == 0) Ia.pensar(this, en);
        }
        if (tick % 5 == 0) aliados(w);
        if (jefe != null) jefe.tick();
        if (tick % 10 == 0) { comprobarSalas(); hud(); }
        if (tick % 20 == 0) { fantasmasEnRango(); pasivas(); }
        if (tick % 40 == 0) puzles();
        for (Sala s : salas.values()) if (s.puzle != null && s.estado == Sala.Estado.ACTIVA) s.puzle.tick(this);
        if (tick % 20 == 0) estados();
        // ambiente: ecos de cueva y, en la sala del jefe, música épica
        if (tick % 700 == 350) for (ServerPlayerEntity p : jugadores()) p.playSoundToPlayer(SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, 0.6f, 0.8f + (float) Math.random() * 0.3f);
        if (tick % 20 == 0) Mapa.pintar(this, w);
        if (tick % 5 == 0) recogerObjetos(w);
        Drops.tick(this, w);
        Orbes.tick(this, w);
        if (tick % 20 == 0) equipoSegundo();
        if (vivos().isEmpty() && !jugadores().isEmpty() && tick > 40) terminar(false);
        if (jugadoresOnline().isEmpty() && tick > 20 * 60 * 5) terminar(false);
    }

    void explorar() {
        for (ServerPlayerEntity p : vivos()) {
            Sala s = salaEn(p.getX(), p.getY(), p.getZ());
            if (s == null || s.estado == Sala.Estado.ACTIVA || s.estado == Sala.Estado.LIMPIA) continue;
            activar(s);
        }
    }

    public void activar(Sala s) {
        s.estado = Sala.Estado.ACTIVA;
        for (Sala v : s.vecinos) if (v.estado == Sala.Estado.OCULTA) v.estado = Sala.Estado.DESCUBIERTA;
        ServerWorld w = mundo();
        switch (s.tipo) {
            case COMBATE -> {
                int n = piso.enemigosPorSala + Cfg.general.enemigosExtra;
                for (int i = 0; i < n; i++) generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), (piso.modificadores.contains("elites") && i == 0) || i < dificultad.elitesExtra());
                avisoSala(s, "&c" + Txt.ESPADAS + " ¡Emboscada! &7Derrota a los Pokémon de la sala.");
            }
            case MINIBOSS -> {
                FloorDef.EnemyDef d = piso.miniboss != null ? piso.miniboss : elegirEnemigo();
                Enemigo m = generarEnemigo(s, d, s.centro().up(), true);
                if (m != null) { m.hp *= 3; m.max = m.hp; m.danio *= 1.3; m.nombre = "§6§lMINIBOSS §e" + m.nombre; }
                for (int i = 0; i < 2; i++) generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), false);
                avisoSala(s, "&6" + Txt.JEFE + " ¡Un miniboss bloquea el camino!");
            }
            case GUARDIAN -> {
                String[] gd = guardianDelPiso(); PokemonEntity g = Spawner.crear(w, gd[0], gd[1], piso.nivelEnemigos + 10, s.centro().up(2));
                if (g != null) {
                    Enemigo en = new Enemigo(g); en.guardian = true; en.sala = s; en.hp = 1e9; en.max = 1e9; en.nombre = "Guardián"; en.casa = s.centro().up(2);
                    g.setNoGravity(true); g.setInvulnerable(true);
                    enemigos.put(g.getUuid(), en); s.enemigos.add(g.getUuid());
                    Rf.call(g.getPokemon(), "setNickname", Txt.t("§4§lEL GUARDIÁN"));
                }
                if (g != null) Fx.animar(w, g, "cry");
                avisoSala(s, "&4" + Txt.JEFE + " &c" + nombreEstilo() + " &8· &f" + piso.oleadasGuardian + " oleadas &8· &7" + descripcionEstilo());
                for (ServerPlayerEntity p : jugadores()) p.playSoundToPlayer(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 0.8f, 0.8f);
                s.oleada = 0;
                oleadaEnCurso = true;
                despues(40, () -> { oleadaEnCurso = false; oleada(s); });
            }
            case JEFE -> {
                var def = Cfg.JEFES.get(piso.jefe);
                if (def == null) { avisoSala(s, "&cEste piso no tiene jefe configurado."); terminar(false); return; }
                jefe = new JefeVivo(this, def, s);
                jefe.empezar();
            }
            case PUZLE -> {
                if (s.puzle == null && s.cristales.size() < 3) s.puzle = net.quantum.dungeons.puzzle.Puzle.crear("orden", s);
                if (s.puzle != null) s.puzle.iniciar(this);
                else { s.progresoPuzle = 0; avisoSala(s, "&d" + Txt.CRISTAL + " Puzle: &7observa el orden de los cristales y golpéalos (clic derecho) en ese orden."); }
            }
            case SECRETO -> { s.estado = Sala.Estado.LIMPIA; avisoSala(s, "&b" + Txt.LUPA + " ¡Sala secreta! &7Busca sus cofres."); }
            default -> s.estado = Sala.Estado.LIMPIA;
        }
    }

    // ---------------------------------------------------------------- oleadas: cada piso tiene su propio estilo
    static final String[][] GUARDIANES = {{"dusknoir", ""}, {"banette", ""}, {"gengar", ""}, {"hoopa", "unbound"}, {"spiritomb", ""},
        {"darkrai", ""}, {"giratina", "origin"}, {"marshadow", ""}, {"necrozma", ""}, {"yveltal", ""}, {"hoopa", "unbound"}, {"zoroark", "hisuian"},
        {"eternatus", ""}, {"giratina", "origin"}, {"arceus", ""}};
    static final String[][] LEGENDARIOS = {
        {"articuno", "zapdos", "moltres", "raikou", "entei", "suicune"},
        {"latias", "latios", "regirock", "regice", "registeel", "heatran", "cresselia", "landorus"},
        {"kyurem", "zekrom", "reshiram", "palkia", "dialga", "lugia", "hooh", "zygarde"},
        {"mewtwo", "rayquaza", "groudon", "kyogre", "necrozma", "zacian", "zamazenta", "eternatus"}};
    String[] guardianDelPiso() {
        if (piso.guardian != null && !piso.guardian.equals("dusknoir")) return new String[]{piso.guardian, ""};
        return GUARDIANES[Math.floorMod(piso.orden, GUARDIANES.length)];
    }
    int estilo() { return Math.floorMod(piso.orden + (piso.master ? 2 : 0), 5); }
    String nombreEstilo() { return switch (estilo()) { case 0 -> "Horda"; case 1 -> "Élites"; case 2 -> "Cerco"; case 3 -> "Tormenta veloz"; default -> "Relevos"; }; }
    String descripcionEstilo() { return switch (estilo()) {
        case 0 -> "muchos enemigos a la vez";
        case 1 -> "pocos enemigos, todos élite y con modificadores";
        case 2 -> "aparecen rodeándolos";
        case 3 -> "enemigos veloces y frenéticos";
        default -> "llegan por tandas cortas, sin descanso"; }; }
    FloorDef.EnemyDef legendario() {
        int tier = Math.min(3, (piso.orden - 1) / 4 + (piso.master ? 1 : 0)); if (tier < 0) tier = 0;
        String[] l = LEGENDARIOS[tier];
        FloorDef.EnemyDef d = new FloorDef.EnemyDef(l[new Random().nextInt(l.length)], "tanque", 1); d.nivelExtra = 8; return d;
    }
    void oleada(Sala s) {
        if (estado != Estado.JUGANDO) return;
        s.oleada++;
        int st = estilo(), n = piso.enemigosPorSala + 1;
        boolean ultima = s.oleada >= piso.oleadasGuardian;
        List<ServerPlayerEntity> vs = vivos();
        switch (st) {
            case 0 -> { for (int i = 0; i < n + 3; i++) generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), false); }
            case 1 -> { for (int i = 0; i < Math.max(2, n / 2); i++) { Enemigo e = generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), true); if (e != null && e.mods.isEmpty()) { e.mods.add(i % 2 == 0 ? "regenerativo" : "protector"); e.nombre = prefijoMods(e) + e.nombre; etiqueta(e); } } }
            case 2 -> {
                ServerPlayerEntity c = vs.isEmpty() ? null : vs.get(0);
                for (int i = 0; i < n + 1; i++) {
                    BlockPos p = posAparicion(s, i);
                    if (c != null) { double a = Math.PI * 2 * i / (n + 1); BlockPos q = BlockPos.ofFloored(c.getX() + Math.cos(a) * 6, c.getY(), c.getZ() + Math.sin(a) * 6); if (mundo().isAir(q) && mundo().isAir(q.up()) && s.dentro(q.getX(), q.getY(), q.getZ())) p = q; }
                    generarEnemigo(s, elegirEnemigo(), p, i == 0);
                }
            }
            case 3 -> { for (int i = 0; i < n; i++) { Enemigo e = generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), false); if (e != null) { e.mods.add("veloz"); e.mods.add("frenetico"); e.nombre = "§b[Veloz] §4[Frenético] §r" + e.nombre; etiqueta(e); } } }
            default -> { oleadaEnCurso = true; despues(110, () -> oleadaEnCurso = false); for (int k = 0; k < 3; k++) { final int kk = k; despues(k * 50, () -> { if (estado == Estado.JUGANDO) for (int i = 0; i < Math.max(2, n / 2); i++) generarEnemigo(s, elegirEnemigo(), posAparicion(s, i + kk), false); }); } }
        }
        if (ultima) {
            oleadaEnCurso = true;
            despues(20, () -> {
                oleadaEnCurso = false;
                if (estado != Estado.JUGANDO) return;
                Enemigo l = generarEnemigo(s, legendario(), s.centro().up(1), true);
                if (l != null) { l.max *= 2.2; l.hp = l.max; l.danio *= 1.3; l.nombre = "§6§l★ LEGENDARIO §e" + l.nombre; etiqueta(l); Fx.animar(mundo(), l.e, "cry"); }
                for (ServerPlayerEntity p : jugadores()) { Txt.title(p, "§6§l★ LEGENDARIO ★", "§e" + (l == null ? "" : l.nombre.replaceAll("§.", "").replace("★ LEGENDARIO ", "")), 50); p.playSoundToPlayer(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 0.8f, 1.1f); }
            });
        }
        avisoSala(s, "&4" + Txt.BOMBA + " Oleada &f" + s.oleada + "/" + piso.oleadasGuardian + " &8· &c" + nombreEstilo() + (ultima ? " &6&l+ LEGENDARIO" : ""));
    }

    public FloorDef.EnemyDef elegirEnemigo() {
        int total = 0; for (FloorDef.EnemyDef d : piso.enemigos) total += Math.max(1, d.peso);
        int r = new Random().nextInt(Math.max(1, total));
        for (FloorDef.EnemyDef d : piso.enemigos) { r -= Math.max(1, d.peso); if (r < 0) return d; }
        FloorDef.EnemyDef d = new FloorDef.EnemyDef("geodude", "melee", 1); return d;
    }
    BlockPos posAparicion(Sala s, int i) {
        if (!s.spawns.isEmpty()) return s.spawns.get(i % s.spawns.size());
        Random r = new Random();
        for (int k = 0; k < 20; k++) {
            int x = s.min.getX() + 3 + r.nextInt(s.max.getX() - s.min.getX() - 5), z = s.min.getZ() + 3 + r.nextInt(s.max.getZ() - s.min.getZ() - 5);
            BlockPos p = new BlockPos(x, s.min.getY(), z);
            if (mundo().getBlockState(p).isAir() && mundo().getBlockState(p.up()).isAir()) return p;
        }
        return s.centro();
    }

    public Enemigo generarEnemigo(Sala s, FloorDef.EnemyDef d, BlockPos pos, boolean elite) {
        if (enemigos.size() >= Cfg.general.maxEnemigosPorInstancia || d == null) return null;
        int nivel = piso.nivelEnemigos + d.nivelExtra + (elite ? 5 : 0);
        PokemonEntity pe = Spawner.crear(mundo(), d.especie, d.props, nivel, pos);
        if (pe == null) return null;
        Enemigo en = new Enemigo(pe);
        en.rol = d.rol; en.elite = elite; en.sala = s; en.casa = pos;
        en.max = en.hp = Cfg.combate.hpEnemigoBase * (1 + nivel * Cfg.combate.escaladoNivelEnemigo) * piso.multHp * d.multHp
            * (d.rol.equals("tanque") ? 1.8 : d.rol.equals("veloz") ? 0.7 : 1) * (elite ? 2.5 : 1) * Cfg.general.dificultadVida;
        en.danio = Cfg.combate.danioEnemigoBase * (1 + nivel * 0.03) * piso.multDanio * (elite ? 1.4 : 1) * Cfg.general.dificultadDanio * dificultad.danio();
        en.max = en.hp = en.hp * dificultad.vida();
        Random rr = new Random();
        if (rr.nextDouble() < dificultad.probMod() * (elite ? 2 : 1)) {
            String[] mods = {"fortificado", "veloz", "regenerativo", "explosivo", "protector", "frenetico"};
            int n = 1 + (dificultad.probMod() > 0.4 && rr.nextBoolean() ? 1 : 0);
            for (int i = 0; i < n; i++) en.mods.add(mods[rr.nextInt(mods.length)]);
            if (en.mods.contains("fortificado")) { en.max *= 1.6; en.hp = en.max; }
        }
        Fx.animar(mundo(), pe, "cry");
        en.tipos = Spawner.tipos(pe.getPokemon());
        en.acciones = Accion.deMoveset(pe.getPokemon());
        encoger(pe.getPokemon(), pe);
        en.nombre = prefijoMods(en) + pe.getPokemon().getSpecies().getTranslatedName().getString();
        if (elite) { en.nombre = "§6§lÉLITE §e" + en.nombre; pe.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 20 * 60 * 30, 0, false, false)); }
        if (d.rol.equals("emboscada")) { pe.setInvisible(true); en.invisibleHasta = tick + 20 * 60; }
        enemigos.put(pe.getUuid(), en);
        if (s != null) s.enemigos.add(pe.getUuid());
        etiqueta(en);
        return en;
    }

    public void etiqueta(Enemigo en) {
        if (en.guardian) return;
        int pct = (int) Math.ceil(100 * Math.max(0, en.hp) / Math.max(1, en.max));
        String col = pct > 60 ? "§a" : pct > 30 ? "§e" : "§c";
        Rf.call(en.e.getPokemon(), "setNickname", Txt.t((en.nombre == null ? "" : en.nombre) + " " + col + "❤" + (int) Math.ceil(en.hp)));
    }

    public void quitarEnemigo(Enemigo en, boolean muerto) {
        enemigos.remove(en.e.getUuid());
        if (en.sala != null) en.sala.enemigos.remove(en.e.getUuid());
        if (muerto) {
            ServerWorld w = mundo();
            w.spawnParticles(ParticleTypes.POOF, en.e.getX(), en.e.getY() + 0.8, en.e.getZ(), 20, 0.4, 0.5, 0.4, 0.02);
            if (!en.clon) { kills++; if (en.sala != null && en.sala.tipo == Sala.Tipo.MINIBOSS && en.elite && en.nombre != null && en.nombre.contains("MINIBOSS")) minibossMuerto = true; }
            Drops.alMorir(this, en);
            if (en.ultimoGolpe != null && !en.clon) {
                ServerPlayerEntity k = QuantumDungeons.server.getPlayerManager().getPlayer(en.ultimoGolpe);
                if (k != null) {
                    Equipo.Totales tk = Equipo.de(k.getUuid());
                    if (tk.tiene("rapidez")) k.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 60, 1, false, false));
                    if (tk.tiene("explosivo") && !en.jefe && Math.random() < 0.3) {
                        Vec3d c0 = en.e.getPos();
                        mundo().spawnParticles(ParticleTypes.EXPLOSION, c0.x, c0.y + 0.5, c0.z, 1, 0, 0, 0, 0);
                        mundo().playSound(null, en.e.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.6f, 1.3f);
                        double dd = 4 + tk.get(Stat.DANIO_ELEMENTAL);
                        for (Enemigo o2 : new ArrayList<>(enemigos.values())) if (o2 != en && o2.vivo() && !o2.guardian && o2.e.squaredDistanceTo(en.e) < 9) danarEnemigo(o2, dd, "fire", k.getUuid(), false);
                    }
                }
            }
            if (en.cripta) { criptas++; avisoTodos("&8" + Txt.CHECK + " Cripta purificada &7(" + criptas + ", bonus máx. 5)"); }
            if (en.mimic) { mimicMuerto = true; avisoTodos("&6" + Txt.TROFEO + " ¡Mimic derrotado! &7(+2 bonus)"); }
            if (en.sala != null && en.sala.puzle != null) en.sala.puzle.muerte(this, en);
            if (en.mods.contains("explosivo")) {
                Vec3d c = en.e.getPos();
                circulo(mundo(), c, 3.5, ParticleTypes.FLAME, 24);
                despues(15, () -> { mundo().spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 2, 0.5, 0.3, 0.5, 0); golpearEn(c.add(0, 0.5, 0), 3.5, en.danio * 1.5, "fire", false, null, null, null); });
            }
        }
        if (!en.e.isRemoved()) en.e.discard();
    }

    // ------------------------------------------------------------------ daño
    public void danarEnemigo(Enemigo en, double d, String tipo, UUID autor, boolean critico) {
        if (en == null || !en.vivo() || en.guardian) return;
        if (en.escudoHasta > tick || (jefe != null && en.jefe && jefe.inmune())) {
            mundo().spawnParticles(ParticleTypes.ENCHANTED_HIT, en.e.getX(), en.e.getY() + 1, en.e.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
            if (autor != null) { ServerPlayerEntity p = QuantumDungeons.server.getPlayerManager().getPlayer(autor); if (p != null) Txt.bar(p, "§b" + Txt.ESCUDO + " ¡Inmune! §7" + (en.jefe && jefe != null && jefe.inmune() ? jefe.motivoInmune() : "Está protegido un instante: espera a que baje el escudo.")); }
            Fx.numero(mundo(), en.e, "§b§l" + Txt.ESCUDO + " INMUNE");
            return;
        }
        double m = tipo == null ? 1 : Tipos.mult(tipo, en.tipos);
        Integer marca = marcado.get(en.e.getUuid());
        if (marca != null && marca > tick) m *= 1.25;
        for (Enemigo o : enemigos.values()) if (o != en && o.mods.contains("protector") && o.vivo() && o.e.squaredDistanceTo(en.e) < 36) { m *= 0.7; break; }
        double dano = Math.max(0.5, d * m);
        if (en.jefe && jefe != null) dano = jefe.limitarDanio(dano);
        if (tipo != null && !en.jefe && Math.random() < 0.2) estadoEnemigo(en, tipo, dano);
        en.hp -= dano;
        if (autor != null && miembros.contains(autor)) en.ultimoGolpe = autor;
        Fx.golpe(mundo(), en.e);
        String num = (m >= 2 ? "§6§l" : m < 1 ? "§7" : critico ? "§e§l" : "§f") + "-" + (dano >= 10 ? String.valueOf((int) Math.round(dano)) : String.format(java.util.Locale.ROOT, "%.1f", dano))
            + (critico ? " ✦" : "") + (m >= 2 ? " §6¡Eficaz!" : m < 1 ? " §8(resiste)" : "");
        Fx.numero(mundo(), en.e, num);
        if (Math.random() < 0.25) Fx.animar(mundo(), en.e, "recoil");
        if (autor != null) en.sumarAmenaza(autor, dano * (miembros.contains(autor) ? clase(autor).amenaza : 1));
        mundo().spawnParticles(critico ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR, en.e.getX(), en.e.getY() + 1.2, en.e.getZ(), critico ? 10 : 4, 0.3, 0.3, 0.3, 0.1);
        if (en.clon) { en.hp = 0; quitarEnemigo(en, true); mundo().playSound(null, en.e.getBlockPos(), SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.HOSTILE, 1, 1); return; }
        if (en.hp <= 0) {
            if (en.jefe && jefe != null) { jefe.muerto(); return; }
            quitarEnemigo(en, true);
        } else etiqueta(en);
        if (en.jefe && jefe != null) jefe.actualizarBarra();
    }

    /** Golpe de un enemigo a un objetivo (jugador o Pokémon aliado). */
    public void danarObjetivo(Entity obj, double d, String tipo, Enemigo src) {
        if (obj instanceof ServerPlayerEntity p) {
            if (fantasmas.contains(p.getUuid()) || !p.isAlive()) return;
            if (protegido(p)) return;
            Equipo.Totales t = Equipo.de(p.getUuid());
            double def = t.get(Stat.DEFENSA);
            Integer bd = buffDefensaHasta.get(p.getUuid());
            if (bd != null && bd > tick) def += buffDefensa.getOrDefault(p.getUuid(), 0.0);
            double reduccion = def / (def + 50.0);
            double dano = d * clase(p.getUuid()).reduccion / bendDefensa / (1 + net.quantum.dungeons.reward.Reliquias.bono(p.getUuid(), "defensa")) * (1 - reduccion);
            if (src != null) { dano *= src.potenciado; if (src.mods.contains("frenetico") && src.hp < src.max * 0.5) dano *= 1.4; }
            ultimoGolpeRecibido.put(p.getUuid(), tick);
            if (t.tiene("egida") && egidaListo.getOrDefault(p.getUuid(), 0) <= tick) {
                egidaListo.put(p.getUuid(), tick + 400);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 160, 1, false, false));
                mundo().spawnParticles(ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1, p.getZ(), 12, 0.5, 0.6, 0.5, 0.1);
            }
            if (t.tiene("espinas") && src != null && src.vivo() && !src.jefe) danarEnemigo(src, dano * 0.2, null, p.getUuid(), false);
            p.damage(Danio.de(mundo(), src != null ? src.e : null), (float) dano);
            if (tipo != null && Math.random() < 0.2) estadoJugador(p, tipo);
        } else if (obj instanceof PokemonEntity a && aliados.containsKey(a.getUuid())) {
            danarAliado(a, d * 3 * Tipos.mult(tipo, Spawner.tipos(a.getPokemon())));
        }
    }

    public void danarAliado(PokemonEntity a, double d) {
        Integer esc = aliadoEscudo.get(a.getUuid());
        if (esc != null && esc > tick) return;
        double[] hp = aliadoHp.get(a.getPokemon().getUuid());
        if (hp == null) return;
        UUID duenoA = aliadoDueno.get(a.getUuid());
        if (duenoA != null && Equipo.de(duenoA).tiene("orden")) d *= 0.8;
        hp[0] -= d;
        mundo().spawnParticles(ParticleTypes.DAMAGE_INDICATOR, a.getX(), a.getY() + 1, a.getZ(), 3, 0.3, 0.3, 0.3, 0.1);
        if (hp[0] <= 0) {
            hp[0] = 0;
            aliadoDebilitado.add(a.getPokemon().getUuid());
            UUID dueno = aliadoDueno.get(a.getUuid());
            ServerPlayerEntity p = dueno == null ? null : QuantumDungeons.server.getPlayerManager().getPlayer(dueno);
            if (p != null) Txt.msg(p, "&c" + Txt.CRUZ + " " + a.getPokemon().getSpecies().getTranslatedName().getString() + " se debilitó en la mazmorra. &7Saca otro Pokémon. &8(Tu Pokémon del survival no pierde vida.)");
            Rf.call(a.getPokemon(), "recall");
            aliados.remove(a.getUuid());
        }
    }

    /** Aplica una acción de movimiento en tiempo real. aliado=true golpea enemigos. */
    public void ejecutar(Accion a, LivingEntity atacante, Entity objetivo, double danio, boolean aliado, UUID autor, Enemigo src) {
        ServerWorld w = mundo();
        ParticleEffect pt = Tipos.particula(a.tipo());
        if (atacante instanceof PokemonEntity) Fx.animar(w, atacante, switch (a.forma()) { case MELEE, EMBESTIDA -> "physical"; case ESCUDO, CURAR, POTENCIAR -> "status"; default -> "special"; });
        Vec3d o = atacante.getPos().add(0, atacante.getHeight() * 0.6, 0);
        Vec3d t = objetivo != null ? objetivo.getPos().add(0, objetivo.getHeight() * 0.5, 0) : o.add(atacante.getRotationVector().multiply(6));
        switch (a.forma()) {
            case MELEE -> {
                if (objetivo == null || objetivo.squaredDistanceTo(atacante) > (a.alcance() + 1.2) * (a.alcance() + 1.2)) return;
                w.spawnParticles(ParticleTypes.SWEEP_ATTACK, t.x, t.y, t.z, 1, 0, 0, 0, 0);
                w.spawnParticles(pt, t.x, t.y, t.z, 8, 0.3, 0.3, 0.3, 0.05);
                golpearEn(t, 1.6, danio, a.tipo(), aliado, autor, src, objetivo);
            }
            case EMBESTIDA -> {
                if (objetivo == null) return;
                linea(w, o, t, aliado ? pt : ParticleTypes.END_ROD);
                Runnable r = () -> {
                    if (!atacante.isAlive()) return;
                    Vec3d dir = t.subtract(o).normalize();
                    Vec3d fin = t.subtract(dir.multiply(1.2));
                    atacante.requestTeleport(fin.x, objetivo.getY(), fin.z);
                    w.spawnParticles(pt, fin.x, fin.y, fin.z, 15, 0.5, 0.5, 0.5, 0.05);
                    golpearEn(fin, 2.2, danio * 1.1, a.tipo(), aliado, autor, src, null);
                };
                if (aliado) r.run(); else despues(10, r);
            }
            case PROYECTIL -> {
                Vec3d v = t.subtract(o).normalize().multiply(aliado ? 1.3 : 0.8);
                Proyectil p = new Proyectil(o, v, 30, danio, a.tipo(), aliado);
                p.autor = autor; p.origen = src;
                proyectiles.add(p);
                w.playSound(null, atacante.getBlockPos(), SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.HOSTILE, 0.5f, 1.4f);
            }
            case LASER -> {
                Vec3d dir = t.subtract(o).normalize();
                Vec3d fin = o.add(dir.multiply(a.alcance()));
                Runnable r = () -> {
                    linea(w, o, fin, pt);
                    for (double k = 0; k <= a.alcance(); k += 1) golpearEn(o.add(dir.multiply(k)), a.area(), danio / 3.0, a.tipo(), aliado, autor, src, null);
                };
                if (aliado) r.run(); else { linea(w, o, fin, ParticleTypes.END_ROD); despues(15, r); }
            }
            case AREA -> {
                Vec3d c = atacante.getPos();
                Runnable r = () -> {
                    circulo(w, c, a.area(), pt, 32);
                    golpearEn(c.add(0, 0.5, 0), a.area(), danio, a.tipo(), aliado, autor, src, null);
                };
                if (aliado) r.run(); else { circulo(w, c, a.area(), ParticleTypes.FLAME, 24); despues(15, r); }
            }
            case ESCUDO -> {
                if (src != null) { if (src.escudoHasta < tick - 100) { src.escudoHasta = tick + 20; Fx.numero(w, atacante, "§b" + Txt.ESCUDO + " Protección"); } }
                else aliadoEscudo.put(atacante.getUuid(), tick + 40);
                w.spawnParticles(ParticleTypes.ENCHANT, o.x, o.y, o.z, 20, 0.5, 0.6, 0.5, 0.5);
            }
            case CURAR -> {
                if (src != null) { src.hp = Math.min(src.max, src.hp + src.max * 0.2 * (piso.modificadores.contains("curacion_reducida") ? 0.5 : 1)); etiqueta(src); }
                else if (atacante instanceof PokemonEntity pe) { double[] hp = aliadoHp.get(pe.getPokemon().getUuid()); if (hp != null) hp[0] = Math.min(hp[1], hp[0] + hp[1] * 0.25); }
                w.spawnParticles(ParticleTypes.HEART, o.x, o.y + 0.5, o.z, 6, 0.4, 0.4, 0.4, 0.1);
            }
            case POTENCIAR -> {
                if (src != null) { src.potenciado = 1.3; despues(100, () -> src.potenciado = 1); }
                w.spawnParticles(ParticleTypes.ANGRY_VILLAGER, o.x, o.y + 0.5, o.z, 4, 0.4, 0.4, 0.4, 0.1);
            }
        }
    }

    /** Daño en un punto: a enemigos (aliado) o a jugadores/aliados (hostil). */
    public void golpearEn(Vec3d c, double radio, double danio, String tipo, boolean aliado, UUID autor, Enemigo src, Entity preferido) {
        double r2 = radio * radio;
        if (aliado) {
            for (Enemigo en : new ArrayList<>(enemigos.values()))
                if (en.vivo() && (en.e == preferido || en.e.getPos().add(0, en.e.getHeight() / 2, 0).squaredDistanceTo(c) <= r2)) danarEnemigo(en, danio, tipo, autor, false);
        } else {
            for (ServerPlayerEntity p : vivos()) if (p == preferido || p.getPos().add(0, 1, 0).squaredDistanceTo(c) <= r2) danarObjetivo(p, danio, tipo, src);
            for (PokemonEntity a : new ArrayList<>(aliados.values())) if (a == preferido || a.getPos().add(0, 0.5, 0).squaredDistanceTo(c) <= r2) danarObjetivo(a, danio, tipo, src);
        }
    }

    public static void linea(ServerWorld w, Vec3d a, Vec3d b, ParticleEffect pt) {
        if (!Cfg.general.particulas) return;
        Vec3d d = b.subtract(a); double l = d.length(); Vec3d u = d.normalize();
        for (double k = 0; k <= l; k += 0.6) { Vec3d p = a.add(u.multiply(k)); w.spawnParticles(pt, p.x, p.y, p.z, 1, 0, 0, 0, 0); }
    }
    public static void circulo(ServerWorld w, Vec3d c, double r, ParticleEffect pt, int n) {
        if (!Cfg.general.particulas) return;
        for (int i = 0; i < n; i++) { double a = Math.PI * 2 * i / n; w.spawnParticles(pt, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0); }
    }

    void proyectiles(ServerWorld w) {
        for (Iterator<Proyectil> it = proyectiles.iterator(); it.hasNext(); ) {
            Proyectil p = it.next();
            p.pos = p.pos.add(p.vel);
            p.vida--;
            w.spawnParticles(Tipos.particula(p.tipo), p.pos.x, p.pos.y, p.pos.z, 2, 0.05, 0.05, 0.05, 0);
            boolean choca = !w.getBlockState(BlockPos.ofFloored(p.pos)).isAir();
            boolean golpe = false;
            if (p.aliado) {
                for (Enemigo en : enemigos.values()) if (en.vivo() && !en.guardian && en.e.getPos().add(0, en.e.getHeight() / 2, 0).squaredDistanceTo(p.pos) <= p.radio * p.radio) { golpe = true; break; }
            } else {
                for (ServerPlayerEntity pl : vivos()) if (pl.getPos().add(0, 1, 0).squaredDistanceTo(p.pos) <= p.radio * p.radio) { golpe = true; break; }
                if (!golpe) for (PokemonEntity a : aliados.values()) if (a.getPos().add(0, 0.5, 0).squaredDistanceTo(p.pos) <= p.radio * p.radio) { golpe = true; break; }
            }
            if (golpe || choca || p.vida <= 0) {
                if (golpe && p.aliado && p.distancia && p.autor != null) {
                    ServerPlayerEntity dueno = QuantumDungeons.server.getPlayerManager().getPlayer(p.autor);
                    Enemigo cerca = null; double mejor = 1e9;
                    for (Enemigo en : enemigos.values()) { double dd = en.e.getPos().add(0, en.e.getHeight() / 2, 0).squaredDistanceTo(p.pos); if (en.vivo() && !en.guardian && dd < mejor) { mejor = dd; cerca = en; } }
                    if (cerca != null) { danarEnemigo(cerca, p.danio, "normal".equals(p.tipo) ? null : p.tipo, p.autor, p.critico); if (dueno != null) alGolpear(dueno, cerca, p.danio, p.critico, true); }
                } else if (golpe) golpearEn(p.pos, p.radio + 0.6, p.danio, p.tipo, p.aliado, p.autor, p.origen, null);
                w.spawnParticles(Tipos.particula(p.tipo), p.pos.x, p.pos.y, p.pos.z, 10, 0.3, 0.3, 0.3, 0.05);
                it.remove();
            }
        }
    }

    void flechas(ServerWorld w) {
        for (Sala s : salas.values()) {
            if (s.estado != Sala.Estado.ACTIVA || s.enemigos.isEmpty()) continue;
            for (PersistentProjectileEntity f : w.getEntitiesByClass(PersistentProjectileEntity.class, s.caja(), x -> x.getOwner() instanceof ServerPlayerEntity o && miembros.contains(o.getUuid()))) {
                for (Enemigo en : new ArrayList<>(enemigos.values())) {
                    if (!en.vivo() || en.e.squaredDistanceTo(f) > 2.6) continue;
                    ServerPlayerEntity o = (ServerPlayerEntity) f.getOwner();
                    // flechas de arcos del survival: daño mínimo (el equipo de fuera no sirve aquí)
                    danarEnemigo(en, 1, null, o.getUuid(), false);
                    f.discard();
                    break;
                }
            }
        }
    }

    /**
     * Daño saliente del jugador según su equipo de mazmorra (no usa armas ni encantamientos del survival).
     * Devuelve {daño, 1 si es crítico}.
     */
    public double[] danioJugador(ServerPlayerEntity p, Enemigo en, boolean elemental, double escala, double critExtra) {
        Equipo.Totales t = Equipo.de(p.getUuid());
        Clases.Def c = clase(p.getUuid());
        double fis = t.get(Stat.DANIO_FISICO), ele = t.get(Stat.DANIO_ELEMENTAL);
        double base = 2 + (elemental ? ele + fis * 0.35 : fis + ele * 0.35);
        double fuerza = 1 + t.get(Stat.FUERZA) + net.quantum.dungeons.reward.Reliquias.bono(p.getUuid(), "danio");
        Integer bf = buffFuerzaHasta.get(p.getUuid());
        if (bf != null && bf > tick) fuerza += buffFuerza.getOrDefault(p.getUuid(), 0.0);
        double d = base * escala * fuerza * c.danio * bendFuerza * Cfg.combate.danioBaseJugador;
        Integer f = furia.get(p.getUuid());
        if (f != null && f > tick) d *= 1.6;
        if (t.tiene("furia_baja") && p.getHealth() < p.getMaxHealth() * 0.4) d *= 1.3;
        if (en != null) {
            if (t.tiene("cazador") && en.elite && !en.jefe) d *= 1.2;
            if (t.tiene("matagigantes") && en.jefe) d *= 1.15;
        }
        double prob = c.critico + t.get(Stat.PROB_CRITICO) + critExtra + net.quantum.dungeons.reward.Reliquias.bono(p.getUuid(), "critico");
        boolean crit = Math.random() < Math.min(0.85, prob);
        if (crit) d *= 1.5 + t.get(Stat.DANIO_CRITICO);
        return new double[]{d, crit ? 1 : 0};
    }
    /** Efectos tras golpear: robo de vida, conjuntos y reliquias. */
    public void alGolpear(ServerPlayerEntity p, Enemigo en, double d, boolean crit, boolean distancia) {
        Equipo.Totales t = Equipo.de(p.getUuid());
        double robo = t.get(Stat.ROBO_VIDA) + clase(p.getUuid()).robo;
        if (robo > 0) p.heal((float) Math.min(4, d * robo));
        if (crit && t.tiene("filo")) { int[] cd = cds.get(p.getUuid()); if (cd != null && cd[0] > tick) cd[0] = Math.max(tick, cd[0] - 20); }
        if (distancia && t.tiene("ceniza") && en != null) marcado.put(en.e.getUuid(), tick + 100);
    }
    /** Recarga de habilidades con la reducción de recarga del equipo (máximo 40%). */
    public int recarga(UUID u, int ticks) { return (int) Math.round(ticks * (1 - Math.min(0.4, Equipo.de(u).get(Stat.REDUCCION_RECARGA)))); }
    public double curacion(UUID u) { return 1 + Equipo.de(u).get(Stat.CURACION); }

    /** Golpe cuerpo a cuerpo del jugador a un enemigo. */
    public void golpeJugador(ServerPlayerEntity p, Enemigo en) {
        if (fantasmas.contains(p.getUuid())) return;
        Clases.Def c = clase(p.getUuid());
        Equipo.Totales t = Equipo.de(p.getUuid());
        // solo cuenta el arma de mazmorra que lleva en la mano; las de distancia golpean flojo
        boolean conArma = t.piezaArma != null && t.piezaArma.uid.equals(net.quantum.dungeons.gear.Armas.uid(p.getMainHandStack()));
        float carga = p.getAttackCooldownProgress(0.5f);
        double escala = (0.2 + carga * carga * 0.8) * (conArma ? (t.arma.distancia() ? 0.35 : 1) : 0.3);
        if (conArma && t.arma.tipo.equals("martillo")) escala *= 1.15;
        boolean salto = carga > 0.9 && p.fallDistance > 0 && !p.isOnGround();
        double[] r = danioJugador(p, en, false, escala, salto ? 1 : 0);
        double d = r[0] * (conArma ? Habilidades.alGolpear(this, p, en) : 1); boolean crit = r[1] > 0;
        if (c.id.equals("asesino") && carga > 0.8) { int k = combo.merge(p.getUuid(), 1, Integer::sum); if (k % 3 == 0 && !crit) { crit = true; d *= 1.5 + t.get(Stat.DANIO_CRITICO); Txt.bar(p, "§c§l¡COMBO x" + k + "!"); } } else if (carga < 0.5) combo.put(p.getUuid(), 0);
        p.resetLastAttackedTicks();
        danarEnemigo(en, d, null, p.getUuid(), crit);
        alGolpear(p, en, d, crit, false);
        if (conArma && Habilidades.resonando(this, p.getUuid()) && en.vivo()) { danarEnemigo(en, d * 0.5, null, p.getUuid(), false); mundo().spawnParticles(ParticleTypes.NOTE, en.e.getX(), en.e.getY() + 1.6, en.e.getZ(), 3, 0.3, 0.2, 0.3, 0.5); }
        if (conArma && t.arma.tipo.equals("martillo") && carga > 0.9) {
            Vec3d o = en.e.getPos();
            mundo().spawnParticles(ParticleTypes.EXPLOSION, o.x, o.y + 0.2, o.z, 1, 0, 0, 0, 0);
            for (Enemigo o2 : new ArrayList<>(enemigos.values())) if (o2 != en && o2.vivo() && !o2.guardian && o2.e.squaredDistanceTo(en.e) < 9) danarEnemigo(o2, d * 0.4, null, p.getUuid(), false);
        }
        if (conArma && t.arma.tipo.equals("lanza")) {
            Vec3d dir = p.getRotationVector().normalize();
            for (Enemigo o2 : new ArrayList<>(enemigos.values())) if (o2 != en && o2.vivo() && !o2.guardian && o2.e.squaredDistanceTo(en.e) < 4 && o2.e.getPos().subtract(p.getPos()).normalize().dotProduct(dir) > 0.8) danarEnemigo(o2, d * 0.5, null, p.getUuid(), false);
        }
        mundo().playSound(null, en.e.getBlockPos(), crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 0.8f, 1);
    }

    /** Clic derecho con un arma de distancia de mazmorra: proyectil del servidor (sin flechas reales). */
    public void disparar(ServerPlayerEntity p) {
        if (fantasmas.contains(p.getUuid()) || estado != Estado.JUGANDO) return;
        Equipo.Totales t = Equipo.de(p.getUuid());
        if (t.arma == null || !t.arma.distancia()) return;
        Integer cd = cdDisparo.get(p.getUuid());
        int rec = switch (t.arma.tipo) { case "ballesta" -> 22; case "baculo" -> 18; default -> 14; };
        if (cd != null && cd > tick) return;
        boolean magia = t.arma.tipo.equals("baculo");
        if (magia && !gastarMana(p, 6)) return;
        cdDisparo.put(p.getUuid(), tick + rec);
        double esc = switch (t.arma.tipo) { case "ballesta" -> 1.25; case "baculo" -> 1.0; default -> 0.9; };
        if (clase(p.getUuid()).id.equals("arquero") && !magia) esc *= 1.3;
        String tipo = elementoArma(t.arma.id);
        Vec3d dir = p.getRotationVector();
        double[] r = danioJugador(p, null, magia, esc, 0);
        Proyectil pr = new Proyectil(p.getEyePos().add(dir.multiply(0.6)), dir.multiply(magia ? 1.3 : 2.0), 28, r[0], tipo == null ? "normal" : tipo, true);
        pr.autor = p.getUuid(); pr.radio = magia ? 1.8 : 1.1; pr.critico = r[1] > 0; pr.distancia = true;
        proyectiles.add(pr);
        mundo().playSound(null, p.getBlockPos(), magia ? SoundEvents.ENTITY_EVOKER_CAST_SPELL : t.arma.tipo.equals("ballesta") ? SoundEvents.ITEM_CROSSBOW_SHOOT : SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 0.7f, 1.1f);
    }
    /** Tipo elemental del proyectil de cada arma de distancia (null = normal). */
    public static String elementoArma(String id) {
        return switch (id) {
            case "baculo_vacio" -> "psychic"; case "arco_tormentas", "boltfeeder_crossbow" -> "electric";
            case "rimefrost_wand" -> "ice"; case "nightfall_bow" -> "dark"; case "emberheart_fire_staff" -> "fire";
            case "tidebreaker_trident" -> "water"; case "death_crossbow" -> "ghost"; default -> null; };
    }

    // ------------------------------------------------------------------ Pokémon aliados
    void aliados(ServerWorld w) {
        Set<UUID> vistos = new HashSet<>();
        for (ServerPlayerEntity p : jugadores()) {
            if (fantasmas.contains(p.getUuid())) continue;
            int activos = 0;
            for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) {
                if (pk == null) continue;
                PokemonEntity a = pk.getEntity();
                if (a == null || !a.isAlive()) continue;
                if (aliadoDebilitado.contains(pk.getUuid()) || ++activos > 1) {
                    Rf.call(pk, "recall");
                    Txt.bar(p, aliadoDebilitado.contains(pk.getUuid()) ? "§cEse Pokémon está debilitado en esta expedición." : "§cSolo puedes tener un Pokémon fuera en la mazmorra.");
                    continue;
                }
                String esp = pk.getSpecies().getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                if (Cfg.general.prohibidos.contains(esp)) {
                    Rf.call(pk, "recall");
                    Txt.msg(p, "&c" + Txt.CRUZ + " &f" + pk.getSpecies().getTranslatedName().getString() + " &cestá prohibido en las mazmorras. &7Elige otro compañero.");
                    continue;
                }
                vistos.add(a.getUuid());
                if (!aliados.containsKey(a.getUuid())) {
                    encoger(pk, a);
                    String rol = rolAliado(pk);
                    aliadoRol.put(pk.getUuid(), rol);
                    Txt.msg(p, "&b" + Txt.ESTRELLA + " &f" + pk.getSpecies().getTranslatedName().getString() + " &7luchará como " + switch (rol) {
                        case "sanador" -> "&a❤ Sanador &7(te cura cada cierto tiempo)";
                        case "protector" -> "&9⛨ Protector &7(te da escudo y resistencia)";
                        case "distancia" -> "&d✦ Atacante a distancia &7(mantiene distancia)";
                        default -> "&c⚔ Atacante cuerpo a cuerpo"; });
                    aliados.put(a.getUuid(), a); aliadoDueno.put(a.getUuid(), p.getUuid());
                    double max = Math.max(40, Rf.stat(pk, "HP", 100) * Cfg.combate.hpAliadoPorStat) * (1 + poderPokemon(pk) * 0.03);
                    aliadoHp.putIfAbsent(pk.getUuid(), new double[]{max, max});
                    aliadoAcciones.put(pk.getUuid(), Accion.deMoveset(pk));
                }
                comandarAliado(p, a, pk);
            }
        }
        aliados.keySet().removeIf(u -> !vistos.contains(u));
    }

    public final Map<UUID, String> aliadoRol = new HashMap<>();
    final Map<UUID, Integer> aliadoApoyo = new HashMap<>();
    static final Set<String> CURAS = Set.of("recover", "softboiled", "wish", "healpulse", "moonlight", "synthesis", "morningsun", "roost", "lifedew",
        "junglehealing", "aromatherapy", "healbell", "milkdrink", "slackoff", "shoreup", "floralhealing", "rest", "lunarblessing", "pollenpuff", "drainingkiss");
    static final Set<String> DEFENSAS = Set.of("protect", "reflect", "lightscreen", "wideguard", "auroraveil", "irondefense", "barrier", "kingsshield",
        "spikyshield", "banefulbunker", "cottonguard", "acidarmor", "amnesia", "safeguard", "matblock", "obstruct", "silktrap");
    static final Set<String> SANADORES = Set.of("chansey", "blissey", "audino", "comfey", "alcremie", "hatterene", "clefable", "wigglytuff", "florges", "togekiss", "sylveon", "indeedee", "bellossom", "happiny");
    String rolAliado(Pokemon pk) {
        String esp = pk.getSpecies().getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        int cura = 0, def = 0;
        try {
            for (Object m : (Iterable<?>) Rf.call(Rf.call(pk, "getMoveSet"), "getMoves")) {
                String n = Rf.str(m, "getName", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
                if (CURAS.contains(n)) cura++; if (DEFENSAS.contains(n)) def++;
            }
        } catch (Throwable ignored) {}
        double at = Rf.stat(pk, "ATTACK", 80), sa = Rf.stat(pk, "SPECIAL_ATTACK", 80), de = Rf.stat(pk, "DEFENCE", 80) + Rf.stat(pk, "SPECIAL_DEFENCE", 80);
        if (SANADORES.contains(esp) || cura >= 1 && sa + at < de * 1.4) return "sanador";
        if (def >= 1 && de > (at + sa) * 1.1) return "protector";
        return sa > at * 1.1 ? "distancia" : "melee";
    }
    /** Encoge a los Pokémon gigantes mientras están en la mazmorra; se restaura al salir. */
    public static void encoger(Pokemon pk, net.minecraft.entity.Entity e) {
        try {
            if (e == null || pk.getPersistentData().contains("qd_escala")) return;
            double w = e.getWidth();
            if (w <= Cfg.general.anchoMaximo) return;
            float orig = (float) Rf.num(pk, "getScaleModifier", 1.0);
            pk.getPersistentData().putFloat("qd_escala", orig);
            Rf.call(pk, "setScaleModifier", (float) (orig * Cfg.general.anchoMaximo / w));
            e.calculateDimensions();
        } catch (Throwable ignored) {}
    }
    public static void restaurarEscala(Pokemon pk) {
        try {
            if (pk == null || !pk.getPersistentData().contains("qd_escala")) return;
            Rf.call(pk, "setScaleModifier", pk.getPersistentData().getFloat("qd_escala"));
            pk.getPersistentData().remove("qd_escala");
            if (pk.getEntity() != null) pk.getEntity().calculateDimensions();
        } catch (Throwable ignored) {}
    }
    /** Apoyo según el rol del compañero: curar o proteger al dueño (y a quien esté cerca). */
    void apoyoAliado(ServerPlayerEntity p, PokemonEntity a, Pokemon pk) {
        String rol = aliadoRol.getOrDefault(pk.getUuid(), "melee");
        if (!rol.equals("sanador") && !rol.equals("protector")) return;
        int prox = aliadoApoyo.getOrDefault(pk.getUuid(), 0);
        if (tick < prox) return;
        ServerWorld w = mundo();
        if (rol.equals("sanador")) {
            ServerPlayerEntity herido = null;
            for (ServerPlayerEntity o : vivos()) if (o.squaredDistanceTo(a) < 144 && (herido == null || o.getHealth() / o.getMaxHealth() < herido.getHealth() / herido.getMaxHealth())) herido = o;
            if (herido == null || herido.getHealth() >= herido.getMaxHealth() - 1) return;
            Fx.animar(w, a, "status");
            linea(w, a.getPos().add(0, 1, 0), herido.getPos().add(0, 1, 0), ParticleTypes.HEART);
            herido.heal(6);
            w.spawnParticles(ParticleTypes.HEART, herido.getX(), herido.getY() + 2, herido.getZ(), 6, 0.4, 0.3, 0.4, 0.1);
            w.playSound(null, herido.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.4f, 1.8f);
            Txt.bar(herido, "§a❤ " + a.getPokemon().getSpecies().getTranslatedName().getString() + " te curó");
            aliadoApoyo.put(pk.getUuid(), tick + 120);
        } else {
            boolean peligro = false;
            for (Enemigo en : enemigos.values()) if (en.vivo() && !en.guardian && en.e.squaredDistanceTo(p) < 64) { peligro = true; break; }
            if (!peligro) return;
            Fx.animar(w, a, "status");
            for (ServerPlayerEntity o : vivos()) if (o.squaredDistanceTo(a) < 100) {
                o.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 80, 1, false, true));
                o.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 120, 0, false, true));
                circulo(w, o.getPos().add(0, 0.2, 0), 1.2, ParticleTypes.ENCHANT, 20);
            }
            Txt.bar(p, "§9⛨ " + a.getPokemon().getSpecies().getTranslatedName().getString() + " protege al grupo");
            w.playSound(null, a.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), SoundCategory.PLAYERS, 0.7f, 1.2f);
            aliadoApoyo.put(pk.getUuid(), tick + 160);
        }
    }

    void comandarAliado(ServerPlayerEntity p, PokemonEntity a, Pokemon pk) {
        String modo = modoAliado.getOrDefault(p.getUuid(), "atacar");
        if (modo.equals("quieto")) { a.getNavigation().stop(); return; }
        apoyoAliado(p, a, pk);
        Enemigo obj = null; double mejor = 16 * 16;
        if (modo.equals("atacar")) for (Enemigo en : enemigos.values()) {
            if (!en.vivo() || en.guardian || (en.e.isInvisible() && !en.jefe)) continue;
            double d = en.e.squaredDistanceTo(p);
            if (d < mejor) { mejor = d; obj = en; }
        }
        if (obj == null) {
            if (a.squaredDistanceTo(p) > 25) a.getNavigation().startMovingTo(p, 1.2);
            return;
        }
        List<Accion> acc = aliadoAcciones.getOrDefault(pk.getUuid(), List.of());
        if (acc.isEmpty()) return;
        int idx = aliadoIdx.getOrDefault(pk.getUuid(), 0);
        Accion ac = acc.get(idx % acc.size());
        String rol = aliadoRol.getOrDefault(pk.getUuid(), "melee");
        // los de distancia y apoyo prefieren sus movimientos a distancia y no se meten en el cuerpo a cuerpo
        if (!rol.equals("melee")) for (int k = 0; k < acc.size() && (ac.forma() == Accion.Forma.MELEE || ac.forma() == Accion.Forma.EMBESTIDA); k++) ac = acc.get((idx + k) % acc.size());
        double alcance = ac.forma() == Accion.Forma.MELEE ? 2.5 : ac.forma() == Accion.Forma.AREA ? ac.area() : ac.forma() == Accion.Forma.EMBESTIDA ? 7 : 12;
        double dist = Math.sqrt(a.squaredDistanceTo(obj.e));
        double ideal = rol.equals("melee") ? alcance : Math.min(alcance, 8);
        if (dist > ideal) a.getNavigation().startMovingTo(obj.e, 1.35);
        else if (!rol.equals("melee") && dist < 4) { Vec3d at = a.getPos().subtract(obj.e.getPos()).normalize().multiply(3).add(a.getPos()); a.getNavigation().startMovingTo(at.x, at.y, at.z, 1.3); }
        else a.getNavigation().stop();
        a.getLookControl().lookAt(obj.e, 30, 30);
        int cd = aliadoCd.getOrDefault(pk.getUuid(), 0) - 5;
        aliadoCd.put(pk.getUuid(), cd);
        if (cd > 0 || dist > alcance + 0.5) return;
        boolean especial = ac.forma() == Accion.Forma.PROYECTIL || ac.forma() == Accion.Forma.LASER || (ac.forma() == Accion.Forma.AREA && !Accion.Forma.MELEE.equals(ac.forma()));
        double stat = Rf.stat(pk, especial ? "SPECIAL_ATTACK" : "ATTACK", 80);
        double nivel = Math.min(pk.getLevel(), Cfg.combate.topeNivelAliado);
        double factorNivel = Math.max(0.4, Math.min(1.6, nivel / Cfg.combate.nivelAliadoReferencia));
        String[] tiposPk = Spawner.tipos(pk);
        double stab = Arrays.asList(tiposPk).contains(ac.tipo()) ? 1.5 : 1;
        double mago = (clase(p.getUuid()).id.equals("mago") && especial ? 1.2 : 1) * (clase(p.getUuid()).id.equals("sanador") ? 1.25 : 1);
        double d = ac.poder() / 10.0 * (0.5 + stat / 200.0) * factorNivel * stab * mago * bendFuerza * Cfg.combate.danioPokemonAliado * (1 + net.quantum.dungeons.reward.Reliquias.bono(p.getUuid(), "aliado"));
        double poder = poderPokemon(pk);
        if (poder > 0) d *= 1 + poder * 0.02;
        ejecutar(ac, a, obj.e, d, true, p.getUuid(), null);
        Fx.numero(mundo(), a, "§b" + nombreMov(ac.nombre()));
        Txt.bar(p, "§b" + a.getPokemon().getSpecies().getTranslatedName().getString() + " §7usó §f" + nombreMov(ac.nombre()) + " §7→ §c" + obj.nombre);
        aliadoCd.put(pk.getUuid(), Math.max(Cfg.combate.recargaAliadoTicks, ac.recarga()));
        aliadoIdx.put(pk.getUuid(), idx + 1);
    }

    // ------------------------------------------------------------------ salas, puzles, secretos
    void comprobarSalas() {
        for (Sala s : salas.values()) {
            if (s.estado != Sala.Estado.ACTIVA) continue;
            s.enemigos.removeIf(u -> { Enemigo en = enemigos.get(u); return en == null || !en.vivo(); });
            switch (s.tipo) {
                case COMBATE, MINIBOSS -> {
                    if (!s.enemigos.isEmpty()) continue;
                    s.estado = Sala.Estado.LIMPIA;
                    avisoSala(s, "&a" + Txt.CHECK + " Sala despejada.");
                    if (s.tipo == Sala.Tipo.MINIBOSS) { minibossMuerto = true; abrirPuerta(puertaMiniboss); avisoTodos("&6" + Txt.LLAVE + " &eLa puerta del Guardián se ha abierto."); }
                }
                case GUARDIAN -> {
                    boolean soloGuardian = s.enemigos.stream().allMatch(u -> enemigos.get(u) != null && enemigos.get(u).guardian);
                    if (!soloGuardian || tieneEfectoPendiente()) continue;
                    if (s.oleada < piso.oleadasGuardian) { s.oleada = s.oleada; oleadaPendiente(s); continue; }
                    s.estado = Sala.Estado.LIMPIA;
                    for (UUID u : new ArrayList<>(s.enemigos)) { Enemigo g = enemigos.get(u); if (g != null) quitarEnemigo(g, false); }
                    abrirPuerta(puertaJefe);
                    avisoTodos("&4" + Txt.JEFE + " &c«Han demostrado su valor. El jefe los espera.» &8— el Guardián");
                    for (ServerPlayerEntity p : jugadores()) p.playSoundToPlayer(SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.6f, 0.7f);
                }
                default -> {}
            }
        }
    }
    boolean oleadaEnCurso;
    boolean tieneEfectoPendiente() { return oleadaEnCurso; }
    void oleadaPendiente(Sala s) {
        oleadaEnCurso = true;
        avisoSala(s, "&7La siguiente oleada llega en 3 s...");
        despues(60, () -> { oleadaEnCurso = false; oleada(s); });
    }

    public void abrirPuerta(String clave) {
        if (clave == null) return;
        List<BlockPos> l = puertas.get(clave);
        if (l == null) return;
        for (BlockPos p : l) mundo().setBlockState(p, Blocks.AIR.getDefaultState());
        BlockPos c = l.get(l.size() / 2);
        mundo().playSound(null, c, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1, 0.7f);
        mundo().spawnParticles(ParticleTypes.LARGE_SMOKE, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 30, 1, 1, 1, 0.02);
    }

    void puzles() {
        for (Sala s : salas.values()) {
            if (s.tipo != Sala.Tipo.PUZLE || s.estado != Sala.Estado.ACTIVA || s.cristales.isEmpty()) continue;
            if ((tick / 40) % 4 != 0) continue;
            for (int i = 0; i < s.secuencia.size(); i++) {
                final int idx = s.secuencia.get(i);
                final float tono = 0.6f + 0.25f * idx;
                despues(i * 14, () -> {
                    if (s.estado != Sala.Estado.ACTIVA) return;
                    BlockPos c = s.cristales.get(idx);
                    mundo().spawnParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 1.4, c.getZ() + 0.5, 14, 0.15, 0.4, 0.15, 0.02);
                    mundo().playSound(null, c, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.BLOCKS, 1, tono);
                });
            }
        }
    }

    /** Clic derecho en un bloque dentro de la instancia. Devuelve true si lo gestiona la mazmorra. */
    public boolean usarBloque(ServerPlayerEntity p, BlockPos pos) {
        if (CofresFinales.clic(this, p, pos)) return true;
        if (fantasmas.contains(p.getUuid())) return true;
        for (Sala s : salas.values()) {
            if (s.puzle != null && s.puzle.usar(this, p, pos)) return true;
            if (s.criptas.remove(pos)) {
                mundo().setBlockState(pos, Blocks.AIR.getDefaultState());
                FloorDef.EnemyDef d = new FloorDef.EnemyDef(piso.orden <= 2 ? "duskull" : piso.orden <= 4 ? "sableye" : "dusclops", "emboscada", 1);
                Enemigo e = generarEnemigo(s, d, pos, false);
                if (e != null) { e.cripta = true; e.nombre = "§8Espíritu de la cripta"; etiqueta(e); }
                mundo().playSound(null, pos, SoundEvents.ENTITY_WITHER_SKELETON_AMBIENT, SoundCategory.HOSTILE, 1, 0.7f);
                Txt.msg(p, "&8" + Txt.JEFE + " Profanaste una cripta... &7derrota al espíritu &8(+1 punto de bonus)");
                return true;
            }
            int ci = s.cristales.indexOf(pos);
            if (ci >= 0 && s.tipo == Sala.Tipo.PUZLE || ci >= 0 && !s.secuencia.isEmpty()) {
                if (s.estado != Sala.Estado.ACTIVA) return true;
                int esperado = s.secuencia.get(s.progresoPuzle);
                if (ci == esperado) {
                    s.progresoPuzle++;
                    mundo().playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.BLOCKS, 1, 0.6f + 0.25f * ci);
                    mundo().spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0);
                    if (s.progresoPuzle >= s.secuencia.size()) {
                        s.estado = Sala.Estado.LIMPIA;
                        avisoSala(s, "&d" + Txt.CHECK + " ¡Puzle resuelto! &7Bendición recibida.");
                        bendicion(p);
                        for (ServerPlayerEntity m : jugadores()) m.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 0.6f, 1.2f);
                    }
                } else {
                    s.progresoPuzle = 0; fallosPuzle++;
                    avisoSala(s, "&c" + Txt.CRUZ + " Orden incorrecto. &7Se activa una trampa y el puzle se reinicia.");
                    mundo().playSound(null, pos, SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.BLOCKS, 1, 0.8f);
                    for (int i = 0; i < 2; i++) generarEnemigo(s, elegirEnemigo(), posAparicion(s, i), false);
                }
                return true;
            }
            if (s.botonSecreto != null && s.botonSecreto.equals(pos)) {
                if (s.paredFalsa != null) {
                    for (var e : puertas.entrySet()) if (e.getValue().contains(s.paredFalsa)) { abrirPuerta(e.getKey()); break; }
                    s.paredFalsa = null;
                    Txt.msg(p, "&b" + Txt.LUPA + " ¡Has abierto un pasadizo secreto!");
                }
                return false;
            }
            if (s.secretos.contains(pos)) {
                if (pos.equals(mimicPos) && !s.secretosHallados.contains(pos)) {
                    s.secretosHallados.add(pos); mimicPos = null; secretos++;
                    abrirCofre(pos);
                    Enemigo m = generarEnemigo(s, new FloorDef.EnemyDef("mimikyu", "melee", 1), pos, true);
                    if (m != null) { m.mimic = true; m.hp *= 2; m.max = m.hp; m.nombre = "§4§lMIMIC"; etiqueta(m); }
                    avisoTodos("&4" + Txt.BOMBA + " ¡El cofre era un &lMimic&4! &7Derrótalo para +2 puntos de bonus.");
                    return true;
                }
                if (s.secretosHallados.add(pos)) {
                    if (cofres.containsKey(pos)) abrirCofre(pos);
                    secretos++;
                    Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName()); pf.secretos++; Datos.marcar();
                    recompensaSecreto(p, pos);
                } else Txt.bar(p, "§7Este secreto ya lo encontró el grupo.");
                return !mundo().getBlockState(pos).isOf(Blocks.POLISHED_BLACKSTONE_BUTTON);
            }
        }
        return false;
    }

    /**
     * Revisa los secretos cuando la mazmorra ya está construida (y rotada): quita posiciones sin nada con lo que
     * interactuar (contarlas haría imposible el 100%), repone el botón de cada sala secreta (o abre su pared si no
     * hay dónde ponerlo) y da un cofre a las salas secretas que se quedaron vacías.
     */
    void validarSecretos(ServerWorld w) {
        int quitados = 0;
        for (Sala s : salas.values()) {
            int antes = s.secretos.size();
            s.secretos.removeIf(b -> !Generador.interactuable(w.getBlockState(b)));
            // sin duplicados
            Set<BlockPos> vistos = new HashSet<>(); s.secretos.removeIf(b -> !vistos.add(b));
            quitados += antes - s.secretos.size();
            if (s.tipo == Sala.Tipo.SECRETO && s.botonSecreto != null && s.paredFalsa != null) {
                net.minecraft.block.BlockState bt = w.getBlockState(s.botonSecreto);
                if (!net.minecraft.registry.Registries.BLOCK.getId(bt.getBlock()).getPath().endsWith("_button")) {
                    QuantumDungeons.LOG.warn("[Dungeons] Botón de sala secreta perdido en {}: se abre el pasadizo.", s.botonSecreto);
                    for (var e : puertas.entrySet()) if (e.getValue().contains(s.paredFalsa)) { abrirPuerta(e.getKey()); break; }
                    s.paredFalsa = null;
                } else if (bt.contains(net.minecraft.state.property.Properties.HORIZONTAL_FACING)) {
                    BlockPos apoyo = s.botonSecreto.offset(bt.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING).getOpposite());
                    if (!w.getBlockState(apoyo).isSolidBlock(w, apoyo)) w.setBlockState(apoyo, s.muro != null ? s.muro : Blocks.DEEPSLATE_BRICKS.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS);
                }
            }
            if (s.tipo == Sala.Tipo.SECRETO && s.secretos.isEmpty() && s.min != null) {
                BlockPos c = s.centro();
                for (int dy = 0; dy < 4; dy++) {
                    BlockPos b = c.up(dy);
                    if (w.getBlockState(b).isAir() && w.getBlockState(b.down()).isSolidBlock(w, b.down()) && w.getBlockState(b.up()).isAir()) { w.setBlockState(b, Blocks.BARREL.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS); s.secretos.add(b); break; }
                }
            }
        }
        if (quitados > 0) QuantumDungeons.LOG.info("[Dungeons] {} secretos sin bloque válido descartados en la instancia {}", quitados, id);
    }

    void recompensaSecreto(ServerPlayerEntity p, BlockPos pos) {
        mundo().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 25, 0.4, 0.5, 0.4, 0.2);
        mundo().playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.8f, 1.6f);
        int r = new Random().nextInt(5);
        switch (r) {
            case 0, 1 -> {
                Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
                String id = r == 0 ? "pluma_renacer" : "pocion_menor";
                String txt = Equipo.otorgar(pf, id, 1, new Random(), piso.id + " · secreto");
                Datos.marcar();
                avisoTodos("&b" + Txt.LUPA + " &f" + p.getGameProfile().getName() + " &7encontró un secreto: " + txt);
            }
            default -> bendicion(p);
        }
        if (Equipo.de(p.getUuid()).tiene("secretos")) { Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName()); pf.esencias.merge("espectral", 5L, Long::sum); Txt.msg(p, "&d+5 Esencia espectral &8(Brújula Olvidada)"); }
        avisoTodos("&8  Secretos: &b" + secretos + "/" + totalSecretos);
    }
    void bendicion(ServerPlayerEntity p) { bendicion(); }
    /** Bendiciones de grupo: Poder (daño), Piedra (defensa), Vida (regeneración), Sabiduría (XP) y Tiempo (un poco de todo). */
    public void bendicion() {
        String[] tipos = {"poder", "piedra", "vida", "sabiduria", "tiempo"};
        String t = tipos[new Random().nextInt(tipos.length)];
        bendiciones.merge(t, 1, Integer::sum);
        switch (t) {
            case "poder" -> { bendFuerza += 0.08; avisoTodos("&e" + Txt.ESTRELLA + " Bendición de Poder &7(+8% de daño para el grupo)"); }
            case "piedra" -> { bendDefensa += 0.08; avisoTodos("&e" + Txt.ESTRELLA + " Bendición de Piedra &7(-8% de daño recibido)"); }
            case "vida" -> avisoTodos("&e" + Txt.ESTRELLA + " Bendición de Vida &7(regeneración para el grupo)");
            case "sabiduria" -> { xpMult += 0.1; avisoTodos("&e" + Txt.ESTRELLA + " Bendición de Sabiduría &7(+10% de XP al terminar)"); }
            default -> { bendFuerza += 0.04; bendDefensa += 0.04; xpMult += 0.05; avisoTodos("&e" + Txt.ESTRELLA + " Bendición del Tiempo &7(un poco de todo)"); }
        }
    }
    String textoBendiciones() {
        StringBuilder b = new StringBuilder();
        for (var e : bendiciones.entrySet()) b.append(switch (e.getKey()) { case "poder" -> "§c⚔"; case "piedra" -> "§7⛨"; case "vida" -> "§a❤"; case "sabiduria" -> "§b✎"; default -> "§d⌛"; }).append(e.getValue());
        return b.toString();
    }
    static String prefijoMods(Enemigo en) {
        StringBuilder b = new StringBuilder();
        for (String m : en.mods) b.append(switch (m) { case "fortificado" -> "§7[Fortificado] "; case "veloz" -> "§b[Veloz] "; case "regenerativo" -> "§a[Regenerativo] "; case "explosivo" -> "§c[Explosivo] "; case "protector" -> "§9[Protector] "; default -> "§4[Frenético] "; });
        return b.toString();
    }
    /** Estados alterados del modo mazmorra (no tocan el combate competitivo de Cobblemon). */
    void estadoJugador(ServerPlayerEntity p, String tipo) {
        switch (tipo) {
            case "fire" -> { p.setOnFireFor(3); Txt.bar(p, "§6🔥 ¡Quemadura!"); }
            case "poison" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 80, 0)); Txt.bar(p, "§5☠ ¡Envenenado!"); }
            case "ice" -> { p.setFrozenTicks(160); p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1)); Txt.bar(p, "§b❄ ¡Congelado!"); }
            case "electric" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 3)); Txt.bar(p, "§e⚡ ¡Paralizado!"); }
            case "dark", "ghost" -> { p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0)); Txt.bar(p, "§8◐ ¡Cegado!"); }
            case "fighting", "steel" -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, 0));
            default -> {}
        }
    }
    void estadoEnemigo(Enemigo en, String tipo, double dano) {
        switch (tipo) {
            case "fire" -> { en.quemaduraHasta = tick + 60; en.dot = Math.max(en.dot, dano * 0.15); Fx.numero(mundo(), en.e, "§6🔥 Quemado"); }
            case "poison" -> { en.venenoHasta = tick + 100; en.dot = Math.max(en.dot, dano * 0.12); Fx.numero(mundo(), en.e, "§5☠ Envenenado"); }
            case "ice" -> { en.lentoHasta = tick + 80; en.cd += 20; Fx.numero(mundo(), en.e, "§b❄ Congelado"); }
            case "electric" -> { en.paralizadoHasta = tick + 40; en.cd += 30; Fx.numero(mundo(), en.e, "§e⚡ Paralizado"); }
            default -> {}
        }
    }
    /** Cada segundo: daño por estados, regeneración de modificadores y bendición de Vida. */
    void estados() {
        for (Enemigo en : new ArrayList<>(enemigos.values())) {
            if (!en.vivo() || en.guardian) continue;
            if ((en.quemaduraHasta > tick || en.venenoHasta > tick) && en.dot > 0) {
                en.hp -= en.dot;
                mundo().spawnParticles(en.quemaduraHasta > tick ? ParticleTypes.FLAME : ParticleTypes.WITCH, en.e.getX(), en.e.getY() + 1, en.e.getZ(), 5, 0.3, 0.4, 0.3, 0.01);
                if (en.hp <= 0) { if (en.jefe && jefe != null) jefe.muerto(); else quitarEnemigo(en, true); continue; }
                etiqueta(en);
            } else en.dot = 0;
            if (en.mods.contains("regenerativo") && en.hp < en.max) { en.hp = Math.min(en.max, en.hp + en.max * 0.02); etiqueta(en); }
        }
        // las criptas se delatan con almas que suben
        for (Sala s : salas.values()) if (s.estado != Sala.Estado.OCULTA) for (BlockPos c : s.criptas) mundo().spawnParticles(ParticleTypes.SOUL, c.getX() + 0.5, c.getY() + 0.8, c.getZ() + 0.5, 2, 0.2, 0.3, 0.2, 0.01);
        int vida = bendiciones.getOrDefault("vida", 0);
        if (vida > 0) for (ServerPlayerEntity p : vivos()) p.heal(0.5f * vida);
        for (ServerPlayerEntity p : vivos()) { double rg = net.quantum.dungeons.reward.Reliquias.bono(p.getUuid(), "vida"); if (rg > 0) p.heal((float) (rg * 10)); }
        for (ServerPlayerEntity p : vivos()) {
            if (!clase(p.getUuid()).id.equals("arquero")) continue;
            for (Sala s : salas.values()) for (BlockPos b : s.secretos)
                if (!s.secretosHallados.contains(b) && b.getSquaredDistance(p.getPos()) < 100)
                    mundo().spawnParticles(p, ParticleTypes.GLOW, true, b.getX() + 0.5, b.getY() + 0.8, b.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0);
        }
    }

    // ------------------------------------------------------------------ clases
    public void habilidad(ServerPlayerEntity p, boolean definitiva) {
        if (fantasmas.contains(p.getUuid()) || estado != Estado.JUGANDO) return;
        Clases.Def c = clase(p.getUuid());
        int[] cd = cds.computeIfAbsent(p.getUuid(), k -> new int[]{0, 0});
        int i = definitiva ? 1 : 0;
        if (cd[i] > tick) { Txt.bar(p, "§c" + Txt.RELOJ + " " + (definitiva ? "Definitiva" : "Habilidad") + " en recarga: " + ((cd[i] - tick) / 20 + 1) + " s"); return; }
        Equipo.Totales eq = Equipo.de(p.getUuid());
        boolean eco = !definitiva && eq.tiene("eco") && Math.random() < 0.15;
        cd[i] = eco ? tick + 10 : tick + recarga(p.getUuid(), definitiva ? c.cdDefinitiva : c.cdActiva);
        if (eco) Txt.bar(p, "§b✦ ¡Eco de Acero! Sin recarga.");
        ServerWorld w = mundo();
        Vec3d o = p.getPos();
        // las habilidades escalan con el equipo: base de la clase + daño elemental/físico
        double pod = 1 + (eq.get(Stat.DANIO_ELEMENTAL) + eq.get(Stat.DANIO_FISICO) * 0.5) / 10.0 + eq.get(Stat.FUERZA);
        String quema = eq.tiene("solar") ? "fire" : null;
        switch (c.id + (definitiva ? "_d" : "")) {
            case "asesino" -> { furia.put(p.getUuid(), tick + 160); w.spawnParticles(ParticleTypes.ANGRY_VILLAGER, o.x, o.y + 1, o.z, 10, 0.5, 0.5, 0.5, 0); avisoTodos("&c" + p.getGameProfile().getName() + " entra en &lFURIA&c."); }
            case "duelista_d" -> { circulo(w, o, 6, ParticleTypes.SWEEP_ATTACK, 16); golpearEn(o.add(0, 1, 0), 6, 14 * pod * bendFuerza, quema, true, p.getUuid(), null, null); }
            case "mago" -> {
                Vec3d dir = p.getRotationVector();
                Proyectil pr = new Proyectil(p.getEyePos(), dir.multiply(1.4), 30, 10 * pod * bendFuerza, quema != null ? quema : "psychic", true); pr.radio = 2.5; pr.autor = p.getUuid();
                proyectiles.add(pr);
            }
            case "canalizador_d" -> {
                List<Enemigo> l = new ArrayList<>(enemigos.values());
                int n = 0;
                for (Enemigo en : l) {
                    if (!en.vivo() || en.guardian || en.e.squaredDistanceTo(p) > 400 || n++ >= 6) continue;
                    Vec3d t = en.e.getPos();
                    circulo(w, t, 2.5, ParticleTypes.FLAME, 16);
                    despues(12, () -> { w.spawnParticles(ParticleTypes.EXPLOSION, t.x, t.y + 0.5, t.z, 2, 0.5, 0.5, 0.5, 0); golpearEn(t.add(0, 0.5, 0), 2.5, 16 * pod * bendFuerza, "fire", true, p.getUuid(), null, null); });
                }
            }
            case "arquero" -> {
                int n = 0;
                for (Enemigo en : new ArrayList<>(enemigos.values())) {
                    if (!en.vivo() || en.guardian || en.e.squaredDistanceTo(p) > 400 || n++ >= 3) continue;
                    linea(w, p.getEyePos(), en.e.getPos().add(0, 1, 0), ParticleTypes.CRIT);
                    marcado.put(en.e.getUuid(), tick + 200);
                    danarEnemigo(en, 7 * pod * bendFuerza, quema, p.getUuid(), true);
                }
            }
            case "explorador_d" -> {
                Vec3d dir = p.getRotationVector(); Vec3d a = p.getEyePos(), b = a.add(dir.multiply(30));
                linea(w, a, b, ParticleTypes.END_ROD);
                for (double k = 0; k <= 30; k += 1) golpearEn(a.add(dir.multiply(k)), 1.3, 3 * pod * bendFuerza, quema, true, p.getUuid(), null, null);
            }
            case "tanque" -> {
                for (Enemigo en : enemigos.values()) if (en.vivo() && en.e.squaredDistanceTo(p) < 225) { en.provocadoPor = p.getUuid(); en.provocadoHasta = tick + 120; }
                circulo(w, o, 15, ParticleTypes.ANGRY_VILLAGER, 24);
                w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 1, 1);
            }
            case "guardian_d" -> {
                for (ServerPlayerEntity m : vivos()) m.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 3));
                avisoTodos("&7" + Txt.ESCUDO + " " + p.getGameProfile().getName() + " levanta un &fBastión&7 sobre el grupo.");
            }
            case "sanador" -> {
                for (ServerPlayerEntity m : vivos()) {
                    m.heal((float) (6 * c.curacion * curacion(p.getUuid())));
                    m.removeStatusEffect(StatusEffects.POISON); m.removeStatusEffect(StatusEffects.SLOWNESS); m.removeStatusEffect(StatusEffects.WEAKNESS); m.removeStatusEffect(StatusEffects.WITHER);
                    w.spawnParticles(ParticleTypes.HEART, m.getX(), m.getY() + 2, m.getZ(), 4, 0.3, 0.3, 0.3, 0);
                }
                for (PokemonEntity a : aliados.values()) { double[] hp = aliadoHp.get(a.getPokemon().getUuid()); if (hp != null) hp[0] = Math.min(hp[1], hp[0] + hp[1] * 0.3 * curacion(p.getUuid())); }
                for (Enemigo en : enemigos.values()) if (en.vivo() && en.e.squaredDistanceTo(p) < 400) en.sumarAmenaza(p.getUuid(), 4);
            }
            case "vinculo_d" -> {
                if (fantasmas.isEmpty()) { Txt.bar(p, "§7No hay compañeros caídos."); cd[i] = tick + 40; return; }
                for (UUID u : new ArrayList<>(fantasmas)) { ServerPlayerEntity g = QuantumDungeons.server.getPlayerManager().getPlayer(u); if (g != null) revivir(g, p); }
            }
            default -> {}
        }
        Txt.bar(p, c.color + "§l" + (definitiva ? c.definitiva : c.activa));
    }

    /** Cada segundo: maná, regeneración del equipo, reliquias pasivas. */
    void equipoSegundo() {
        for (ServerPlayerEntity p : vivos()) {
            UUID u = p.getUuid();
            Equipo.Totales t = Equipo.de(u);
            double[] m = mana.get(u);
            if (m != null) m[0] = Math.min(m[1], m[0] + (4 + m[1] * 0.02) * (t.tiene("mana") ? 1.5 : 1));
            double reg = t.get(Stat.REGENERACION);
            if (reg > 0 && p.getHealth() < p.getMaxHealth()) p.heal((float) (reg * 0.25));
            if (t.tiene("escudo_inicial") && tick - ultimoGolpeRecibido.getOrDefault(u, 0) > 600 && p.getAbsorptionAmount() < 1) {
                p.setAbsorptionAmount(4); ultimoGolpeRecibido.put(u, tick);
                mundo().spawnParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 12, 0.4, 0.6, 0.4, 0.2);
            }
            if (t.tiene("vinculo") || t.tiene("sanador")) for (PokemonEntity a : aliados.values()) {
                if (!u.equals(aliadoDueno.get(a.getUuid()))) continue;
                double[] hp = aliadoHp.get(a.getPokemon().getUuid());
                if (hp != null && hp[0] > 0) hp[0] = Math.min(hp[1], hp[0] + hp[1] * (t.tiene("vinculo") ? 0.02 : 0.01));
            }
        }
    }
    /** Acción pedida por tecla (mod cliente), por F o por comando. Validada en el servidor. */
    public void accion(ServerPlayerEntity p, String a) {
        if (estado != Estado.JUGANDO || !miembros.contains(p.getUuid())) return;
        Integer cd = cdAccion.get(p.getUuid());
        if (cd != null && cd > tick) return;
        cdAccion.put(p.getUuid(), tick + 4);
        switch (a) {
            case "habilidad" -> habilidad(p, false);
            case "definitiva" -> habilidad(p, true);
            case "orden" -> ordenPokemon(p, null);
            case "orbe" -> Orbes.colocar(this, p);
            case "disparar" -> disparar(p);
            case "arma" -> Habilidades.usar(this, p);
            default -> { if (a.startsWith("usar:")) usarConsumible(p, a.substring(5)); }
        }
    }
    public void ordenPokemon(ServerPlayerEntity p, String n) {
        String m = modoAliado.getOrDefault(p.getUuid(), "atacar");
        if (n == null) n = m.equals("atacar") ? "seguir" : m.equals("seguir") ? "quieto" : "atacar";
        modoAliado.put(p.getUuid(), n);
        Txt.bar(p, "§b" + Txt.FLECHA + " Orden a tu Pokémon: §f§l" + n.toUpperCase(Locale.ROOT));
    }
    /** Usa un consumible del perfil (los consumibles viven en el perfil, no en el inventario). */
    public void usarConsumible(ServerPlayerEntity p, String id) {
        Catalogo.Def d = Catalogo.get(id);
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        if (d == null || !d.tipo.equals("consumible")) { Txt.bar(p, "§cEse objeto no se puede usar."); return; }
        if (Equipo.material(pf, id) <= 0) { Txt.bar(p, "§cNo te quedan: " + d.nombre); return; }
        if (fantasmas.contains(p.getUuid())) return;
        UUID u = p.getUuid();
        double v = d.valor;
        boolean ok = true;
        switch (d.efecto) {
            case "curar" -> { if (p.getHealth() >= p.getMaxHealth()) ok = false; else p.heal((float) (v * 2 * curacion(u))); }
            case "mana" -> { double[] m = mana.get(u); if (m == null || m[0] >= m[1]) ok = false; else m[0] = Math.min(m[1], m[0] + v); }
            case "fuerza" -> { buffFuerza.put(u, v); buffFuerzaHasta.put(u, tick + 600); }
            case "defensa" -> { buffDefensa.put(u, v); buffDefensaHasta.put(u, tick + 600); }
            case "revivir" -> {
                if (fantasmas.isEmpty()) { ok = false; Txt.bar(p, "§7No hay compañeros caídos."); }
                else { ServerPlayerEntity g = QuantumDungeons.jugador(fantasmas.iterator().next()); if (g != null) revivir(g, p); else ok = false; }
            }
            case "curar_aliado" -> {
                ok = false;
                for (PokemonEntity a : aliados.values()) if (u.equals(aliadoDueno.get(a.getUuid()))) {
                    double[] hp = aliadoHp.get(a.getPokemon().getUuid());
                    if (hp != null) { hp[0] = Math.min(hp[1], Math.max(hp[0], 0) + hp[1] * v); aliadoDebilitado.remove(a.getPokemon().getUuid()); ok = true; }
                }
                if (!ok) Txt.bar(p, "§7Tu Pokémon no está fuera.");
            }
            case "humo" -> {
                humoHasta.put(u, tick + (int) (v * 20));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, (int) (v * 20), 0, false, false));
                for (Enemigo en : enemigos.values()) en.amenaza.remove(u);
                mundo().spawnParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 40, 1, 1, 1, 0.02);
            }
            default -> ok = false;
        }
        if (!ok) { if (!d.efecto.equals("revivir") && !d.efecto.equals("curar_aliado")) Txt.bar(p, "§7Ahora no lo necesitas."); return; }
        pf.materiales.merge(id, -1, Integer::sum);
        if (pf.materiales.getOrDefault(id, 0) <= 0) pf.materiales.remove(id);
        Equipo.registro(pf, "usado " + id);
        Datos.marcar();
        mundo().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_GENERIC_DRINK, SoundCategory.PLAYERS, 0.7f, 1.1f);
        Txt.bar(p, "§a" + d.nombre + " §7usado §8(quedan " + Equipo.material(pf, id) + ")");
    }

    /** Protección durante cinemáticas y bombas de humo. */
    public boolean protegido(ServerPlayerEntity p) {
        Integer h = humoHasta.get(p.getUuid());
        return cinematicaHasta > tick || (h != null && h > tick);
    }

    void pasivas() {
        for (ServerPlayerEntity p : vivos()) {
            if (clase(p.getUuid()).id.equals("sanador"))
                for (ServerPlayerEntity m : vivos()) if (m.squaredDistanceTo(p) < 100) m.heal(0.5f);
        }
    }

    // ------------------------------------------------------------------ muerte y reanimación
    public void morir(ServerPlayerEntity p) {
        if (fantasmas.contains(p.getUuid())) return;
        if (Equipo.de(p.getUuid()).tiene("ultimo_aliento") && alientoUsado.add(p.getUuid())) {
            p.setHealth(Math.max(4f, p.getMaxHealth() * 0.3f));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 4, false, false));
            mundo().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 1, 0.5, 0.3);
            mundo().playSound(null, p.getBlockPos(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 0.8f, 1.2f);
            Txt.title(p, "§6§lÚLTIMO ALIENTO", "§7Tu reliquia te salvó (una vez por expedición)", 30);
            return;
        }
        muertes++;
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName()); pf.muertes++; Datos.marcar();
        fantasmas.add(p.getUuid());
        p.setHealth(p.getMaxHealth());
        p.clearStatusEffects();
        p.changeGameMode(GameMode.SPECTATOR);
        Txt.title(p, "§c§lHAS CAÍDO", "§7Eres un fantasma. Un compañero puede reanimarte.", 50);
        avisoTodos("&c" + Txt.CRUZ + " &f" + p.getGameProfile().getName() + " &cha caído. &8(-" + Cfg.general.penalizacionMuerte + " puntos)");
        for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) if (pk != null && pk.getEntity() != null) Rf.call(pk, "recall");
    }
    public void revivir(ServerPlayerEntity g, ServerPlayerEntity quien) {
        if (!fantasmas.remove(g.getUuid())) return;
        revividos++;
        if (quien != null) { Perfil pf = Datos.perfil(quien.getUuid(), quien.getGameProfile().getName()); pf.revividos++; Datos.marcar(); }
        Vec3d d = quien != null ? quien.getPos() : Vec3d.ofCenter(orden.get(0).centro().up());
        g.teleport(mundo(), d.x, d.y, d.z, g.getYaw(), 0);
        g.changeGameMode(GameMode.ADVENTURE);
        g.setHealth(g.getMaxHealth() / 2);
        mundo().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, d.x, d.y + 1, d.z, 40, 0.5, 1, 0.5, 0.3);
        avisoTodos("&a" + Txt.CORAZON + " &f" + g.getGameProfile().getName() + " &aha sido reanimado" + (quien != null ? " por &f" + quien.getGameProfile().getName() : "") + "&a.");
    }
    void fantasmasEnRango() {
        for (ServerPlayerEntity p : jugadores()) {
            if (!fantasmas.contains(p.getUuid())) continue;
            if (p.interactionManager.getGameMode() != GameMode.SPECTATOR) p.changeGameMode(GameMode.SPECTATOR);
            if (salaEn(p.getX(), p.getY(), p.getZ()) == null && !contiene(p.getX(), p.getZ())) {
                List<ServerPlayerEntity> v = vivos();
                Vec3d d = v.isEmpty() ? Vec3d.ofCenter(orden.get(0).centro().up()) : v.get(0).getPos();
                p.teleport(mundo(), d.x, d.y + 1, d.z, p.getYaw(), p.getPitch());
            }
        }
    }

    // ------------------------------------------------------------------ fin
    public void terminar(boolean gano) {
        if (estado == Estado.FIN) return;
        // Solo el jefe realmente derrotado puede autorizar una victoria.
        gano = gano && jefeMuerto;
        // En una victoria, los compañeros caídos vuelven a la vida para recibir su recompensa.
        if (gano) {
            List<ServerPlayerEntity> vv = vivos();
            for (ServerPlayerEntity p : jugadoresOnline()) if (fantasmas.contains(p.getUuid())) {
                revivir(p, null);
                if (!vv.isEmpty()) { Vec3d d = vv.get(0).getPos(); p.teleport(mundo(), d.x, d.y, d.z, p.getYaw(), 0); }
            }
        }
        estado = Estado.FIN; victoria = gano;
        efectos.clear();
        finTick = tick + 20 * 20;
        int[] pts = Puntuacion.calcular(this);
        String rango = Puntuacion.limitar(Puntuacion.rango(pts[4]), dificultad.rangoMaximo());
        for (ServerPlayerEntity p : jugadoresOnline()) {
            Txt.title(p, gano ? "§6§l¡VICTORIA!" : "§c§lDERROTA", "§7Rango " + Puntuacion.color(rango) + "§l" + rango + " §8· §f" + pts[4] + " puntos", 80);
            p.playSoundToPlayer(gano ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.ENTITY_WITHER_DEATH, SoundCategory.MASTER, 0.8f, 1);
            Puntuacion.mostrar(p, this, pts, rango);
            net.quantum.dungeons.reward.Recompensas.dar(p, this, pts[4], rango, gano);
            despues(60, () -> { if (p.isAlive()) net.quantum.dungeons.gui.Menus.resultados(p); });
            Txt.raw(p, "&8  Regresarás a donde estabas en 20 s. &7(/dungeons leave para salir ya)");
        }
        for (Enemigo en : new ArrayList<>(enemigos.values())) quitarEnemigo(en, false);
        proyectiles.clear();
        Orbes.quitarTodos(this);
        if (jefe != null) jefe.cerrarBarra();
        if (gano) {
            Sala js = null; for (Sala s : salas.values()) if (s.tipo == Sala.Tipo.JEFE) js = s;
            BlockPos c = js != null && js.min != null ? js.centro().up() : jugadoresOnline().isEmpty() ? null : jugadoresOnline().get(0).getBlockPos();
            if (c != null) {
                CofresFinales.montar(this, c);
                finTick = tick + 20 * (20 + Drops.R.cofres.segundosExtra);
                for (ServerPlayerEntity p : jugadoresOnline()) Txt.raw(p, "&8  Tienes &f" + (20 + Drops.R.cofres.segundosExtra) + " s&8 para abrir tu cofre. Si no, quedará pendiente en &e/dungeons cofres&8.");
            }
        }
    }
    boolean todosReclamaron() {
        for (ServerPlayerEntity p : jugadoresOnline()) {
            Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
            for (CofresFinales.Sesion s : pf.cofres) if (runId.toString().equals(s.run) && !s.cerrada()) return false;
        }
        for (Drops.Drop d : drops) if (!d.recogido) return false;
        return true;
    }

    public void liberar() {
        ServerWorld w = mundo();
        Drops.recogerTodo(this);
        Orbes.quitarTodos(this);
        CofresFinales.desmontar(this);
        Datos.guardarSiSucio();
        for (Enemigo en : new ArrayList<>(enemigos.values())) quitarEnemigo(en, false);
        if (jefe != null) jefe.cerrarBarra();
        for (ChunkPos cp : forzados) w.setChunkForced(cp.x, cp.z, false);
        for (Sala s : salas.values()) if (s.puzle != null) s.puzle.limpiar();
        for (Entity c : cofres.values()) Fx.quitar(c); cofres.clear();
        forzados.clear();
    }

    // ------------------------------------------------------------------ interfaz
    void avisoSala(Sala s, String m) { for (ServerPlayerEntity p : jugadores()) Txt.msg(p, m); }
    public void avisoTodos(String m) { for (ServerPlayerEntity p : jugadores()) Txt.msg(p, m); }

    /** HUD y minimapa para quien tiene el mod cliente. */
    void enviarHud(ServerPlayerEntity p, int[] pts, String rango, String tiempo, int[] cd) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("run", runId.toString()); o.addProperty("final", estado == Estado.FIN);
        o.addProperty("mana", manaDe(p.getUuid())); o.addProperty("manaMax", mana.getOrDefault(p.getUuid(), new double[]{0,100})[1]);
        o.addProperty("orbeCd", Math.max(0, (cdOrbe.getOrDefault(p.getUuid(),0)-tick)/20.0));
        o.addProperty("orbe", Equipo.de(p.getUuid()).orbe != null);
        o.addProperty("piso", piso.nombre); o.addProperty("dificultad", dificultad.nombre()); o.addProperty("colorDif", dificultad.color());
        o.addProperty("tiempo", tiempo); o.addProperty("secretos", secretos); o.addProperty("totalSecretos", totalSecretos);
        o.addProperty("rango", rango); o.addProperty("colorRango", Puntuacion.color(rango)); o.addProperty("puntos", pts[4]);
        o.addProperty("bendiciones", textoBendiciones()); o.addProperty("criptas", criptas); o.addProperty("puzles", puzlesResueltos);
        o.addProperty("hab1", Math.max(0, (cd[0] - tick) / 20.0)); o.addProperty("hab2", Math.max(0, (cd[1] - tick) / 20.0));
        o.addProperty("clase", clase(p.getUuid()).nombre); o.addProperty("claseId", clase(p.getUuid()).id); o.addProperty("fantasma", fantasmas.contains(p.getUuid()));
        for (var e : aliadoDueno.entrySet()) if (e.getValue().equals(p.getUuid())) {
            PokemonEntity a = aliados.get(e.getKey());
            if (a == null) continue;
            double[] hp = aliadoHp.get(a.getPokemon().getUuid());
            o.addProperty("aliado", a.getPokemon().getSpecies().getTranslatedName().getString());
            o.addProperty("aliadoRol", aliadoRol.getOrDefault(a.getPokemon().getUuid(), "melee"));
            if (hp != null) { o.addProperty("aliadoHp", hp[0]); o.addProperty("aliadoMax", hp[1]); }
        }
        com.google.gson.JsonArray eq = new com.google.gson.JsonArray();
        for (ServerPlayerEntity m : jugadores()) {
            com.google.gson.JsonObject j = new com.google.gson.JsonObject();
            j.addProperty("n", m.getGameProfile().getName()); j.addProperty("hp", m.getHealth()); j.addProperty("max", m.getMaxHealth());
            j.addProperty("f", fantasmas.contains(m.getUuid())); j.addProperty("c", clase(m.getUuid()).nombre);
            eq.add(j);
        }
        o.add("equipo", eq);
        net.quantum.dungeons.red.Red.hud(p, o.toString());
        // minimapa
        com.google.gson.JsonObject mp = new com.google.gson.JsonObject();
        mp.addProperty("run", runId.toString());
        // Marco estable: revelar una sala no desplaza todas las anteriores. Solo se mandan las salas visibles.
        mp.addProperty("minX", salas.values().stream().mapToInt(s -> s.gx).min().orElse(0));
        mp.addProperty("maxX", salas.values().stream().mapToInt(s -> s.gx).max().orElse(0));
        mp.addProperty("minZ", salas.values().stream().mapToInt(s -> s.gz).min().orElse(0));
        mp.addProperty("maxZ", salas.values().stream().mapToInt(s -> s.gz).max().orElse(0));
        com.google.gson.JsonArray ss = new com.google.gson.JsonArray();
        int C = Cfg.general.tamCelda;
        for (Sala s : salas.values()) {
            if (s.estado == Sala.Estado.OCULTA) continue;
            com.google.gson.JsonObject j = new com.google.gson.JsonObject();
            j.addProperty("x", s.gx); j.addProperty("z", s.gz); j.addProperty("t", s.tipo.name()); j.addProperty("e", s.estado.name());
            j.addProperty("sh", s.secretosHallados.size()); j.addProperty("st", s.secretos.size());
            com.google.gson.JsonArray v = new com.google.gson.JsonArray();
            for (Sala n : s.vecinos) if (n.estado != Sala.Estado.OCULTA) { v.add(n.gx); v.add(n.gz); }
            j.add("v", v);
            ss.add(j);
        }
        mp.add("salas", ss);
        com.google.gson.JsonArray js = new com.google.gson.JsonArray();
        for (ServerPlayerEntity m : jugadores()) {
            com.google.gson.JsonObject j = new com.google.gson.JsonObject();
            j.addProperty("x", (m.getX() - origen.getX()) / C); j.addProperty("z", (m.getZ() - origen.getZ()) / C);
            j.addProperty("yo", m == p); j.addProperty("f", fantasmas.contains(m.getUuid())); j.addProperty("yaw", m.getYaw()); j.addProperty("n", m.getGameProfile().getName());
            js.add(j);
        }
        mp.add("jugadores", js);
        net.quantum.dungeons.red.Red.mapa(p, mp.toString());
    }

    void hud() {
        int[] pts = Puntuacion.calcular(this);
        String rango = Puntuacion.limitar(Puntuacion.rango(pts[4]), dificultad.rangoMaximo());
        int seg = segundos();
        String tiempo = String.format("%02d:%02d", seg / 60, seg % 60);
        for (ServerPlayerEntity p : jugadores()) {
            if (jefe != null && jefe.activo() && !net.quantum.dungeons.red.Red.tieneCliente(p)) continue; // la barra del jefe manda
            int[] cd = cds.getOrDefault(p.getUuid(), new int[]{0, 0});
            String hab = (cd[0] <= tick ? "§a" + Txt.CHECK : "§c" + ((cd[0] - tick) / 20 + 1) + "s") + " §8/ " + (cd[1] <= tick ? "§d" + Txt.ESTRELLA : "§7" + ((cd[1] - tick) / 20 + 1) + "s");
            String pk = "";
            for (var e : aliadoDueno.entrySet()) if (e.getValue().equals(p.getUuid())) {
                PokemonEntity a = aliados.get(e.getKey());
                if (a != null) { double[] hp = aliadoHp.get(a.getPokemon().getUuid()); if (hp != null) pk = " §8| §b" + a.getPokemon().getSpecies().getTranslatedName().getString() + " §c" + (int) hp[0]; }
            }
            if (net.quantum.dungeons.red.Red.tieneCliente(p)) { enviarHud(p, pts, rango, tiempo, cd); continue; }
            Txt.bar(p, dificultad.color() + "◆ §5" + piso.nombre + " " + textoBendiciones() + " §8| §f" + Txt.RELOJ + " " + tiempo + " §8| §c" + Txt.CORAZON + (int) p.getHealth() + pk
                + " §8| §b" + Txt.LUPA + secretos + "/" + totalSecretos + " §8| " + Puntuacion.color(rango) + rango + " §7" + pts[4] + " §8| " + hab);
        }
    }

    public void mapa(ServerPlayerEntity p) {
        int minX = 99, minZ = 99, maxX = -1, maxZ = -1;
        for (Sala s : salas.values()) if (s.estado != Sala.Estado.OCULTA) { minX = Math.min(minX, s.gx); maxX = Math.max(maxX, s.gx); minZ = Math.min(minZ, s.gz); maxZ = Math.max(maxZ, s.gz); }
        Sala aqui = salaEn(p.getX(), p.getY(), p.getZ());
        Set<Sala> conCompas = new HashSet<>();
        for (ServerPlayerEntity m : jugadores()) { Sala s = salaEn(m.getX(), m.getY(), m.getZ()); if (s != null && m != p) conCompas.add(s); }
        Txt.raw(p, "&8&m          &r &f" + Txt.LIBRO + " &5&lMapa &8&m          ");
        for (int z = minZ; z <= maxZ; z++) {
            StringBuilder sb = new StringBuilder("   ");
            for (int x = minX; x <= maxX; x++) {
                Sala s = salas.get(Generador.clave(x, z));
                if (s == null || s.estado == Sala.Estado.OCULTA) sb.append("§0■ ");
                else if (s == aqui) sb.append("§e§l● §r");
                else if (conCompas.contains(s)) sb.append("§b● ");
                else if (s.estado == Sala.Estado.DESCUBIERTA) sb.append("§8? ");
                else if (s.estado == Sala.Estado.LIMPIA) sb.append(s.tipo == Sala.Tipo.COMBATE ? "§a■ " : s.icono() + " ");
                else sb.append(s.icono()).append(" ");
            }
            Txt.raw(p, sb.toString());
        }
        Txt.raw(p, "&e● &7tú &b● &7grupo &a■ &7limpia &8? &7sin explorar &d■ &7puzle &6■ &7miniboss &4■ &7guardián &c■ &7jefe");
    }

    /** Los objetos de mazmorra no se pueden tirar: vuelven al inventario de quien los tiró. */
    void recogerObjetos(ServerWorld w) {
        for (ServerPlayerEntity p : jugadores()) {
            for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(10), x -> Objetos.tipo(x.getStack()) != null)) {
                ServerPlayerEntity dueno = it.getOwner() instanceof ServerPlayerEntity o && miembros.contains(o.getUuid()) ? o : p;
                ItemStack st = it.getStack().copy();
                it.discard();
                if (!dueno.getInventory().insertStack(st)) dueno.getInventory().offerOrDrop(st);
                Txt.bar(dueno, "§7Los objetos de mazmorra no se pueden tirar.");
            }
        }
    }
    public static String nombreMov(String id) {
        if (id == null || id.isEmpty()) return "Ataque";
        return Character.toUpperCase(id.charAt(0)) + id.substring(1);
    }
    /** Nivel de refuerzo del reciclador guardado en el Pokémon (solo cuenta dentro de las mazmorras). */
    public static int poderPokemon(Pokemon pk) {
        try { return pk.getPersistentData().getInt("qd_poder"); } catch (Throwable t) { return 0; }
    }
    public void sonarTodos(SoundEvent s, float vol, float pitch) { for (ServerPlayerEntity p : jugadores()) p.playSoundToPlayer(s, SoundCategory.HOSTILE, vol, pitch); }
}
