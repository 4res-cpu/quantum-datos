package net.quantum.dungeons.gear;

import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.reward.Reliquias;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Migración del equipo virtual de la 0.5.x al RPG de armas físicas. No borra nada:
 * - perfiles.json se copia a perfiles.pre-rpg.json.bak antes del primer cambio;
 * - el arsenal, las piezas equipadas y las reliquias se quedan en el perfil como archivo (ya no suman);
 * - las armas que tienen equivalente 3D (Sable del Vigilante, Filo de Resonancia y Daga de Brasas → Daga Ninja)
 *   pasan a ser armas físicas con la misma rareza, estrellas y calidad;
 * - el resto (armas 2D, armaduras, escudos, accesorios, reliquias, orbes antiguos y materiales) se compensa con esencias;
 * - quien tenía un orbe antiguo recibe un Stormcall Rune Orb.
 * Se ejecuta una vez por perfil (Perfil.rpgMigrado) y deja un informe en data/migracion-rpg.txt.
 */
public final class Migracion {
    private Migracion() {}
    /** Equipo antiguo que tiene arma 3D equivalente. */
    public static final Map<String, String> EQUIVALENTES = Map.of("sable_vigilante", "sable_vigilante", "filo_de_resonancia", "filo_de_resonancia", "daga_brasas", "daga_ninja");
    /** Materiales antiguos → {tipo de esencia, esencia por unidad}. */
    static final Map<String, Object[]> MATERIALES = new LinkedHashMap<>();
    static {
        MATERIALES.put("fragmento_ruina", new Object[]{"espectral", 1}); MATERIALES.put("polvo_espectral", new Object[]{"espectral", 1});
        MATERIALES.put("acero_fantasmal", new Object[]{"espectral", 4}); MATERIALES.put("piedra_mejora", new Object[]{"espectral", 2});
        MATERIALES.put("escama_ceniza", new Object[]{"silvestre", 1}); MATERIALES.put("seda_solar", new Object[]{"silvestre", 2});
        MATERIALES.put("nucleo_igneo", new Object[]{"silvestre", 4}); MATERIALES.put("cristal_prismatico", new Object[]{"silvestre", 6});
        MATERIALES.put("celula_zygarde", new Object[]{"telurica", 2}); MATERIALES.put("nucleo_zygarde", new Object[]{"telurica", 6});
        MATERIALES.put("polvo_estelar", new Object[]{"telurica", 8});
    }
    public static String esenciaDePiso(String piso) { return switch (piso == null ? "" : piso) { case "f2" -> "silvestre"; case "f3" -> "telurica"; default -> "espectral"; }; }

    public static void ejecutar() {
        Map<String, String> pisoAntiguo = pisosAntiguos();
        List<String> informe = new ArrayList<>();
        boolean respaldado = false;
        for (var e : Datos.perfiles.entrySet()) {
            Perfil pf = e.getValue();
            if (pf.rpgMigrado) continue;
            if (!respaldado) { Datos.respaldo("perfiles.json", "perfiles.pre-rpg.json.bak"); Datos.respaldo("armas.json", "armas.pre-rpg.json.bak"); respaldado = true; }
            informe.add(e.getKey() + " " + pf.nombre + ": " + migrar(e.getKey(), pf, pisoAntiguo));
        }
        if (informe.isEmpty()) return;
        Datos.guardarPerfiles(); Datos.guardarArmas();
        try {
            var f = Cfg.DIR.resolve("data").resolve("migracion-rpg.txt");
            Files.writeString(f, String.join("\n", informe) + "\n", StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ex) { QuantumDungeons.LOG.warn("[Dungeons] No se pudo escribir el informe de migración: {}", ex.toString()); }
        QuantumDungeons.LOG.info("[Dungeons] Migración al RPG: {} perfiles.", informe.size());
    }

    static String migrar(UUID u, Perfil pf, Map<String, String> pisoAntiguo) {
        Map<String, Long> ganado = new TreeMap<>();
        int armas = 0, compensadas = 0;
        boolean teniaOrbe = false;
        Set<String> vistos = new HashSet<>();
        List<Pieza> todas = new ArrayList<>(pf.arsenal); todas.addAll(pf.pendientes);
        for (Pieza p : todas) {
            if (p == null || p.uid == null || !vistos.add(p.uid)) continue;
            String nuevo = EQUIVALENTES.get(p.def);
            Catalogo.Def d = nuevo == null ? null : Catalogo.get(nuevo);
            if (d != null) {
                Pieza n = Pieza.conCalidad(d, p.rar(), calidadAntigua(p), "migrada (" + p.def + ")");
                n.estrellas = Math.min(Pieza.MAX_ESTRELLAS, p.estrellas);
                Armas.registrar(n, u);
                pf.entregas.add(n.uid);
                Equipo.registro(pf, "migración: " + p.uid + " " + p.def + " -> arma " + n.uid + " " + n.def + " " + n.rareza);
                armas++;
                continue;
            }
            if (p.def != null && p.def.startsWith("orbe_")) teniaOrbe = true;
            String tipo = esenciaDePiso(pisoAntiguo.getOrDefault(p.def, "entrada"));
            long n = (long) p.rar().esencia * (1 + p.estrellas);
            ganado.merge(tipo, n, Long::sum);
            compensadas++;
        }
        for (Reliquias.Reliquia r : pf.reliquias) { if (r == null) continue; ganado.merge("espectral", (long) Reliquias.rareza(r.rareza).valor() / 2 * (1 + r.mejoras), Long::sum); compensadas++; }
        for (var m : MATERIALES.entrySet()) {
            int c = pf.materiales.getOrDefault(m.getKey(), 0);
            if (c <= 0) continue;
            ganado.merge((String) m.getValue()[0], (long) c * (Integer) m.getValue()[1], Long::sum);
            pf.materialesAntiguos.merge(m.getKey(), c, Integer::sum);
            pf.materiales.remove(m.getKey());
        }
        // cofres finales de la versión anterior sin abrir: se compensan con esencia del piso según el rango obtenido
        // (D=común ... S+=mítico) y se cierran, para que no se pierdan ni se puedan abrir con el sistema nuevo
        for (CofresFinales.Sesion se : pf.cofres) {
            if (se == null || se.rpg || se.cerrada()) continue;
            Rareza r = Rareza.values()[Math.min(Rareza.values().length - 1, CofresFinales.rangoIdx(se.rango == null ? "D" : se.rango))];
            String sp = se.piso == null ? "" : se.piso;
            String tipo = sp.contains("3") ? "telurica" : sp.contains("2") ? "silvestre" : "espectral";
            ganado.merge(tipo, (long) r.esencia, Long::sum);
            se.abiertos.add("compensado-rpg");
            compensadas++;
        }
        // pf.esencia sigue siendo la Esencia Pokémon del reciclador de Pokémon (economía aparte): no se toca
        for (var g : ganado.entrySet()) pf.esencias.merge(g.getKey(), g.getValue(), Long::sum);
        if (teniaOrbe) {
            Catalogo.Def o = Catalogo.get("orbe_stormcall");
            if (o != null) { Pieza n = Pieza.tirar(o, Rareza.RARO, new Random(), "migración (orbe antiguo)"); Armas.registrar(n, u); pf.entregas.add(n.uid); }
        }
        pf.rpgMigrado = true;
        String res = armas + " armas físicas, " + compensadas + " piezas compensadas, esencias " + ganado + (teniaOrbe ? ", orbe Stormcall" : "");
        Equipo.registro(pf, "migración al RPG: " + res);
        Datos.marcar();
        return res;
    }
    static double calidadAntigua(Pieza p) {
        // la calidad antigua se medía contra la definición vieja; sin ella, la media
        return 0.5;
    }
    /** Piso de cada objeto del catálogo antiguo (de la copia equipo.pre-rpg.json.bak, si existe). */
    static Map<String, String> pisosAntiguos() {
        Map<String, String> m = new HashMap<>();
        try {
            var f = Cfg.DIR.resolve("equipo.pre-rpg.json.bak");
            if (Files.exists(f)) {
                Catalogo.Datos d = Cfg.G.fromJson(Files.readString(f, StandardCharsets.UTF_8), Catalogo.Datos.class);
                if (d != null && d.objetos != null) for (var e : d.objetos.entrySet()) if (e.getValue() != null) m.put(e.getKey(), e.getValue().piso);
            }
        } catch (Exception e) { QuantumDungeons.LOG.warn("[Dungeons] No se pudo leer el catálogo antiguo: {}", e.toString()); }
        return m;
    }

    /** Arma inicial de la clase actual, una vez por clase. */
    public static void iniciales(ServerPlayerEntity pl) {
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        if (pf.iniciales.contains(pf.clase)) return;
        String id = switch (pf.clase) { case "mago" -> "baculo_vacio"; case "tanque" -> "lanza_ignea"; case "arquero" -> "arco_tormentas"; case "sanador" -> "espada_arbol"; default -> "espada_gladiador"; };
        Catalogo.Def d = Catalogo.get(id);
        if (d == null) return;
        pf.iniciales.add(pf.clase);
        Pieza p = Pieza.tirar(d, Rareza.COMUN, new Random(), "equipo inicial");
        p.bloqueada = true;
        Equipo.otorgarPieza(pf, p, pl.getUuid());
    }
}
