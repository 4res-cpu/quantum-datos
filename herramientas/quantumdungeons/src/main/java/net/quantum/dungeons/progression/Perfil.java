package net.quantum.dungeons.progression;

import java.util.*;

/** Progreso permanente de un jugador (Dungeon Level). */
public class Perfil {
    public int version = 1;
    public String nombre = "";
    public long xp;
    public Map<String, Long> xpClase = new HashMap<>();
    public String clase = "asesino";
    public Map<String, Integer> mejorPuntuacion = new HashMap<>();
    public Map<String, Integer> mejorTiempo = new HashMap<>();
    public Map<String, Integer> completados = new HashMap<>();
    public Map<String, Integer> jefesDerrotados = new HashMap<>();
    public int secretos, enemigos, muertes, revividos, partidas;
    public List<String> historial = new ArrayList<>();
    public Set<String> reclamadas = new HashSet<>();
    public int cofresSinSuerte;
    public long esencia;
    public int reciclados;
    public List<net.quantum.dungeons.reward.Reliquias.Reliquia> reliquias = new ArrayList<>();
    public String reliquiaEquipada = "";
    public LinkedHashSet<String> retos = new LinkedHashSet<>();
    // ---- equipo persistente de mazmorra (vive en el perfil, nunca como objeto real)
    public List<net.quantum.dungeons.gear.Pieza> arsenal = new ArrayList<>();
    /** ranura -> uid de la pieza equipada */
    public Map<String, String> equipado = new HashMap<>();
    /** materiales y consumibles: id -> cantidad */
    public Map<String, Integer> materiales = new HashMap<>();
    /** piezas que no cupieron en el arsenal: se reclaman desde "Recompensas pendientes" */
    public List<net.quantum.dungeons.gear.Pieza> pendientes = new ArrayList<>();
    /** cofres finales generados y aún sin cerrar */
    public List<net.quantum.dungeons.gear.CofresFinales.Sesion> cofres = new ArrayList<>();
    /** registro de transacciones (botín, cofres, forja, reciclaje) */
    public List<String> registro = new ArrayList<>();
    /** protección contra la mala suerte por piso */
    public Map<String, Integer> sinSuerte = new HashMap<>();
    public Set<String> descubiertos = new HashSet<>();
    public boolean primerEquipo;
    // ---- RPG (plan maestro): armas físicas, esencias, Créditos de Expedición
    /** Ya se migró el equipo virtual antiguo (no se borra: queda en arsenal/equipado como archivo). */
    public boolean rpgMigrado;
    /** Armas físicas que esperan hueco en el inventario para entregarse (uids del registro de armas). */
    public List<String> entregas = new ArrayList<>();
    /** Armas iniciales ya entregadas, por clase. */
    public Set<String> iniciales = new HashSet<>();
    /** Esencias por tipo: espectral (F1), silvestre (F2), telurica (F3). Recursos virtuales. */
    public Map<String, Long> esencias = new HashMap<>();
    /** Créditos de Expedición: solo se ganan en mazmorras. */
    public long creditos;
    public List<String> historialCE = new ArrayList<>();
    /** Encantamientos desbloqueados (id -> nivel máximo que puedes aplicar). */
    public Map<String, Integer> encantos = new HashMap<>();
    /** Medidor de suerte por piso: objetivo elegido y progreso. */
    public Map<String, net.quantum.dungeons.reward.Medidor.Estado> medidores = new HashMap<>();
    /** Arma y orbe que lleva ahora mismo (no se guardan). */
    public transient String armaActiva, orbeActivo;
    /** Piezas de armadura válidas puestas ahora (uid por ranura: casco, pechera, grebas, botas). Se recalcula, no se guarda. */
    public transient java.util.Map<String, String> armaduraActiva;
    /** Copia de lo que se convirtió en la migración (no se borra nada). */
    public Map<String, Integer> materialesAntiguos = new HashMap<>();
    public long esenciaAntigua;
    public long esencia(String tipo) { return esencias.getOrDefault(tipo, 0L); }

    public static int nivel(long xp) { return (int) Math.floor(Math.sqrt(xp / 60.0)); }
    public static long xpPara(int nivel) { return (long) (60L * nivel * nivel); }
    public int nivel() { return nivel(xp); }
    public int nivelClase(String c) { return nivel(xpClase.getOrDefault(c, 0L)); }
}
