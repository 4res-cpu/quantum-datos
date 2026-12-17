package net.quantum.dungeons.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.quantum.dungeons.boss.BossDef;
import net.quantum.dungeons.instance.FloorDef;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Configuración externa en config/quantumdungeons/. Se crean valores por defecto funcionales si faltan. */
public final class Cfg {
    private Cfg() {}
    public static final Gson G = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("quantumdungeons");

    public static class General {
        public String dimension = "quantum:mazmorras";
        public int maxInstancias = 6;
        public int maxJugadoresGrupo = 5;
        public int separacionInstancias = 4000;
        public int alturaBase = 100;
        public int tamCelda = 48;
        public int maxEnemigosPorInstancia = 40;
        public double radioAggro = 18;
        public boolean particulas = true;
        public int segundosPreparacion = 10;
        public int penalizacionMuerte = 10;
        public List<String> volverComando = List.of();
        public double dificultadVida = 2.0;
        public double dificultadDanio = 1.6;
        public int enemigosExtra = 2;
        public int versionContenido = 0;
        /** Pokémon que no se pueden sacar en las mazmorras (legendarios de caja y míticos muy fuertes). */
        public List<String> prohibidos = new ArrayList<>(List.of("arceus", "mewtwo", "mew", "rayquaza", "kyogre", "groudon", "dialga", "palkia", "giratina",
            "eternatus", "zacian", "zamazenta", "necrozma", "kyurem", "reshiram", "zekrom", "xerneas", "yveltal", "zygarde", "solgaleo", "lunala",
            "calyrex", "koraidon", "miraidon", "terapagos", "deoxys", "marshadow", "darkrai", "hoopa", "magearna", "zeraora", "genesect", "lugia", "hooh",
            "regigigas", "kyurem", "slaking", "shedinja"));
        /** Ancho máximo (en bloques) de los Pokémon dentro de la mazmorra; los más grandes se encogen mientras dura la expedición. */
        public double anchoMaximo = 2.0;
        /** Alpha: pisos normales hasta este orden (Entrada=0 … Piso 3=3). El resto y los Master se muestran como "Próximamente". */
        public int pisoMaximoAlpha = 3;
    }
    public static class Combate {
        public double danioBaseJugador = 1.0;
        public double danioEnemigoBase = 3.0;
        public double escaladoNivelEnemigo = 0.06;
        public double hpEnemigoBase = 30;
        public double danioPokemonAliado = 1.0;
        public double hpAliadoPorStat = 1.5;
        public int recargaAliadoTicks = 30;
        public int recargaEnemigoTicks = 40;
        public double nivelAliadoReferencia = 50;
        public double topeNivelAliado = 100;
    }
    public static class Rango { public String rango; public int minimo; public String color; public List<String> comandos = new ArrayList<>(); }
    public static class Recompensas {
        public List<Rango> rangos = new ArrayList<>();
        public List<String> primeraVez = new ArrayList<>();
    }

    public static General general = new General();
    public static Combate combate = new Combate();
    public static Recompensas recompensas = new Recompensas();
    public static final Map<String, FloorDef> PISOS = new LinkedHashMap<>();
    public static final Map<String, BossDef> JEFES = new LinkedHashMap<>();
    public static final List<String> ERRORES = new ArrayList<>();

    public static void cargar() {
        ERRORES.clear();
        try { Files.createDirectories(DIR.resolve("floors")); Files.createDirectories(DIR.resolve("bosses")); Files.createDirectories(DIR.resolve("rooms")); } catch (Exception e) { ERRORES.add("carpetas: " + e); }
        general = leer(DIR.resolve("general.json"), General.class, new General());
        combate = leer(DIR.resolve("combat.json"), Combate.class, new Combate());
        recompensas = leer(DIR.resolve("rewards.json"), Recompensas.class, Defaults.recompensas());
        if (recompensas.rangos.isEmpty()) recompensas = Defaults.recompensas();
        Defaults.forzar = general.versionContenido < 3;
        if (general.versionContenido < 3) { general.dificultadVida = Math.max(general.dificultadVida, 2.0); general.dificultadDanio = Math.max(general.dificultadDanio, 1.6); general.enemigosExtra = Math.max(general.enemigosExtra, 2); }
        if (general.versionContenido < 4) general.tamCelda = 48;   // vuelta a las celdas de los módulos probados
        Defaults.escribirSiFaltan();
        if (general.versionContenido < 5) Defaults.migrarAlpha();
        if (general.versionContenido < 5 && ERRORES.isEmpty()) { general.versionContenido = 5; escribir(DIR.resolve("general.json"), general); }
        if (general.versionContenido < 6) Defaults.migrarJefesRpg();
        if (general.versionContenido < 6 && ERRORES.isEmpty()) { general.versionContenido = 6; escribir(DIR.resolve("general.json"), general); }
        PISOS.clear(); JEFES.clear();
        cargarCarpeta("floors", FloorDef.class, f -> { if (f.id != null) PISOS.put(f.id, f); });
        cargarCarpeta("bosses", BossDef.class, b -> { if (b.id != null) JEFES.put(b.id, b); });
        for (FloorDef f : PISOS.values()) if (f.jefe != null && !JEFES.containsKey(f.jefe)) ERRORES.add("piso " + f.id + ": jefe inexistente '" + f.jefe + "'");
    }

    interface Uso<T> { void usar(T t); }
    static <T> void cargarCarpeta(String sub, Class<T> c, Uso<T> uso) {
        try (var s = Files.list(DIR.resolve(sub))) {
            for (Path p : s.sorted().toList()) {
                if (!p.toString().endsWith(".json")) continue;
                try { T t = G.fromJson(Files.readString(p, StandardCharsets.UTF_8), c); if (t != null) uso.usar(t); }
                catch (Exception e) { ERRORES.add(sub + "/" + p.getFileName() + ": " + e.getMessage()); }
            }
        } catch (Exception e) { ERRORES.add(sub + ": " + e); }
    }

    public static <T> T leer(Path p, Class<T> c, T def) {
        try {
            if (Files.exists(p)) { T t = G.fromJson(Files.readString(p, StandardCharsets.UTF_8), c); if (t != null) { escribir(p, t); return t; } }
        } catch (Exception e) { ERRORES.add(p.getFileName() + ": " + e.getMessage()); return def; }
        escribir(p, def);
        return def;
    }
    public static void escribir(Path p, Object o) {
        try { Files.createDirectories(p.getParent()); Files.writeString(p, G.toJson(o), StandardCharsets.UTF_8); } catch (Exception ignored) {}
    }
}
