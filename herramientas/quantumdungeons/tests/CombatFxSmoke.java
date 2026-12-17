import net.quantum.dungeons.boss.CombatFrame;
import net.quantum.dungeons.boss.Geometria;
import net.quantum.dungeons.cliente.CombatFxWire;

public class CombatFxSmoke {
    static int tests;
    static final CombatFrame.Pos C=new CombatFrame.Pos(0,64,0), B=C.add(10,0,0);
    static final String DIM="quantum:mazmorras";
    static CombatFrame f(){return new CombatFrame(p->true);}
    static void ok(boolean condition,String name){if(!condition)throw new AssertionError(name);tests++;}
    static double rad(CombatFrame.Point p){return Math.hypot(p.x(),p.z());}
    static boolean ring(CombatFrame f,double min,double max){return !f.points().isEmpty()&&f.points().stream().allMatch(p->rad(p)>=min-1e-6&&rad(p)<=max+1e-6);}
    static java.util.List<CombatFxWire.Point> decode(String data){return CombatFxWire.decode(data,DIM,0,64,0);}
    public static void main(String[] args) {
        var sword=f(); sword.blade(CombatFrame.Color.STEEL,C,B,1,false,true);
        ok(sword.points().size()==34,"filo completo");
        ok(sword.points().stream().allMatch(p->Geometria.distanciaSegmento2(p.x(),p.z(),0,0,10,0)<1e-9),"filo en trayectoria");
        ok(sword.points().stream().anyMatch(p->p.y()>65),"filo tridimensional");
        var thrust=f(); thrust.blade(CombatFrame.Color.STEEL,C,B,.5,true,false);
        ok(thrust.points().stream().allMatch(p->p.x()<=10),"estocada limitada al segmento");
        var shield=f(); shield.shield(C,5.5,.5,true); ok(ring(shield,0,5.5),"escudo no invade el exterior seguro");
        var outer=f(); outer.corona(C,4,10,.5,true); ok(ring(outer,4,10),"corona exterior no invade centro seguro");
        var inner=f(); inner.corona(C,0,4,.5,true); ok(ring(inner,0,4),"corona interior no invade exterior seguro");
        var sky=f(); sky.meteor(C,0,false); var late=f(); late.meteor(C,.9,false);
        ok(sky.points().stream().allMatch(p->p.y()>late.points().getFirst().y()),"meteoro desciende");
        var landing=f(); landing.meteor(C,1,true); ok(ring(landing,0,2.8),"impacto dentro del círculo de daño");
        var cells=f(); cells.cellular(C,B,.8,1,true);
        ok(cells.points().stream().allMatch(p->Geometria.distanciaSegmento2(p.x(),p.z(),0,0,10,0)<=.8*.8),"canal no invade corredor seguro");
        var wave=f(); wave.pulse(C,8); ok(ring(wave,8,8),"onda coincide con radio");
        var aura=f(); aura.aura(CombatFrame.Color.CELL,C,1,true); ok(aura.points().size()==48,"aura victoria");
        var clipped=new CombatFrame(p->p.x()>=0 && p.z()>=0 && p.y()<=65);
        clipped.aura(CombatFrame.Color.GOLD,C,1,true);
        ok(!clipped.points().isEmpty()&&clipped.points().stream().allMatch(p->p.x()>=0&&p.z()>=0&&p.y()<=65),"recorte de sala");
        var limited=f(); for(int i=0;i<1000;i++)limited.point(CombatFrame.Color.FIRE,C);
        ok(limited.points().size()==CombatFrame.MAX_POINTS,"presupuesto 160");
        var finite=f(); finite.point(CombatFrame.Color.GOLD,new CombatFrame.Pos(Double.NaN,64,0)); ok(finite.points().isEmpty(),"coordenadas no finitas");
        ok(decode(DIM+"|"+sword.encode()).size()==sword.points().size(),"servidor a cliente real");
        ok(decode("minecraft:overworld|"+sword.encode()).isEmpty(),"otra dimensión");
        ok(decode(DIM+"|2;0,0,6400,0").isEmpty(),"versión desconocida");
        ok(decode(DIM+"|1;9,0,6400,0;0,100000,6400,0;0,abc,0,0").isEmpty(),"inválidos y lejanos");
        ok(decode(DIM+"|1"+";0,0,6400,0".repeat(161)).isEmpty(),"límite filas cliente");
        ok(decode(DIM+"|1"+"x".repeat(8200)).isEmpty(),"límite bytes");
        ok(decode(DIM+"|"+limited.encode()).size()==160,"160 válidos extremo");
        System.out.println("CombatFxSmoke: "+tests+" comprobaciones correctas");
    }
}
