package net.quantum.dungeons.instance;

import net.quantum.dungeons.boss.BossDef;
import java.util.List;

/** Restauración del Carnaval de las Sombras a partir del piso y jefe originales.
 * Recupera F1 conservando la identidad de progreso y botín existente.
 */
public final class GengarClasico {
    public static final String ID = "f1";
    public static final String JEFE = "gengar_ilusiones";
    private GengarClasico() {}


    public static FloorDef piso() {
        FloorDef f = new FloorDef();
        f.id=ID; f.orden=1; f.nombre="Piso 1 · Carnaval de las Sombras";
        f.tema="Espectros, clones y ataques sorpresa"; f.requisito="entrada";
        f.nivelMinimo=0; f.salasCombate=4; f.salasPuzle=1; f.salasSecretas=1;
        f.enemigosPorSala=4; f.nivelEnemigos=20;
        f.enemigos.addAll(List.of(
            new FloorDef.EnemyDef("gastly","distancia",10),
            new FloorDef.EnemyDef("haunter","emboscada",8),
            new FloorDef.EnemyDef("misdreavus","distancia",6),
            new FloorDef.EnemyDef("shuppet","melee",6),
            new FloorDef.EnemyDef("duskull","tanque",4)));
        f.miniboss=new FloorDef.EnemyDef("banette","emboscada",1);
        f.guardian="dusknoir"; f.oleadasGuardian=3; f.jefe=JEFE; f.tiempoPar=480;
        f.bloquePared="minecraft:purpur_block"; f.bloqueSuelo="minecraft:crying_obsidian";
        f.bloqueLuz="minecraft:soul_lantern"; f.xp=140; return f;
    }

    private static BossDef.Fase fase(double hp,String nombre,String mensaje,int intervalo,String... ataques) {
        BossDef.Fase f=new BossDef.Fase(); f.hpBajo=hp; f.nombre=nombre;
        f.mensaje=mensaje; f.intervalo=intervalo; f.ataques.addAll(List.of(ataques)); return f;
    }
    /** Copia fiel de parámetros de gengar_ilusiones.json conservado en Network. */
    public static BossDef jefe() {
        BossDef b=new BossDef(); b.id=JEFE; b.nombre="Gengar, Señor de las Ilusiones"; b.especie="gengar";
        b.nivel=30; b.hp=832.0; b.danio=5.4; b.enrageSegundos=360; b.color="PURPLE";
        b.dialogoInicio.add("&7Gengar, Señor de las Ilusiones &7los estaba esperando...");
        b.fases.add(fase(1.0,"Función de sombras","&5¡Bienvenidos a mi carnaval! &7¿Pueden verme?",45,"proyectil","circulo","invisible"));
        b.fases.add(fase(.85,"Portales","&dGengar, Señor de las Ilusiones &7abre portales a su alrededor.",40,"portales","proyectil"));
        BossDef.Fase truco=fase(.55,"Truco final","&5¿Cuál de nosotros es el verdadero?",40,"proyectil","embestida","circulo");
        truco.clones=3; b.fases.add(truco);
        BossDef.Fase furia=fase(.15,"Furia desatada","&4&lGengar, Señor de las Ilusiones &cpierde el control: &f¡todo o nada!",22,"meteoro","vortice","portales","laser","lluvia");
        furia.invocar="landorus"; furia.invocarN=1; b.fases.add(furia);
        return b;
    }
}
