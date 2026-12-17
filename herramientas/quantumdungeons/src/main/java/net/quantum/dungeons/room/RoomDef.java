package net.quantum.dungeons.room;

import java.util.ArrayList;
import java.util.List;

/** Sala creada por builders: estructura NBT + marcadores relativos a su esquina mínima. */
public class RoomDef {
    public String id;
    public String tipo = "combate";            // entrada, combate, puzle, secreto, miniboss, guardian, jefe
    public List<String> pisos = new ArrayList<>(List.of("*"));
    public int[] tam = {40, 11, 40};
    public List<int[]> spawns = new ArrayList<>();
    public List<int[]> secretos = new ArrayList<>();
    public List<int[]> cofres = new ArrayList<>();
    public List<int[]> cristales = new ArrayList<>();
    public List<String> tipos = new ArrayList<>();       // varios usos posibles (además de tipo)
    public List<String> conectores = new ArrayList<>(List.of("N", "S", "W", "E")); // lados con salida
    public boolean rotar = true;
    public int sueloY = 0;                                 // altura del suelo transitable dentro de la plantilla
    public int peso = 10;
    public String autor = "";
    public boolean activa = true;
}
