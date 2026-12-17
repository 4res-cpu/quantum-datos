package net.quantum.dungeons.boss;

import java.util.ArrayList;
import java.util.List;

/** Jefe configurable por fases. Ataques disponibles: proyectil, circulo, onda, embestida, laser, invocar, clones, invisible, curar, escudo, lluvia. */
public class BossDef {
    public String id;
    public String nombre;
    public String especie;
    public String props = "";
    public int nivel = 50;
    public double hp = 800;
    public double danio = 6;
    public int enrageSegundos = 360;
    public String color = "PURPLE";
    public boolean estiloAlpha = false; // fases obligatorias y ataques específicos
    public String mecanica = "";        // rillaboom, zygarde: puzles y escudos propios
    public List<String> dialogoInicio = new ArrayList<>();
    public List<Fase> fases = new ArrayList<>();

    public static class Fase {
        public double hpBajo = 1.0;        // la fase empieza cuando la vida baja de esta fracción
        public String nombre = "";
        public String mensaje = "";
        public List<String> ataques = new ArrayList<>();
        public int intervalo = 50;         // ticks entre ataques
        public String invocar = "";        // especie para invocar
        public int invocarN = 0;
        public int clones = 0;
        public boolean inmuneHastaInvocados;
        public String forma = "";          // propiedades de forma al entrar (p. ej. percent_cells=complete)
        public Fase() {}
    }
}
