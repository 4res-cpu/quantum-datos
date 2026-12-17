package net.quantum.dungeons.gear;

/**
 * Las 14 estadísticas del equipo. Cada una tiene un efecto real en el combate de la mazmorra
 * (ver Instancia: golpeJugador, danarObjetivo, habilidades, regeneración, aliados y orbes).
 * Solo cuentan dentro de la mazmorra: fuera no existen.
 */
public enum Stat {
    DANIO_FISICO("danio_fisico", "Daño físico", false, "§c", true),
    DANIO_ELEMENTAL("danio_elemental", "Daño elemental", false, "§d", true),
    FUERZA("fuerza", "Fuerza", true, "§c", true),
    PROB_CRITICO("prob_critico", "Prob. de crítico", true, "§9", false),
    DANIO_CRITICO("danio_critico", "Daño crítico", true, "§9", false),
    DEFENSA("defensa", "Defensa", false, "§a", true),
    VIDA("vida", "Vida extra", false, "§c", true),
    VELOCIDAD("velocidad", "Velocidad", true, "§f", false),
    REGENERACION("regeneracion", "Regeneración", false, "§a", true),
    ROBO_VIDA("robo_vida", "Robo de vida", true, "§4", false),
    CURACION("curacion", "Curación", true, "§a", true),
    REDUCCION_RECARGA("reduccion_recarga", "Reducción de recarga", true, "§b", false),
    PODER_POKEMON("poder_pokemon", "Poder de tu Pokémon", true, "§e", true),
    MANA("mana", "Maná", false, "§b", true);

    public final String id, nombre, color;
    public final boolean porcentaje;
    /** Estadística principal: la suben las estrellas y la rareza. Crítico, robo de vida, velocidad y recarga no. */
    public final boolean principal;
    Stat(String id, String nombre, boolean porcentaje, String color, boolean principal) { this.id = id; this.nombre = nombre; this.porcentaje = porcentaje; this.color = color; this.principal = principal; }

    public static Stat de(String id) {
        for (Stat s : values()) if (s.id.equals(id)) return s;
        return null;
    }
    /** Texto del valor: los porcentajes se guardan como fracción (0.05 = 5%). */
    public String valor(double v) {
        if (porcentaje) return (v >= 0 ? "+" : "") + String.format(java.util.Locale.ROOT, "%.1f", v * 100) + "%";
        return (v >= 0 ? "+" : "") + (Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v));
    }
}
