import net.quantum.dungeons.boss.Geometria;
import net.quantum.dungeons.instance.Dificultad;
import net.quantum.dungeons.gear.Rareza;
public class AlphaSmoke {
    static int tests;
    static void ok(boolean v,String test){if(!v)throw new AssertionError(test);tests++;}
    public static void main(String[] args){
        ok(Geometria.distanciaSegmento2(2,0,0,0,4,0)==0,"punto sobre línea");
        ok(Geometria.distanciaSegmento2(2,2,0,0,4,0)==4,"perpendicular");
        ok(Geometria.distanciaSegmento2(6,0,0,0,4,0)==4,"no daña fuera del extremo");
        ok(Geometria.distanciaSegmento2(0,2,0,0,0,0)==4,"segmento degenerado");
        ok(Geometria.anillo(4,0,0,0,3,5),"anillo exterior");
        ok(!Geometria.anillo(2,0,0,0,3,5),"centro seguro");
        ok(!Geometria.anillo(6,0,0,0,3,5),"exterior seguro");
        ok(Geometria.anillo(0,0,0,0,0,3),"corona interior");
        ok(Dificultad.de("exploracion").vida()<Dificultad.de("normal").vida(),"exploración reduce vida");
        ok(Dificultad.de("cuantica").vida()>Dificultad.de("normal").vida(),"cuántica aumenta vida");
        ok(Dificultad.de("cuantica").danio()>Dificultad.de("normal").danio(),"cuántica aumenta daño");
        ok(Rareza.MITICO.almenos(Rareza.LEGENDARIO),"orden de rarezas");
        ok(!Rareza.COMUN.almenos(Rareza.RARO),"común no supera raro");
        ok(Rareza.MITICO.peso<Rareza.COMUN.peso,"mítico menos probable");
        System.out.println("AlphaSmoke: "+tests+" comprobaciones correctas");
    }
}
