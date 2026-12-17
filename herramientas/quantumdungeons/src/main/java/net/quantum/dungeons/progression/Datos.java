package net.quantum.dungeons.progression;

import com.google.gson.reflect.TypeToken;
import net.quantum.dungeons.core.Cfg;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Persistencia en JSON (escritura atómica con archivo temporal). */
public final class Datos {
    private Datos() {}
    public static class Retorno { public String dim; public double x, y, z; public float yaw, pitch; public String modo; }
    public static class Limpieza { public int slot; public List<int[]> cajas = new ArrayList<>(); }

    public static Map<UUID, Perfil> perfiles = new HashMap<>();
    public static Map<UUID, Retorno> retornos = new HashMap<>();
    public static List<Limpieza> limpiezas = new ArrayList<>();
    /** Registro de armas físicas: uid -> pieza (ver gear.Armas). Nunca se borran entradas. */
    public static Map<String, net.quantum.dungeons.gear.Pieza> armas = new HashMap<>();
    static boolean sucio, armasSucio;
    static Path dir() { return Cfg.DIR.resolve("data"); }

    public static void cargar() {
        perfiles = leer("perfiles.json", new TypeToken<Map<UUID, Perfil>>() {}.getType(), new HashMap<>());
        retornos = leer("retornos.json", new TypeToken<Map<UUID, Retorno>>() {}.getType(), new HashMap<>());
        limpiezas = leer("limpiezas.json", new TypeToken<List<Limpieza>>() {}.getType(), new ArrayList<>());
        armas = leer("armas.json", new TypeToken<Map<String, net.quantum.dungeons.gear.Pieza>>() {}.getType(), new HashMap<>());
        // migración de clases antiguas a las cinco del RPG (asesino, mago, tanque, arquero, sanador) sin perder experiencia
        boolean cambio = false;
        boolean hayAntiguas = false;
        for (Perfil p : perfiles.values()) if (net.quantum.dungeons.classsystem.Clases.MIGRAR.containsKey(p.clase) || p.xpClase.keySet().stream().anyMatch(net.quantum.dungeons.classsystem.Clases.MIGRAR::containsKey)) hayAntiguas = true;
        if (hayAntiguas) respaldo("perfiles.json", "perfiles.pre-rpg.json.bak");
        for (Perfil p : perfiles.values()) {
            String n = net.quantum.dungeons.classsystem.Clases.MIGRAR.get(p.clase);
            if (n != null) { p.clase = n; cambio = true; }
            for (var e : net.quantum.dungeons.classsystem.Clases.MIGRAR.entrySet()) {
                Long xp = p.xpClase.remove(e.getKey());
                if (xp != null) { p.xpClase.merge(e.getValue(), xp, Long::sum); cambio = true; }
            }
        }
        if (cambio) guardarPerfiles();
    }
    @SuppressWarnings("unchecked")
    public static <T> T leer(String f, java.lang.reflect.Type t, T def) {
        try { Path p = dir().resolve(f); if (Files.exists(p)) { T r = (T) Cfg.G.fromJson(Files.readString(p, StandardCharsets.UTF_8), t); if (r != null) return r; } }
        catch (Exception e) { try { Files.copy(dir().resolve(f), dir().resolve(f + ".corrupto-" + System.currentTimeMillis())); } catch (Exception ignored) {} }
        return def;
    }
    public static boolean escribir(String f, Object o) {
        try {
            Files.createDirectories(dir());
            Path tmp = dir().resolve(f + ".tmp");
            Files.writeString(tmp, Cfg.G.toJson(o), StandardCharsets.UTF_8);
            try { Files.move(tmp, dir().resolve(f), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(tmp, dir().resolve(f), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (Exception e) {
            System.err.println("[QuantumDungeons] Error al guardar " + f + ": " + e.getMessage());
            return false;
        }
    }
    public static Perfil perfil(UUID u, String nombre) {
        Perfil p = perfiles.computeIfAbsent(u, k -> new Perfil());
        if (nombre != null && !nombre.isEmpty()) p.nombre = nombre;
        return p;
    }
    public static Perfil perfilSiExiste(UUID u) { return perfiles.get(u); }
    public static void marcar() { sucio = true; }
    public static void guardarPerfiles() { guardarPerfilesSeguro(); }
    public static boolean guardarPerfilesSeguro() { boolean ok = escribir("perfiles.json", perfiles); sucio = !ok; return ok; }
    public static void guardarSiSucio() { if (sucio) guardarPerfiles(); if (armasSucio) guardarArmas(); }
    public static void marcarArmas() { armasSucio = true; }
    public static boolean guardarArmas() { boolean ok = escribir("armas.json", armas); armasSucio = !ok; return ok; }
    /** Copia de seguridad de un archivo de datos (una sola vez: no se sobrescribe). */
    public static void respaldo(String f, String destino) {
        try { Path o = dir().resolve(f), d = dir().resolve(destino); if (Files.exists(o) && !Files.exists(d)) Files.copy(o, d); }
        catch (Exception e) { System.err.println("[QuantumDungeons] No se pudo respaldar " + f + ": " + e.getMessage()); }
    }
    public static void guardarRetornos() { escribir("retornos.json", retornos); }
    public static void guardarLimpiezas() { escribir("limpiezas.json", limpiezas); }
}
