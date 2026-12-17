package net.quantum.dungeons.instance;

import java.util.List;

/** Modos de dificultad: cambian números y también mecánicas (modificadores, élites, curación). */
public record Dificultad(String id, String nombre, String color, double vida, double danio, double probMod, int elitesExtra, double botin, String rangoMaximo, String descripcion) {
    public static final List<Dificultad> TODAS = List.of(
        new Dificultad("exploracion", "Exploración", "§a", 0.6, 0.5, 0.0, 0, 0.5, "B", "Para aprender: enemigos débiles, sin modificadores. Rango máximo B."),
        new Dificultad("normal", "Normal", "§f", 1.0, 1.0, 0.10, 0, 1.0, "S+", "La experiencia pensada para cada piso."),
        new Dificultad("dificil", "Difícil", "§6", 1.4, 1.3, 0.25, 1, 1.4, "S+", "Más modificadores y un élite extra por sala. Botín x1,4."),
        new Dificultad("pesadilla", "Pesadilla", "§c", 1.9, 1.6, 0.45, 2, 1.9, "S+", "Casi todo tiene modificadores, curación enemiga y jefes más rápidos. Botín x1,9."),
        new Dificultad("cuantica", "Cuántica", "§5", 2.6, 2.0, 0.75, 3, 2.6, "S+", "Para equipos expertos: todo es élite y la furia llega antes. Botín x2,6."));
    public static Dificultad de(String id) { for (Dificultad d : TODAS) if (d.id.equals(id)) return d; return TODAS.get(1); }
    public Dificultad siguiente() { int i = TODAS.indexOf(this); return TODAS.get((i + 1) % TODAS.size()); }
}
