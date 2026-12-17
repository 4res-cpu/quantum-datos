package net.quantum.dungeons.gear;

import net.minecraft.entity.Entity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import org.joml.Vector3f;

import java.util.*;

/**
 * Botín de enemigos por familia y piso. Todo se decide en el servidor: cada jugador vivo tira su propio botín,
 * que cae como objeto físico con brillo de rareza y solo lo puede recoger su dueño.
 * No dan botín: clones, invocaciones ni enemigos de puzles.
 */
public final class Drops {
    private Drops() {}

    /** Configuración de azar (config/quantumdungeons/rng.json). */
    public static class Rng {
        public int version = 2;
        /** Probabilidad de que un enemigo suelte algo a cada jugador. */
        public double normal = 0.22, elite = 0.50, miniboss = 1.0, jefe = 1.0;
        /** Probabilidad de que lo soltado sea equipo (si no, material o consumible). */
        public double equipoNormal = 0.06, equipoElite = 0.2, equipoMiniboss = 0.6, equipoJefe = 0;
        /** Pesos de rareza (de Común a Mítico) y multiplicador de suerte por dificultad. */
        public Map<String, Integer> pesos = new LinkedHashMap<>(Map.of("comun", 600, "poco_comun", 280, "raro", 120, "epico", 40, "legendario", 12, "mitico", 3));
        public Map<String, Double> suerteDificultad = new LinkedHashMap<>(Map.of("exploracion", 0.6, "normal", 1.0, "dificil", 1.3, "pesadilla", 1.7, "cuantica", 2.2));
        /** Rareza mínima de jefes y minijefes. */
        public String minimoJefe = "raro", minimoMiniboss = "poco_comun";
        /** Protección contra mala suerte: tiradas seguidas sin Raro+ antes de garantizarlo. */
        public int malaSuerte = 30;
        /** Techo de rareza de las armas que sueltan Pokémon normales, élites y minijefes (lo mejor sale del cofre final). */
        public String maximoNormal = "poco_comun", maximoElite = "raro", maximoMiniboss = "epico";
        /** Probabilidad de que un arma de minijefe traiga un encantamiento básico de nivel I. */
        public double encantoMiniboss = 0.25;
        /** Créditos de Expedición por enemigo (por jugador vivo), multiplicados por la dificultad. */
        public int ceNormal = 1, ceElite = 3, ceMiniboss = 12, ceJefe = 40;
        /** Material de familia según el tipo del enemigo. */
        public Map<String, String> familias = new LinkedHashMap<>();
        /** Segundos que dura un objeto en el suelo antes de ir solo al arsenal al terminar. */
        public int segundosSuelo = 90;
        public double radioRecoger = 1.8;
        public CofresFinales.Config cofres = new CofresFinales.Config();
        public net.quantum.dungeons.reward.Medidor.Config medidor = new net.quantum.dungeons.reward.Medidor.Config();
        public Rng() {
            familias.put("ghost", "polvo_espectral"); familias.put("steel", "acero_fantasmal");
            familias.put("fire", "escama_ceniza"); familias.put("bug", "seda_solar");
            familias.put("dragon", "celula_zygarde"); familias.put("ground", "celula_zygarde");
            familias.put("rock", "fragmento_ruina"); familias.put("normal", "fragmento_ruina");
        }
    }
    public static Rng R = new Rng();
    public static void cargar() {
        Rng def = new Rng();
        Rng l = Cfg.leer(Cfg.DIR.resolve("rng.json"), Rng.class, def);
        if (l != null && l.version < def.version) { try { var f = Cfg.DIR.resolve("rng.json"); var bk = Cfg.DIR.resolve("rng.pre-rpg.json.bak"); if (java.nio.file.Files.exists(f) && !java.nio.file.Files.exists(bk)) java.nio.file.Files.copy(f, bk); } catch (Exception ignored) {} }
        if (l == null || l.version < def.version || l.pesos == null || l.pesos.isEmpty() || l.cofres == null || l.cofres.costo == null || l.medidor == null) { l = def; Cfg.escribir(Cfg.DIR.resolve("rng.json"), def); }
        // Los IDs de la primera prueba no existían en el pack del launcher.
        if (l.cofres.modeloBase == 72210) {
            l.cofres.modeloBase = 0;
            l.cofres.modelos = def.cofres.modelos.clone();
            Cfg.escribir(Cfg.DIR.resolve("rng.json"), l);
        }
        R = l;
    }

    /** Un objeto en el suelo de la mazmorra. */
    public static class Drop {
        public UUID dueno; public String nombreDueno;
        public Pieza pieza; public String defId; public int cantidad;
        public Vec3d pos; public Entity objeto, etiqueta;
        public int creado; public boolean recogido;
        public Rareza rareza() { return pieza != null ? pieza.rar() : Catalogo.get(defId) != null ? Catalogo.get(defId).rar() : Rareza.COMUN; }
    }

    /**
     * Hook de muerte de enemigo. Pokémon normales: a veces esencia del piso y, rara vez, un arma de rareza baja.
     * Élites: versiones algo mejores. Minijefes: armas mejores (Raro+), a veces con un encantamiento básico.
     * Jefes: esencia y CE, sin armas (las mejores salen del cofre final). Todos dan CE a quien sigue vivo.
     */
    public static void alMorir(Instancia in, Enemigo en) {
        if (en.clon || en.invocado || en.puzle || en.guardian) return;
        boolean jefe = en.jefe, mini = !jefe && en.elite && en.nombre != null && en.nombre.contains("MINIBOSS");
        double prob = jefe ? R.jefe : mini ? R.miniboss : en.elite ? R.elite : R.normal;
        double probArma = jefe ? 0 : mini ? R.equipoMiniboss : en.elite ? R.equipoElite : R.equipoNormal;
        int ce = jefe ? R.ceJefe : mini ? R.ceMiniboss : en.elite ? R.ceElite : R.ceNormal;
        Random r = new Random();
        String esencia = "esencia_" + Migracion.esenciaDePiso(in.piso.id);
        for (ServerPlayerEntity p : in.vivos()) {
            Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
            net.quantum.dungeons.progression.Creditos.ganar(pf, Math.round(ce * in.dificultad.botin()), in.piso.id + (jefe ? " jefe" : mini ? " minijefe" : en.elite ? " élite" : ""));
            if (r.nextDouble() >= prob) continue;
            Vec3d o = en.e.getPos().add((r.nextDouble() - 0.5) * 1.6, 0.4, (r.nextDouble() - 0.5) * 1.6);
            if (probArma > 0 && r.nextDouble() < probArma) {
                Rareza min = mini ? Rareza.de(R.minimoMiniboss) : Rareza.COMUN;
                Rareza max = mini ? Rareza.de(R.maximoMiniboss) : en.elite ? Rareza.de(R.maximoElite) : Rareza.de(R.maximoNormal);
                Rareza ra = tirarRareza(in, pf, r, min);
                if (ra.ordinal() > max.ordinal()) ra = max;
                Catalogo.Def d = elegir(in, pf, r, ra, true, false);
                if (d != null) {
                    Pieza pz = Pieza.tirar(d, ra, r, in.piso.id + (mini ? " · minijefe" : en.elite ? " · élite" : " · Pokémon"));
                    if (mini && r.nextDouble() < R.encantoMiniboss) {
                        List<Encantamientos.Def> basicos = Encantamientos.deNivel(0);
                        if (!basicos.isEmpty()) pz.encantos.put(basicos.get(r.nextInt(basicos.size())).id, 1);
                    }
                    soltar(in, p, pz, null, 0, o); continue;
                }
            }
            // consumible o esencia del piso
            String mat = null;
            if (!jefe && r.nextDouble() < 0.2) {
                List<Catalogo.Def> cons = new ArrayList<>();
                for (Catalogo.Def d : Catalogo.D.objetos.values()) if (d.tipo.equals("consumible") && !d.rar().almenos(Rareza.EPICO) && orden(d.piso) <= orden(in.piso.id)) cons.add(d);
                if (!cons.isEmpty()) mat = cons.get(r.nextInt(cons.size())).id;
            }
            if (mat == null) mat = esencia;
            int n = jefe ? 6 + r.nextInt(5) : mini ? 3 + r.nextInt(3) : en.elite ? 1 + r.nextInt(2) : 1;
            if (!mat.equals(esencia)) n = 1;
            soltar(in, p, null, mat, n, o);
        }
    }
    static int orden(String id) { return switch(id) { case "entrada" -> 0; case "f1" -> 1; case "f2" -> 2; case "f3" -> 3; default -> 99; }; }
    public static String materialPiso(String piso) {
        return switch (piso) { case "f1" -> "polvo_espectral"; case "f2" -> "escama_ceniza"; case "f3" -> "celula_zygarde"; default -> "fragmento_ruina"; };
    }

    /** Rareza con suerte por dificultad y protección contra mala suerte (por piso). */
    public static Rareza tirarRareza(Instancia in, Perfil pf, Random r, Rareza minimo) { return tirarRareza(in.piso.id, in.dificultad, pf, r, minimo, 1); }
    public static Rareza tirarRareza(String piso, net.quantum.dungeons.instance.Dificultad dif, Perfil pf, Random r, Rareza minimo, double extra) {
        double suerte = R.suerteDificultad.getOrDefault(dif.id(), dif.botin()) * extra;
        double total = 0; double[] w = new double[Rareza.values().length];
        for (Rareza ra : Rareza.values()) {
            if (!ra.almenos(minimo)) continue;
            double p = Math.max(0, R.pesos.getOrDefault(ra.id, ra.peso));
            if (ra.almenos(Rareza.RARO)) p *= suerte;
            w[ra.ordinal()] = p; total += p;
        }
        if (!Double.isFinite(total) || total <= 0) return minimo;
        double x = r.nextDouble() * total; Rareza sale = minimo;
        for (Rareza ra : Rareza.values()) { x -= w[ra.ordinal()]; if (w[ra.ordinal()] > 0 && x <= 0) { sale = ra; break; } }
        // Sin ascenso automático de rareza por mala suerte: la suerte acumulada la lleva el medidor RNG de cada piso.
        return sale;
    }

    /** Contador de mala suerte por equipo realmente entregado, nunca por cofres no elegidos. */
    static void registrarRareza(Perfil pf, String piso, Rareza real) {
        if (real.almenos(Rareza.RARO)) pf.sinSuerte.put(piso,0);
        else pf.sinSuerte.merge(piso,1,(a,b)->Math.min(Math.max(1,R.malaSuerte),a+b));
    }
    /**
     * Elige un objeto del piso con esa rareza (o la más cercana por debajo). Prefiere lo que su clase puede usar.
     * Nunca suelta orbes evolucionados: esos se forjan.
     */
    public static Catalogo.Def elegir(Instancia in, Perfil pf, Random r, Rareza ra, boolean soloArma, boolean deSuClase) { return elegir(in.piso.id, pf, r, ra, soloArma, deSuClase); }
    public static Catalogo.Def elegir(String piso, Perfil pf, Random r, Rareza ra, boolean soloArma, boolean deSuClase) {
        // La rareza es de la pieza (cualquier arma del piso puede salir en cualquier rareza); aquí solo se elige el modelo.
        {
            List<Catalogo.Def> l = new ArrayList<>(), suyos = new ArrayList<>();
            for (Catalogo.Def d : Catalogo.D.objetos.values()) {
                if (!d.equipable() || d.tipo.equals("orbe") || !d.piso.equals(piso.equals("entrada") ? "inicio" : piso)) continue;
                if (soloArma && !(d.arma() || d.armadura())) continue;
                l.add(d);
                if (pf != null && (d.clase.isEmpty() || d.clase.equals(pf.clase))) suyos.add(d);
            }
            List<Catalogo.Def> usar = (deSuClase || (!suyos.isEmpty() && r.nextDouble() < 0.7)) && !suyos.isEmpty() ? suyos : l;
            if (usar.isEmpty()) return null;
            int tot = 0; for (Catalogo.Def d : usar) tot += Math.max(1, d.peso);
            int x = r.nextInt(tot);
            for (Catalogo.Def d : usar) { x -= Math.max(1, d.peso); if (x < 0) return d; }
        }
        return null;
    }

    /** Hace caer un objeto físico para un jugador. */
    public static void soltar(Instancia in, ServerPlayerEntity p, Pieza pieza, String defId, int n, Vec3d o) {
        ServerWorld w = in.mundo();
        Drop d = new Drop();
        d.dueno = p.getUuid(); d.nombreDueno = p.getGameProfile().getName();
        d.pieza = pieza; d.defId = pieza != null ? pieza.def : defId; d.cantidad = Math.max(1, n);
        d.pos = o; d.creado = in.tick;
        Catalogo.Def def = Catalogo.get(d.defId);
        if (def == null) return;
        Rareza ra = d.rareza();
        d.objeto = Fx.objeto(w, o.x, o.y + 0.25, o.z, def.pila(), ra.almenos(Rareza.EPICO) ? 0.8f : 0.6f, "ground", 0);
        String txt = (pieza != null ? pieza.nombre() : ra.color + def.nombre + (d.cantidad > 1 ? " §7x" + d.cantidad : "")) + "\n§8" + ra.etiqueta() + " §7· de §f" + d.nombreDueno;
        d.etiqueta = Fx.etiqueta(w, o.x, o.y + 0.95, o.z, txt);
        in.drops.add(d);
        float tono = 1.4f - ra.ordinal() * 0.12f;
        p.playSoundToPlayer(ra.almenos(Rareza.LEGENDARIO) ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : ra.almenos(Rareza.RARO) ? SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME : SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, ra.almenos(Rareza.LEGENDARIO) ? 0.6f : 0.9f, tono);
        if (ra.almenos(Rareza.EPICO)) in.avisoTodos("&f" + d.nombreDueno + " &7ha encontrado " + (pieza != null ? pieza.nombre() : def.nombre) + " &8(" + ra.etiqueta() + "&8)");
    }

    /** Partículas, recogida por cercanía (solo el dueño) y caducidad. */
    public static void tick(Instancia in, ServerWorld w) {
        if (in.drops.isEmpty()) return;
        for (Iterator<Drop> it = in.drops.iterator(); it.hasNext(); ) {
            Drop d = it.next();
            ServerPlayerEntity p = QuantumDungeons.server.getPlayerManager().getPlayer(d.dueno);
            if (p != null && p.getServerWorld() == w && in.miembros.contains(d.dueno) && in.tick % 4 == 0) {
                int c = d.rareza().rgb;
                DustParticleEffect pe = new DustParticleEffect(new Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), 1.0f);
                double ang = in.tick * 0.25;
                w.spawnParticles(p, pe, true, d.pos.x + Math.cos(ang) * 0.45, d.pos.y + 0.3, d.pos.z + Math.sin(ang) * 0.45, 1, 0, 0, 0, 0);
                if (d.rareza().almenos(Rareza.EPICO)) w.spawnParticles(p, pe, true, d.pos.x, d.pos.y + 0.3 + (in.tick % 40) / 20.0, d.pos.z, 1, 0.05, 0, 0.05, 0);
            }
            if (p != null && p.getServerWorld() == w && in.miembros.contains(d.dueno) && p.isAlive() && !in.fantasmas.contains(p.getUuid()) && p.getPos().squaredDistanceTo(d.pos) < R.radioRecoger * R.radioRecoger) {
                recoger(in, p, d); it.remove(); continue;
            }
            if (in.tick - d.creado > R.segundosSuelo * 20) { recoger(in, p != null && p.getServerWorld() == w && in.miembros.contains(d.dueno) ? p : null, d); it.remove(); }
        }
    }

    /** Entrega el objeto al perfil del dueño (aunque esté desconectado). Idempotente por objeto. */
    public static void recoger(Instancia in, ServerPlayerEntity p, Drop d) {
        if (d.recogido) return;
        d.recogido = true;
        Fx.quitar(d.objeto); Fx.quitar(d.etiqueta);
        Perfil pf = Datos.perfil(d.dueno, d.nombreDueno);
        String txt = d.pieza != null ? Equipo.otorgarPieza(pf, d.pieza, d.dueno) : Equipo.otorgar(pf, d.defId, d.cantidad, new Random(), in.piso.id);
        if (d.pieza != null) registrarRareza(pf, in.piso.id, d.pieza.rar());
        Equipo.invalidar(d.dueno);
        Datos.guardarPerfiles();
        if (p != null) {
            Txt.bar(p, "§a+ " + txt);
            p.playSoundToPlayer(SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.7f, 1.2f);
            if (d.pieza != null && d.pieza.d() != null) {
                String no = Equipo.puedeUsar(pf, d.pieza.d());
                if (no != null) Txt.msg(p, "&7+ " + d.pieza.nombre() + " &8(" + no + ")");
            }
        }
    }

    /** Al terminar: todo lo que quedó en el suelo va a sus dueños. */
    public static void recogerTodo(Instancia in) {
        for (Drop d : new ArrayList<>(in.drops)) recoger(in, QuantumDungeons.server.getPlayerManager().getPlayer(d.dueno), d);
        in.drops.clear();
    }
}
