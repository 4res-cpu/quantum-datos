package net.quantum.dungeons.boss;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.red.Red;
import java.util.List;
import java.util.function.Consumer;

/** Capa exclusivamente visual; un fallo de FX no puede detener el ataque ni cambiar sus cálculos. */
final class CombatFx {
    private CombatFx() {}
    private static long nextWarning;
    static CombatFrame.Pos pos(Vec3d p) { return new CombatFrame.Pos(p.x,p.y,p.z); }
    private static void warn(Throwable e) {
        long now=System.nanoTime();
        if(nextWarning==0 || now-nextWarning>=0) {
            nextWarning=now+60_000_000_000L;
            QuantumDungeons.LOG.warn("[Dungeons] Combat FX omitido: {}",e.toString());
        }
    }
    private static void frame(JefeVivo j, Consumer<CombatFrame> draw) {
        if(!Cfg.general.particulas) return;
        try {
            CombatFrame f=new CombatFrame(p -> j.sala.dentro(p.x(),p.y(),p.z())
                && p.y()>=j.sala.min.getY() && p.y()<=j.sala.max.getY()+.5);
            draw.accept(f);
            // Límite por jefe y tick: una lluvia de portales no carga de partículas al cliente.
            if(j.fxTick!=j.in.tick) { j.fxTick=j.in.tick; j.fxPoints=0; }
            int n=f.points().size();
            if(j.fxPoints+n>480) return;
            j.fxPoints+=n;
            String frame=f.encode();
            if(frame.equals("1")) return;
            String data=j.in.mundo().getRegistryKey().getValue()+"|"+frame;
            for(ServerPlayerEntity p:j.in.jugadores()) {
                if(!j.sala.dentro(p.getX(),p.getY(),p.getZ())) continue;
                try { Red.efecto(p,data); } catch(RuntimeException | LinkageError e) { warn(e); }
            }
        } catch(RuntimeException | LinkageError e) { warn(e); }
    }
    static void lines(JefeVivo j,List<AtaquesAlpha.Trazo> lines,String type,double progress,boolean impact) {
        frame(j,f -> { for(var t:lines) {
            if(type.equals("steel")) f.blade(CombatFrame.Color.STEEL,pos(t.a()),pos(t.b()),progress,t.ancho()>1.2,impact);
            else f.cellular(pos(t.a()),pos(t.b()),t.ancho(),progress,impact);
        } });
    }
    static void shield(JefeVivo j,Vec3d c,double r,double progress,boolean impact) {
        frame(j,f->f.shield(pos(c),r,progress,impact));
    }
    static void corona(JefeVivo j,Vec3d c,double min,double max,double progress,boolean impact) {
        frame(j,f->f.corona(pos(c),min,max,progress,impact));
    }
    static void meteor(JefeVivo j,List<Vec3d> centers,double progress,boolean impact) {
        frame(j,f->{for(Vec3d c:centers) f.meteor(pos(c),progress,impact);});
    }
    static void pulse(JefeVivo j,Vec3d c,double r) { frame(j,f->f.pulse(pos(c),r)); }
    static void ghostPortal(JefeVivo j,Vec3d c,Vec3d toward,boolean launch) {
        if(j.activo() && j.esGengar()) frame(j,f->f.ghostPortal(pos(c),pos(toward),1.2,launch));
    }
    static void ghostRing(JefeVivo j,Vec3d c,double r,boolean impact) {
        if(j.activo() && j.esGengar()) frame(j,f->f.ghostRing(pos(c),r,impact));
    }
    static void ghostTrail(JefeVivo j,Vec3d a,Vec3d b,boolean impact) {
        if(j.activo() && j.esGengar()) frame(j,f->f.ghostTrail(pos(a),pos(b),impact));
    }
    static void ghostVortex(JefeVivo j,Vec3d c,double r,double progress,boolean impact) {
        if(j.activo() && j.esGengar()) frame(j,f->f.ghostVortex(pos(c),r,progress,impact));
    }
    static void ghostFall(JefeVivo j,Vec3d c,double r,double progress,boolean impact) {
        if(j.activo() && j.esGengar()) frame(j,f->f.ghostFall(pos(c),r,progress,impact));
    }
    static void ghostMirrors(JefeVivo j,List<Vec3d> centers) {
        if(j.activo() && j.esGengar()) frame(j,f->{for(Vec3d c:centers)f.aura(CombatFrame.Color.GHOST,pos(c),.45,false);});
    }
    static void aura(JefeVivo j,Vec3d c,double progress,boolean victory) {
        CombatFrame.Color color=switch(j.def.especie) {
            case "aegislash" -> CombatFrame.Color.GOLD;
            case "volcarona" -> CombatFrame.Color.FIRE;
            case "zygarde", "rillaboom" -> CombatFrame.Color.CELL;
            case "gengar" -> CombatFrame.Color.GHOST;
            default -> CombatFrame.Color.WHITE;
        };
        frame(j,f->f.aura(color,pos(c),progress,victory));
    }
}
