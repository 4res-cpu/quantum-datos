package net.quantum.dungeons.instance;

import java.util.ArrayList;
import java.util.List;

/** Un piso (Entrada, F1..F7, M1..M7). Todo editable en config/quantumdungeons/floors/*.json. */
public class FloorDef {
    public String id;
    public int orden;
    public String nombre;
    public String tema = "";
    public boolean master;
    public String requisito;          // piso que hay que haber completado
    public int nivelMinimo;           // nivel de mazmorra mínimo
    public int salasCombate = 4;
    public int salasPuzle = 1;
    public int salasSecretas = 1;
    public int enemigosPorSala = 4;
    public int nivelEnemigos = 20;
    public List<EnemyDef> enemigos = new ArrayList<>();
    public EnemyDef miniboss;
    public String guardian = "dusknoir"; // sala de sangre: invoca oleadas antes del jefe
    public int oleadasGuardian = 3;
    public String jefe;
    public int tiempoPar = 600;       // segundos para la puntuación de velocidad
    public String bloquePared = "minecraft:deepslate_bricks";
    public String bloqueSuelo = "minecraft:polished_deepslate";
    public String bloqueLuz = "minecraft:sea_lantern";
    public double multHp = 1.0;
    public double multDanio = 1.0;
    public List<String> modificadores = new ArrayList<>();
    public int xp = 100;
    public String musica = "";

    public static class EnemyDef {
        public String especie;
        public String rol = "melee";   // melee, distancia, veloz, tanque, sanador, explosivo, invocador, emboscada
        public int peso = 10;
        public int nivelExtra = 0;
        public String props = "";
        public double multHp = 1.0;
        public EnemyDef() {}
        public EnemyDef(String e, String r, int p) { especie = e; rol = r; peso = p; }
    }
}
