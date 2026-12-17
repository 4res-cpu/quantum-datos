package net.quantum.dungeons.room;

import net.quantum.dungeons.core.Cfg;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Catálogo de salas de builders (config/quantumdungeons/rooms/*.json + world/generated/quantumdungeons/structures/*.nbt). */
public final class Salas {
    private Salas() {}
    public static final Map<String, RoomDef> SALAS = new LinkedHashMap<>();

    /** Copia de las salas que guardan los builders en el servidor: los despliegues no la pisan. */
    public static final Path MUNDO = Path.of("world", "generated", "quantumdungeons", "rooms");
    public static void cargar() {
        SALAS.clear();
        leer(Cfg.DIR.resolve("rooms"));
        leer(MUNDO);
    }
    static void leer(Path dir) {
        if (!Files.isDirectory(dir)) return;
        try (var s = Files.list(dir)) {
            for (Path p : s.sorted().toList()) {
                if (!p.toString().endsWith(".json")) continue;
                try { RoomDef r = Cfg.G.fromJson(Files.readString(p, StandardCharsets.UTF_8), RoomDef.class); if (r != null && r.id != null) SALAS.put(r.id, r); }
                catch (Exception e) { Cfg.ERRORES.add("rooms/" + p.getFileName() + ": " + e.getMessage()); }
            }
        } catch (Exception ignored) {}
    }
    public static void guardar(RoomDef r) {
        Cfg.escribir(Cfg.DIR.resolve("rooms/" + r.id + ".json"), r);
        try { Files.createDirectories(MUNDO); } catch (Exception ignored) {}
        Cfg.escribir(MUNDO.resolve(r.id + ".json"), r);
        SALAS.put(r.id, r);
    }
    public static boolean borrar(String id) {
        SALAS.remove(id);
        try { Files.deleteIfExists(MUNDO.resolve(id + ".json")); return Files.deleteIfExists(Cfg.DIR.resolve("rooms/" + id + ".json")); } catch (Exception e) { return false; }
    }
    public record Eleccion(RoomDef def, net.minecraft.util.BlockRotation rot) {}
    static final String[] LADOS = {"N", "E", "S", "W"};
    static String girar(String lado, int pasos) { int i = Arrays.asList(LADOS).indexOf(lado); return i < 0 ? lado : LADOS[(i + pasos) % 4]; }
    /** Elige una sala del tipo y piso pedidos cuyos conectores (rotados si se permite) cubran los lados necesarios. Prefiere coincidencia exacta. */
    /** Siempre usa salas de los builders: si no hay una del tipo exacto, cualquier otra (las salidas se abren con el pasillo). */
    public static Eleccion elegir(String tipo, String piso, Set<String> necesarios, Random r) {
        Eleccion e = elegir(tipo, piso, necesarios, r, true);
        if (e == null) e = elegir(null, piso, necesarios, r, true);
        if (e == null) e = elegir(null, piso, Set.of(), r, false);
        return e;
    }
    static Eleccion elegir(String tipo, String piso, Set<String> necesarios, Random r, boolean filtrarPiso) {
        List<Eleccion> exactas = new ArrayList<>(), validas = new ArrayList<>();
        List<Integer> pesosE = new ArrayList<>(), pesosV = new ArrayList<>();
        for (RoomDef d : SALAS.values()) {
            if (!d.activa || (filtrarPiso && !(d.pisos.contains("*") || d.pisos.contains(piso)))) continue;
            if (tipo != null && !(d.tipo.equalsIgnoreCase(tipo) || d.tipos.stream().anyMatch(t -> t.equalsIgnoreCase(tipo)))) continue;
            if (Math.max(d.tam[0], d.tam[2]) > Cfg.general.tamCelda - 2 || d.tam[1] > 44) continue;
            for (int k = 0; k < (d.rotar ? 4 : 1); k++) {
                Set<String> con = new HashSet<>();
                for (String c : d.conectores) con.add(girar(c, k));
                if (!con.containsAll(necesarios)) continue;
                net.minecraft.util.BlockRotation rot = net.minecraft.util.BlockRotation.values()[k];
                Eleccion e = new Eleccion(d, rot);
                if (con.equals(necesarios)) { exactas.add(e); pesosE.add(Math.max(1, d.peso)); } else { validas.add(e); pesosV.add(Math.max(1, d.peso)); }
            }
        }
        List<Eleccion> l = exactas.isEmpty() ? validas : exactas;
        List<Integer> p = exactas.isEmpty() ? pesosV : pesosE;
        if (l.isEmpty()) return null;
        int t = 0; for (int x : p) t += x;
        int x = r.nextInt(t);
        for (int i = 0; i < l.size(); i++) { x -= p.get(i); if (x < 0) return l.get(i); }
        return l.get(0);
    }
    /** Problemas de una sala (para /dungeons admin validate). */
    public static List<String> validar(RoomDef d) {
        List<String> e = new ArrayList<>();
        if (d.tam[0] > Cfg.general.tamCelda - 2 || d.tam[2] > Cfg.general.tamCelda - 2) e.add("mide más de " + (Cfg.general.tamCelda - 2) + " de ancho (no cabe en una celda)");
        if (d.tam[1] > 44) e.add("más de 44 de alto");
        if (d.tipo.equals("combate") && d.spawns.isEmpty()) e.add("sin puntos de aparición (se usarán posiciones al azar)");
        if (d.tipo.equals("puzle") && d.cristales.size() < 3) e.add("un puzle necesita al menos 3 cristales");
        for (int[] p : d.spawns) if (p[0] < 0 || p[2] < 0 || p[0] >= d.tam[0] || p[2] >= d.tam[2]) e.add("spawn fuera de la sala: " + Arrays.toString(p));
        return e;
    }
}
