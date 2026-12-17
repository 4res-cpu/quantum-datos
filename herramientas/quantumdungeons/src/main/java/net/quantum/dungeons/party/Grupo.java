package net.quantum.dungeons.party;

import java.util.*;

/** Grupo de 1 a 5 jugadores. */
public class Grupo {
    public UUID lider;
    public final List<UUID> miembros = new ArrayList<>();
    public final Set<UUID> invitados = new HashSet<>();
    public final Set<UUID> listos = new HashSet<>();
    public String piso = "entrada";
    public boolean publico;
    public int nivelMinimo;
    public String descripcion = "";
    public String dificultad = "normal";
    public int cuentaAtras = -1;
    public Grupo(UUID lider) { this.lider = lider; miembros.add(lider); }
}
