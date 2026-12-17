import net.quantum.dungeons.instance.GengarClasico;
import net.quantum.dungeons.boss.CombatFrame;
import net.quantum.dungeons.cliente.CombatFxWire;
import java.util.List;
public class GengarSmoke {
    static int tests;
    static void ok(boolean condition,String name){if(!condition)throw new AssertionError(name);tests++;}
    public static void main(String[] args){
        var p=GengarClasico.piso(); var b=GengarClasico.jefe();
        ok(p.id.equals("f1") && p.orden==1 && p.requisito.equals("entrada")&&!p.master,"identidad del piso y progreso");
        ok(p.jefe.equals(b.id)&&b.especie.equals("gengar"),"jefe");
        ok(p.salasCombate==4&&p.salasPuzle==1&&p.salasSecretas==1&&p.enemigosPorSala==4,"estructura original");
        ok(p.enemigos.size()==5&&p.miniboss.especie.equals("banette")&&p.guardian.equals("dusknoir"),"enemigos originales");
        ok(p.xp==140&&p.tiempoPar==480&&p.nivelEnemigos==20,"progresión");
        ok(b.hp==832&&b.danio==5.4&&b.nivel==30&&b.enrageSegundos==360&&!b.estiloAlpha,"balance original");
        ok(b.fases.size()==4,"cuatro fases");
        ok(b.fases.get(0).ataques.equals(List.of("proyectil","circulo","invisible"))&&b.fases.get(0).intervalo==45,"sombras");
        ok(b.fases.get(1).hpBajo==.85&&b.fases.get(1).ataques.equals(List.of("portales","proyectil")),"portales");
        ok(b.fases.get(2).hpBajo==.55&&b.fases.get(2).clones==3&&b.fases.get(2).ataques.equals(List.of("proyectil","embestida","circulo")),"clones");
        ok(b.fases.get(3).hpBajo==.15&&b.fases.get(3).invocar.equals("landorus")&&b.fases.get(3).invocarN==1&&b.fases.get(3).intervalo==22,"furia");
        ok(b.fases.get(3).ataques.equals(List.of("meteoro","vortice","portales","laser","lluvia")),"ataques furia");
        var c=new CombatFrame.Pos(0,64,0);var target=c.add(4,0,0);
        var portal=new CombatFrame(q->true);portal.ghostPortal(c,target,1.2,true);
        ok(portal.points().size()==36 && portal.points().stream().allMatch(q->Math.abs(q.x())<1e-6),"portal vertical orientado");
        var ring=new CombatFrame(q->true);ring.ghostRing(c,3,true);
        ok(ring.points().stream().allMatch(q->Math.hypot(q.x(),q.z())<=3+1e-6),"círculo en zona");
        var trail=new CombatFrame(q->true);trail.ghostTrail(c,target,true);
        ok(trail.points().stream().allMatch(q->q.x()>=0&&q.x()<=4),"trazo acotado");
        var vortex=new CombatFrame(q->true);vortex.ghostVortex(c,9,1,true);
        ok(vortex.points().stream().allMatch(q->Math.hypot(q.x(),q.z())<=9+1e-6),"vórtice en zona");
        var sky=new CombatFrame(q->true);sky.ghostFall(c,5,0,false);
        var low=new CombatFrame(q->true);low.ghostFall(c,5,.8,false);
        ok(sky.points().getFirst().y()>low.points().getFirst().y(),"meteoro descendente");
        var clip=new CombatFrame(q->q.x()>=0&&q.z()>=0);clip.ghostRing(c,3,true);
        ok(clip.points().stream().allMatch(q->q.x()>=0&&q.z()>=0),"recorte");
        ok(CombatFxWire.decode("quantum:mazmorras|"+portal.encode(),"quantum:mazmorras",0,64,0).size()==portal.points().size(),"color fantasma protocolo");
        System.out.println("GengarSmoke: "+tests+" comprobaciones correctas");
    }
}
