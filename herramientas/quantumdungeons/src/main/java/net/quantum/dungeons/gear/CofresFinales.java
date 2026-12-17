package net.quantum.dungeons.gear;

import net.minecraft.entity.Entity;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.gui.Menu;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.util.*;

/**
 * Cofre final: un único cofre 3D (modelo big_dark_chest) sobre un pedestal en la sala del jefe, con partículas,
 * animación y holograma. Al derrotar al jefe, cada jugador recibe su propia selección de recompensas, generada una sola vez
 * en el servidor y guardada en su perfil (sin rerolls). Hay seis niveles por rango (D a S+): el de Madera es gratis
 * y los demás cuestan Créditos de Expedición; solo puedes abrir los de tu rango o inferiores, así que lo de S+ nunca se
 * compra con un rango menor. Solo se reclama UNA recompensa por expedición. Sin jefe derrotado no hay cofre.
 */
public final class CofresFinales {
    private CofresFinales() {}

    public static final String[] NIVELES = {"madera", "oro", "diamante", "esmeralda", "obsidiana", "astral"};
    public static final String[] RANGOS = {"D", "C", "B", "A", "S", "S+"};
    public static final String[] NOMBRES = {"§6Recompensa de Madera §8(D)", "§eRecompensa de Oro §8(C)", "§bRecompensa de Diamante §8(B)", "§aRecompensa de Esmeralda §8(A)", "§5Recompensa de Obsidiana §8(S)", "§d§lRecompensa Astral §8(S+)"};
    static final ItemStack[] ICONOS = {new ItemStack(Items.CHEST), new ItemStack(Items.GOLD_BLOCK), new ItemStack(Items.DIAMOND_BLOCK), new ItemStack(Items.EMERALD_BLOCK), new ItemStack(Items.OBSIDIAN), new ItemStack(Items.ENDER_CHEST)};
    /** Coste en CE de cada nivel (multiplicado por el piso) y probabilidades de arma (rng.json → cofres). */
    public static class Config {
        public int[] costo = {0, 40, 90, 180, 320, 520};
        public double[] probArma = {0.15, 0.3, 0.5, 0.75, 1.0, 1.0};
        public String[] rarezaMinima = {"comun", "poco_comun", "raro", "raro", "epico", "legendario"};
        public int modeloBase = 0; public int[] modelos = {72201, 72201, 72202, 72202, 72203, 72203}; public int segundosExtra = 60;
    }
    public static double multPiso(String piso) { return switch (piso) { case "f1" -> 1.0; case "f2" -> 1.5; case "f3" -> 2.0; default -> 0.5; }; }

    public static class Contenido { public Pieza pieza; public String def; public int cantidad; public long esencia; public long ce; public boolean rng; public String encanto; public int nivelEncanto; }
    public static class Cofre {
        public String nivel; public boolean disponible; public String motivo = ""; public int costo;
        public List<Contenido> contenido = new ArrayList<>();
    }
    public static class Sesion {
        public String id = UUID.randomUUID().toString(), run, piso, nombrePiso, dificultad, rango;
        public int puntos; public long fecha = System.currentTimeMillis();
        public List<Cofre> cofres = new ArrayList<>();
        public List<String> abiertos = new ArrayList<>();
        public boolean segunda;   // obsoleto (Llave Astral de la 0.5.x): ya no permite un segundo cofre
        /** Sesión del sistema RPG (las antiguas se compensan en la migración). */
        public boolean rpg;
        public boolean cerrada() { return !abiertos.isEmpty(); }
    }

    public static int rangoIdx(String r) { return switch (r) { case "S+" -> 5; case "S" -> 4; case "A" -> 3; case "B" -> 2; case "C" -> 1; default -> 0; }; }

    /** Genera las recompensas de un jugador al ganar (jefe derrotado). Idempotente por expedición: nunca se vuelve a tirar. */
    public static Sesion generar(ServerPlayerEntity p, Instancia in, String rango, int puntos, boolean primeraEntrada) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        String run = in.runId.toString();
        for (Sesion s : pf.cofres) if (run.equals(s.run)) return s;
        Random r = new Random();
        Sesion s = new Sesion();
        s.rpg = true;
        s.run = run; s.piso = in.piso.id; s.nombrePiso = in.piso.nombre; s.dificultad = in.dificultad.id(); s.rango = rango; s.puntos = puntos;
        int rg = rangoIdx(rango);
        boolean orbe = primeraEntrada && !Armas.tiene(p.getUuid(), "orbe_stormcall") && Catalogo.get("orbe_stormcall") != null;
        for (int i = 0; i < NIVELES.length; i++) {
            Cofre c = new Cofre();
            c.nivel = NIVELES[i];
            int base = Drops.R.cofres.costo != null && Drops.R.cofres.costo.length > i ? Drops.R.cofres.costo[i] : new Config().costo[i];
            c.costo = i == 0 ? 0 : (int) Math.round(Math.max(0, base) * multPiso(s.piso));
            c.disponible = Reglas.cofreDisponible(rg, i);
            c.motivo = c.disponible ? "" : "Rango " + RANGOS[i] + " o mejor";
            if (c.disponible) llenar(c, i, s.piso, in.dificultad, pf, r, orbe);
            s.cofres.add(c);
        }
        // medidor RNG: si sale (o está lleno), el objetivo va al mejor cofre que ya podías abrir; no cambia el rango
        String obj = net.quantum.dungeons.reward.Medidor.tirar(pf, s.piso, puntos, r);
        if (obj != null && Catalogo.get(obj) != null) {
            Cofre mejor = null; for (Cofre c : s.cofres) if (c.disponible) mejor = c;
            if (mejor != null) {
                Contenido x = new Contenido(); x.pieza = Pieza.tirar(Catalogo.get(obj), net.quantum.dungeons.reward.Medidor.rareza(s.piso), r, s.piso + " · medidor RNG"); x.rng = true;
                mejor.contenido.add(0, x);
                Txt.msg(p, "&d&l✦ MEDIDOR RNG &f" + x.pieza.nombre() + " &7está en tu " + NOMBRES[Arrays.asList(NIVELES).indexOf(mejor.nivel)] + "&7.");
            }
        }
        pf.cofres.add(s);
        while (pf.cofres.size() > 20) {
            // las sesiones viejas sin abrir se cierran dando la recompensa gratis (nunca se pierde lo mínimo)
            Sesion vieja = pf.cofres.get(0);
            if (vieja.abiertos.isEmpty() && vieja.rpg) entregar(pf, null, vieja, vieja.cofres.get(0), "auto");
            pf.cofres.remove(0);
        }
        Equipo.registro(pf, "recompensas generadas " + s.id + " " + s.piso + " " + rango);
        Datos.marcar();
        return s;
    }

    static void llenar(Cofre c, int nivel, String piso, net.quantum.dungeons.instance.Dificultad dif, Perfil pf, Random r, boolean orbe) {
        String esencia = "esencia_" + Migracion.esenciaDePiso(piso);
        agregar(c, esencia, (int) Math.max(1, Math.round((3 + nivel * 3) * dif.botin())));
        Contenido ce = new Contenido(); ce.ce = (long) Math.round((5 + nivel * 6) * multPiso(piso) * dif.botin()); c.contenido.add(ce);
        Config k = Drops.R.cofres;
        double prob = k.probArma != null && k.probArma.length > nivel ? k.probArma[nivel] : new Config().probArma[nivel];
        String min = k.rarezaMinima != null && k.rarezaMinima.length > nivel ? k.rarezaMinima[nivel] : new Config().rarezaMinima[nivel];
        if (r.nextDouble() < prob) pieza(c, piso, dif, pf, r, Rareza.de(min), 1 + nivel * 0.15);
        // talismanes de colección del piso: más probables en los rangos altos, primero los que aún no tienes
        if (r.nextDouble() < new double[]{0, 0.05, 0.08, 0.12, 0.18, 0.25}[Math.min(5, nivel)]) {
            String p2 = piso.equals("entrada") ? "inicio" : piso;
            List<Catalogo.Def> tl = new ArrayList<>(), nuevos = new ArrayList<>();
            for (Catalogo.Def d : Catalogo.D.objetos.values()) if (d.tipo.equals("talisman") && d.piso.equals(p2)) { tl.add(d); if (!pf.descubiertos.contains(d.id)) nuevos.add(d); }
            List<Catalogo.Def> u = nuevos.isEmpty() ? tl : nuevos;
            if (!u.isEmpty()) agregar(c, u.get(r.nextInt(u.size())).id, 1);
        }
        if (nivel <= 1 && r.nextDouble() < 0.5) {
            List<Catalogo.Def> cons = new ArrayList<>();
            for (Catalogo.Def d : Catalogo.D.objetos.values()) if (d.tipo.equals("consumible") && !d.rar().almenos(Rareza.EPICO)) cons.add(d);
            if (!cons.isEmpty()) agregar(c, cons.get(r.nextInt(cons.size())).id, 1);
        }
        // desbloqueo de encantamientos (se aplican luego en el Forjador): más y mejores cuanto más alto el rango
        double[][] pe = {{0, 0, 0}, {0, 0, 0}, {0.15, 0, 0}, {0.30, 0.10, 0}, {0.40, 0.25, 0}, {0.30, 0.40, 0.10}};
        for (int cat = 2; cat >= 0; cat--) if (r.nextDouble() < pe[nivel][cat]) {
            List<Encantamientos.Def> l = new ArrayList<>();
            for (Encantamientos.Def d : Encantamientos.deNivel(cat)) if (pf.encantos.getOrDefault(d.id, 0) < d.maximo) l.add(d);
            if (l.isEmpty()) continue;
            Encantamientos.Def d = l.get(r.nextInt(l.size()));
            Contenido e = new Contenido(); e.encanto = d.id; e.nivelEncanto = pf.encantos.getOrDefault(d.id, 0) + 1; c.contenido.add(e);
            break;
        }
        // el Stormcall Rune Orb se gana con la primera victoria en la Entrada (en cualquier recompensa que elijas)
        if (orbe) { Contenido o = new Contenido(); o.pieza = Pieza.tirar(Catalogo.get("orbe_stormcall"), Rareza.RARO, r, "entrada · primera victoria"); c.contenido.add(0, o); }
    }
    static void pieza(Cofre c, String piso, net.quantum.dungeons.instance.Dificultad dif, Perfil pf, Random r, Rareza min, double suerte) {
        Rareza ra = Drops.tirarRareza(piso, dif, pf, r, min, suerte);
        Catalogo.Def d = Drops.elegir(piso, pf, r, ra, true, false);
        if (d == null) return;
        // las mejores armas salen del cofre final, siempre sin encantar
        Contenido x = new Contenido(); x.pieza = Pieza.tirar(d, ra, r, piso + " · cofre final"); c.contenido.add(0, x);
    }
    static void agregar(Cofre c, String def, int n) { if (Catalogo.get(def) == null) return; Contenido x = new Contenido(); x.def = def; x.cantidad = n; c.contenido.add(x); }

    static String linea(Contenido x) {
        if (x.pieza != null) return (x.rng ? "§d✦ " : "") + x.pieza.nombre() + " §8(" + x.pieza.rar().etiqueta() + "§8, calidad " + x.pieza.calidad() + "%)";
        if (x.encanto != null) { var d = Encantamientos.get(x.encanto); return "§b✦ Desbloqueo: " + (d == null ? x.encanto : d.nombre) + " " + Encantamientos.romano(x.nivelEncanto); }
        if (x.ce > 0) return "§6" + net.quantum.dungeons.progression.Creditos.fmt(x.ce);
        if (x.esencia > 0) return "§d" + x.esencia + " Esencia espectral";
        Catalogo.Def d = Catalogo.get(x.def);
        return d == null ? "§7" + x.def : d.rar().color + d.nombre + " §7x" + x.cantidad;
    }

    /**
     * Reclama una recompensa. Transacción síncrona en el hilo del servidor, guardada al instante:
     * una sola por expedición, sin cobrar dos veces ni duplicar al reconectar o reiniciar.
     */
    public static synchronized String reclamar(ServerPlayerEntity p, String sesionId, String nivel) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Sesion s = null; for (Sesion x : pf.cofres) if (x.id.equals(sesionId)) s = x;
        if (s == null) return "&cEsas recompensas ya no existen.";
        if (!s.rpg) return "&7Estas recompensas son de la versión anterior y ya se compensaron con esencias.";
        Cofre c = null; for (Cofre x : s.cofres) if (x.nivel.equals(nivel)) c = x;
        if (c == null) return "&cRecompensa desconocida.";
        if (!c.disponible) return "&c" + Txt.CRUZ + " No disponible: " + c.motivo;
        if (s.cerrada()) return "&cYa reclamaste tu recompensa de esta expedición.";
        if (pf.creditos < c.costo) return "&cTe faltan &6" + net.quantum.dungeons.progression.Creditos.fmt(c.costo - pf.creditos) + " &cpara esta recompensa.";
        String antes = net.quantum.dungeons.core.Cfg.G.toJson(pf);
        Set<String> clavesAntes = new HashSet<>(Datos.armas.keySet());
        if (c.costo > 0 && !net.quantum.dungeons.progression.Creditos.gastar(pf, c.costo, "recompensa " + c.nivel + " " + s.piso)) return "&cNo tienes suficientes CE.";
        String mejor = entregar(pf, null, s, c, "jugador");
        if (!Datos.guardarPerfilesSeguro() || !Datos.guardarArmas()) {
            // deshacer: perfil y registro de armas vuelven a como estaban; nada se entregó
            Datos.perfiles.put(p.getUuid(), net.quantum.dungeons.core.Cfg.G.fromJson(antes, Perfil.class));
            Datos.armas.keySet().removeIf(k -> !clavesAntes.contains(k));
            Equipo.invalidar(p.getUuid());
            return "&cNo se pudo guardar. No se ha cobrado: inténtalo de nuevo.";
        }
        Armas.entregar(p);
        return mejor;
    }
    static String entregar(Perfil pf, ServerPlayerEntity p, Sesion s, Cofre c, String como) {
        Random r = new Random();
        String mejor = null; Rareza mejorR = null;
        UUID dueno = null; for (var e : Datos.perfiles.entrySet()) if (e.getValue() == pf) dueno = e.getKey();
        for (Contenido x : c.contenido) {
            if (x.pieza != null) {
                if (x.pieza.def.equals("orbe_stormcall") && dueno != null && Armas.tiene(dueno, "orbe_stormcall")) continue;
                String t = Equipo.otorgarPieza(pf, x.pieza, dueno);
                if (x.rng) net.quantum.dungeons.reward.Medidor.cobrar(pf, s.piso);
                if (mejorR == null || x.pieza.rar().almenos(mejorR)) { mejorR = x.pieza.rar(); mejor = t; }
            } else if (x.encanto != null) { pf.encantos.merge(x.encanto, x.nivelEncanto, Math::max); }
            else if (x.ce > 0) net.quantum.dungeons.progression.Creditos.ganar(pf, x.ce, "recompensa " + c.nivel + " " + s.piso);
            else if (x.esencia > 0) pf.esencias.merge("espectral", x.esencia, Long::sum);
            else Equipo.otorgar(pf, x.def, x.cantidad, r, s.piso + " · cofre final");
        }
        if (!s.abiertos.contains(c.nivel)) s.abiertos.add(c.nivel);
        Equipo.registro(pf, "recompensa " + c.nivel + " reclamada (" + como + ") sesión " + s.id + " costo " + c.costo + " CE");
        Datos.marcar();
        return mejor == null ? "" : mejor;
    }

    // ------------------------------------------------------------------ cofre 3D en el mundo
    /** Cofre final en el mundo: un solo modelo 3D en un pedestal. Cada jugador abre su propio menú al hacer clic. */
    public static class Mesa {
        public final Map<BlockPos, String> pos = new LinkedHashMap<>();
        public final List<Entity> entidades = new ArrayList<>();
        public final List<BlockPos> barreras = new ArrayList<>();
        public Entity modelo, holograma;
        public BlockPos centro;
        public String uid = UUID.randomUUID().toString();
        public final Set<UUID> abrieron = new HashSet<>();
    }
    public static ItemStack pilaCofre(String uid) {
        ItemStack s = new ItemStack(Items.ENDER_CHEST);
        var n = new net.minecraft.nbt.NbtCompound(); var q = new net.minecraft.nbt.NbtCompound();
        q.putString("m", "big_dark_chest"); q.putString("u", uid); n.put("qdv", q);
        s.set(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.of(n));
        return s;
    }
    public static void montar(Instancia in, BlockPos centro) {
        ServerWorld w = in.mundo();
        Mesa m = new Mesa();
        BlockPos b = centro.add(0, 0, 3);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 0; y < 3; y++) if (!w.getBlockState(b.add(dx, y, dz)).isAir()) w.setBlockState(b.add(dx, y, dz), Blocks.AIR.getDefaultState());
        // pedestal
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { BlockPos q = b.add(dx, -1, dz); if (w.getBlockState(q).isAir() || dx == 0 && dz == 0) w.setBlockState(q, (dx == 0 && dz == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).getDefaultState()); }
        w.setBlockState(b, Blocks.BARRIER.getDefaultState());
        m.barreras.add(b); m.pos.put(b, "cofre"); m.centro = b;
        m.modelo = Fx.objeto(w, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, pilaCofre(m.uid), 1.0f, "fixed", 180);
        if (m.modelo == null) { w.setBlockState(b, Blocks.ENDER_CHEST.getDefaultState()); }
        else m.entidades.add(m.modelo);
        m.holograma = Fx.etiqueta(w, b.getX() + 0.5, b.getY() + 2.1, b.getZ() + 0.5, "§5§l✦ COFRE FINAL ✦\n§7Clic para ver tus recompensas\n§8Una por jugador");
        if (m.holograma != null) m.entidades.add(m.holograma);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, b.getX() + 0.5, b.getY() + 1, b.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.05);
        in.mesa = m;
        in.sonarTodos(SoundEvents.BLOCK_ENDER_CHEST_OPEN, 0.8f, 0.6f);
        in.avisoTodos("&5" + Txt.REGALO + " &fHa aparecido el &5cofre final&f. Haz clic en él para elegir tu recompensa. &8(Cada jugador tiene la suya)");
    }
    /** Partículas del cofre y conteo en el holograma (desde el tick de la instancia). */
    public static void tick(Instancia in) {
        Mesa m = in.mesa; if (m == null || m.centro == null) return;
        ServerWorld w = in.mundo();
        if (in.tick % 5 == 0) {
            double a = in.tick * 0.15;
            for (int k = 0; k < 3; k++) { double t = a + k * Math.PI * 2 / 3; w.spawnParticles(ParticleTypes.WITCH, m.centro.getX() + 0.5 + Math.cos(t) * 1.1, m.centro.getY() + 0.3, m.centro.getZ() + 0.5 + Math.sin(t) * 1.1, 1, 0, 0.1, 0, 0); }
            if (in.tick % 20 == 0) w.spawnParticles(ParticleTypes.END_ROD, m.centro.getX() + 0.5, m.centro.getY() + 1.2, m.centro.getZ() + 0.5, 3, 0.3, 0.4, 0.3, 0.01);
        }
        if (in.tick % 20 == 0 && m.holograma != null) {
            int faltan = 0; for (ServerPlayerEntity p : in.jugadoresOnline()) { Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName()); for (Sesion s : pf.cofres) if (in.runId.toString().equals(s.run) && !s.cerrada()) faltan++; }
            Fx.cambiarTexto(m.holograma, "§5§l✦ COFRE FINAL ✦\n" + (faltan > 0 ? "§7Faltan §f" + faltan + " §7por elegir" : "§aTodos eligieron su recompensa") + "\n§8Clic para ver la tuya");
        }
    }
    public static void desmontar(Instancia in) {
        Mesa m = in.mesa; if (m == null) return;
        ServerWorld w = in.mundo();
        for (Entity e : m.entidades) Fx.quitar(e);
        for (BlockPos b : m.barreras) if (w.getBlockState(b).isOf(Blocks.BARRIER) || w.getBlockState(b).isOf(Blocks.CHEST) || w.getBlockState(b).isOf(Blocks.ENDER_CHEST)) w.setBlockState(b, Blocks.AIR.getDefaultState());
        in.mesa = null;
    }
    /** Clic en el cofre. Solo miembros de la expedición con recompensas generadas. */
    public static boolean clic(Instancia in, ServerPlayerEntity p, BlockPos b) {
        if (in.mesa == null || !in.mesa.pos.containsKey(b)) return false;
        if (p.getServerWorld() != in.mundo() || p.squaredDistanceTo(b.getX()+.5,b.getY()+.5,b.getZ()+.5)>36 || !in.miembros.contains(p.getUuid())) return true;
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Sesion s = null; for (Sesion x : pf.cofres) if (in.runId.toString().equals(x.run)) s = x;
        if (s == null) { Txt.msg(p, "&7No tienes recompensas en esta expedición."); return true; }
        if (in.mesa.abrieron.add(p.getUuid())) {
            net.quantum.dungeons.red.Red.animArma(p, in.mesa.uid, "chest");
            p.playSoundToPlayer(SoundEvents.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.9f, 0.7f);
        }
        sesion(p, s);
        return true;
    }

    // ------------------------------------------------------------------ interfaces
    /** Recompensas sin elegir y medidor RNG (/dungeons cofres). */
    public static void pendientes(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu("§5Recompensas pendientes", 6).marco(Items.BLACK_STAINED_GLASS_PANE);
        int slot = 10;
        for (int i = pf.cofres.size() - 1; i >= 0 && slot < 44; i--) {
            Sesion s = pf.cofres.get(i);
            if (s.cerrada() || !s.rpg) continue;
            Sesion fs = s;
            m.poner(slot, Menu.icono(Items.ENDER_CHEST, "§5" + s.nombrePiso + " §7· rango " + s.rango, "§7" + s.puntos + " puntos · " + s.dificultad, "§8" + new java.text.SimpleDateFormat("dd/MM HH:mm").format(new Date(s.fecha)), "", "§eClic para elegir tu recompensa"), (pl, d, sh) -> sesion(pl, fs));
            slot++; if (slot % 9 == 8) slot += 2;
        }
        if (slot == 10) m.poner(22, Menu.icono(Items.BARRIER, "§7No tienes recompensas pendientes"), null);
        m.poner(48, Menu.icono(Items.GOLD_INGOT, "§6Créditos de Expedición: §f" + net.quantum.dungeons.progression.Creditos.fmt(pf.creditos), "§7Se ganan solo en las mazmorras."), null);
        m.poner(50, Menu.icono(Items.RECOVERY_COMPASS, "§dMedidor RNG", "§7Elige el arma que persigues en cada piso", "§7y mira cuánto te falta para tenerla garantizada.", "", "§eClic para abrir"), (pl, d, sh) -> net.quantum.dungeons.reward.Medidor.menu(pl));
        m.abrir(p);
    }
    public static void sesion(ServerPlayerEntity p, Sesion s) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu("§5Cofre final · " + s.nombrePiso + " §8(" + s.rango + ")", 3).marco(Items.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < s.cofres.size(); i++) {
            Cofre c = s.cofres.get(i);
            int idx = i;
            List<String> lore = new ArrayList<>();
            if (s.abiertos.contains(c.nivel)) lore.add("§a" + Txt.CHECK + " Elegida");
            else if (!c.disponible) lore.add("§c" + Txt.CRUZ + " Requiere: §7" + c.motivo);
            else lore.add(c.costo == 0 ? "§aGratis" : "§7Coste: §6" + net.quantum.dungeons.progression.Creditos.fmt(c.costo) + " §8(tienes " + net.quantum.dungeons.progression.Creditos.fmt(pf.creditos) + ")");
            lore.add("");
            if (c.disponible) { lore.add("§7Contiene:"); for (Contenido x : c.contenido) lore.add(" §8• " + linea(x)); lore.add(""); }
            lore.add(s.cerrada() ? "§8Ya elegiste tu recompensa" : c.disponible ? "§eClic para ver y elegir" : "§8Tu rango no alcanza esta recompensa");
            ItemStack ic = Menu.icono(ICONOS[i].copy(), NOMBRES[i], lore.toArray(new String[0]));
            m.poner(10 + i + (i >= 3 ? 1 : 0), ic, (pl, d, sh) -> { if (s.cofres.get(idx).disponible) detalle(pl, s, NIVELES[idx], false); });
        }
        m.poner(22, Menu.icono(Items.ARROW, "§7Pendientes y medidor RNG"), (pl, d, sh) -> pendientes(pl));
        m.abrir(p);
    }
    public static void detalle(ServerPlayerEntity p, Sesion s, String nivel, boolean desdeMundo) {
        Cofre c = null; int idx = 0;
        for (int i = 0; i < s.cofres.size(); i++) if (s.cofres.get(i).nivel.equals(nivel)) { c = s.cofres.get(i); idx = i; }
        if (c == null || !c.disponible) return;
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu(NOMBRES[idx] + " §8· " + s.nombrePiso, 6).marco(Items.BLACK_STAINED_GLASS_PANE);
        int slot = 10;
        for (Contenido x : c.contenido) {
            ItemStack it;
            if (x.pieza != null) it = Equipo.icono(x.pieza, null, x.rng ? "§d✦ Objetivo de tu medidor RNG" : "");
            else if (x.encanto != null) it = Menu.icono(Items.ENCHANTED_BOOK, linea(x), "§7Podrás aplicarlo a tus armas", "§7en el Forjador de Esencias.");
            else if (x.ce > 0) it = Menu.icono(Items.GOLD_NUGGET, "§6" + net.quantum.dungeons.progression.Creditos.fmt(x.ce));
            else if (x.esencia > 0) it = Menu.icono(Items.ECHO_SHARD, "§d" + x.esencia + " Esencia espectral");
            else { Catalogo.Def d = Catalogo.get(x.def); it = d == null ? Menu.icono(Items.PAPER, x.def) : Equipo.iconoDef(d, x.cantidad); }
            m.poner(slot, it, null);
            slot++; if (slot % 9 == 8) slot += 2;
            if (slot > 34) break;
        }
        boolean abierto = s.abiertos.contains(nivel);
        ItemStack boton;
        if (abierto) boton = Menu.icono(Items.LIME_DYE, "§aYa elegida");
        else if (s.cerrada()) boton = Menu.icono(Items.GRAY_DYE, "§7Ya elegiste tu recompensa", "§8Solo una por expedición.");
        else {
            List<String> l = new ArrayList<>();
            l.add(c.costo == 0 ? "§aGratis" : "§7Coste: §6" + net.quantum.dungeons.progression.Creditos.fmt(c.costo) + " §8(tienes " + net.quantum.dungeons.progression.Creditos.fmt(pf.creditos) + ")");
            l.add("§7Solo puedes elegir §funa recompensa §7por expedición.");
            l.add("§7Las demás se pierden al elegir.");
            l.add(""); l.add("§eClic para confirmar");
            boton = Menu.icono(Items.LIME_STAINED_GLASS_PANE, "§a§lELEGIR " + NOMBRES[idx], l.toArray(new String[0]));
        }
        final String niv = nivel;
        m.poner(49, boton, abierto || s.cerrada() ? null : (pl, d, sh) -> {
            pl.closeHandledScreen();
            String r = reclamar(pl, s.id, niv);
            if (r.startsWith("&")) { Txt.msg(pl, r); return; }
            revelar(pl, s, niv, r);
        });
        m.poner(45, Menu.icono(Items.ARROW, "§7Ver todas"), (pl, d, sh) -> sesion(pl, s));
        m.abrir(p);
    }

    /** Animación de apertura: sonidos ascendentes, partículas y título con lo mejor. */
    static void revelar(ServerPlayerEntity p, Sesion s, String nivel, String mejor) {
        int idx = Arrays.asList(NIVELES).indexOf(nivel);
        var in = QuantumDungeons.instancias.de(p.getUuid());
        ServerWorld w = (ServerWorld) p.getWorld();
        BlockPos b = in != null && in.mesa != null && in.mesa.centro != null ? in.mesa.centro : p.getBlockPos();
        final BlockPos fb = b;
        Runnable[] pasos = new Runnable[4];
        for (int k = 0; k < 3; k++) { final int kk = k; pasos[k] = () -> { p.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.8f, 0.8f + kk * 0.3f); w.spawnParticles(p, ParticleTypes.END_ROD, true, fb.getX() + 0.5, fb.getY() + 1, fb.getZ() + 0.5, 8 + kk * 6, 0.3, 0.4, 0.3, 0.05); }; }
        pasos[3] = () -> {
            p.playSoundToPlayer(idx >= 4 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.9f, 1.1f);
            w.spawnParticles(p, idx >= 4 ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER, true, fb.getX() + 0.5, fb.getY() + 1.2, fb.getZ() + 0.5, 30, 0.4, 0.6, 0.4, 0.2);
            Txt.title(p, NOMBRES[idx], mejor.isEmpty() ? "§7Esencias y créditos" : mejor, 60);
            Txt.msg(p, "&5" + Txt.REGALO + " &fElegiste " + NOMBRES[idx] + "&f. Las armas van a tu inventario; las esencias y los CE, a tu perfil.");
            if (in != null) in.avisoTodos("&f" + p.getGameProfile().getName() + " &7eligió " + NOMBRES[idx] + (mejor.isEmpty() ? "" : " &7y obtuvo " + mejor));
        };
        if (in != null) { for (int k = 0; k < 4; k++) in.despues(k * 10, pasos[k]); }
        else for (Runnable r : pasos) r.run();
    }

    /** Si el jugador tiene recompensas sin elegir, se lo recordamos al entrar. */
    public static void recordar(ServerPlayerEntity p) {
        Perfil pf = Datos.perfilSiExiste(p.getUuid());
        if (pf == null) return;
        int n = 0; for (Sesion s : pf.cofres) if (s.rpg && !s.cerrada()) n++;
        if (n > 0) Txt.msg(p, "&5" + Txt.REGALO + " &7Tienes &f" + n + " &7recompensas de mazmorra sin elegir: &e/dungeons cofres");
    }
}
