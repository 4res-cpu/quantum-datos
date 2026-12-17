package net.quantum.dungeons.boss;

import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.instance.Instancia;

import java.util.*;
import java.util.function.Predicate;

/**
 * Encuentros originales de Quanta. Cada golpe se anuncia, tiene un área fija y un momento de impacto.
 * Los efectos se cancelan al cambiar de fase y nunca modifican bloques ni dañan fuera de la sala.
 */
final class AtaquesAlpha {
    private AtaquesAlpha() {}
    record Trazo(Vec3d a, Vec3d b, double ancho) {
        boolean toca(Vec3d p) { return Geometria.distanciaSegmento2(p.x, p.z, a.x, a.z, b.x, b.z) <= ancho*ancho; }
    }
    static boolean ejecutar(JefeVivo j, String ataque, ServerPlayerEntity objetivo, double d) {
        switch (ataque) {
            case "filo" -> filo(j, objetivo, d, false);
            case "estocada" -> filo(j, objetivo, d, true);
            case "contraataque" -> contraataque(j, d);
            case "corona_exterior" -> corona(j, d, false);
            case "corona_interior" -> corona(j, d, true);
            case "lluvia_solar" -> lluvia(j, d);
            case "fractura" -> fractura(j, d);
            case "red_celular" -> red(j, d);
            case "pulso_tectonico" -> pulso(j, d);
            default -> { return false; }
        }
        return true;
    }
    static Vec3d centro(JefeVivo j) { return Vec3d.ofCenter(j.sala.centro()).add(0, .65, 0); }
    static double radio(JefeVivo j) {
        return Math.max(3, Math.min(12, Math.min(j.sala.max.getX()-j.sala.min.getX(), j.sala.max.getZ()-j.sala.min.getZ()) / 2.0 - 1.5));
    }
    static Vec3d limitar(JefeVivo j, Vec3d p) {
        return new Vec3d(Math.max(j.sala.min.getX()+1, Math.min(j.sala.max.getX(), p.x)),
            centro(j).y, Math.max(j.sala.min.getZ()+1, Math.min(j.sala.max.getZ(), p.z)));
    }
    static boolean enSala(JefeVivo j, Entity e) { return j.sala.dentro(e.getX(),e.getY(),e.getZ()); }
    static void danar(JefeVivo j, Predicate<Entity> zona, double d, String tipo) {
        Set<UUID> vistos = new HashSet<>();
        // Una sola aplicación de daño por patrón, incluyendo Pokémon aliados.
        for (ServerPlayerEntity p : j.in.vivos()) if (enSala(j,p) && zona.test(p) && vistos.add(p.getUuid()))
            j.in.danarObjetivo(p,d,tipo,j.jefe);
        for (Entity p : new ArrayList<>(j.in.aliados.values())) if (p.isAlive() && enSala(j,p) && zona.test(p) && vistos.add(p.getUuid()))
            j.in.danarObjetivo(p,d,tipo,j.jefe);
    }
    static void aviso(JefeVivo j, String aviso, String anim) {
        j.in.avisoTodos(aviso);
        j.anim(anim);
        j.in.sonarTodos(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, .8f, 1.2f);
    }
    static void mostrar(JefeVivo j, List<Trazo> trazos, ParticleEffect pt) {
        ServerWorld w=j.in.mundo();
        for (Trazo t : trazos) {
            Vec3d dir=t.b.subtract(t.a); Vec3d lateral=new Vec3d(-dir.z,0,dir.x).normalize().multiply(t.ancho);
            Instancia.linea(w,t.a,t.b,pt);
            Instancia.linea(w,t.a.add(lateral),t.b.add(lateral),pt);
            Instancia.linea(w,t.a.subtract(lateral),t.b.subtract(lateral),pt);
        }
    }
    static void lineas(JefeVivo j, List<Trazo> trazos, int demora, double d, String tipo, ParticleEffect golpe) {
        for(int k=0;k<demora;k+=10) {
            final double progreso=(double)k/demora;
            j.despuesAlpha(k,()->{
                mostrar(j,trazos,ParticleTypes.END_ROD);
                CombatFx.lines(j,trazos,tipo,progreso,false);
            });
        }
        j.despuesAlpha(demora,()->{
            j.anim("physical");
            mostrar(j,trazos,golpe);
            CombatFx.lines(j,trazos,tipo,1,true);
            j.in.sonarTodos(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1f,.8f);
            danar(j,e->trazos.stream().anyMatch(t->t.toca(e.getPos())),d,tipo);
        });
    }
    // F1: traza la estocada antes de disparar, la víctima puede moverse libremente.
    static void filo(JefeVivo j, ServerPlayerEntity v, double d, boolean estocada) {
        Vec3d c=limitar(j,j.jefe.e.getPos()), dest=limitar(j,v.getPos());
        Vec3d dir=dest.subtract(c).normalize();
        if(dir.lengthSquared()<.001) dir=new Vec3d(1,0,0);
        List<Trazo> trazos=new ArrayList<>();
        trazos.add(new Trazo(c,limitar(j,c.add(dir.multiply(radio(j)*2))),estocada?1.6:1.1));
        if(!estocada && j.fase>=2) {
            Vec3d giro=dir.rotateY(.52f);
            trazos.add(new Trazo(c,limitar(j,c.add(giro.multiply(radio(j)*2))),1));
        }
        aviso(j,estocada?"&b✦ ESTOCADA &7— sal de la línea brillante.":"&b✦ CORTE REAL &7— apartaos de los filos.","status");
        lineas(j,trazos,estocada?32:26,d*(estocada?1.4:1.1),"steel",ParticleTypes.SWEEP_ATTACK);
    }
    static void contraataque(JefeVivo j,double d) {
        Vec3d c=limitar(j,j.jefe.e.getPos());
        double r=Math.min(5.5,radio(j));
        aviso(j,"&e✦ GUARDIA DEL REY &7— retrocede, el escudo devolverá energía.","status");
        j.jefe.escudoHasta=j.in.tick+32;
        for(int k=0;k<32;k+=8) {
            final double progreso=k/32.0;
            j.despuesAlpha(k,()->{
                Instancia.circulo(j.in.mundo(),c,r,ParticleTypes.ENCHANT,48);
                CombatFx.shield(j,c,r,progreso,false);
            });
        }
        j.despuesAlpha(32,()->{
            j.anim("special");
            Instancia.circulo(j.in.mundo(),c,r,ParticleTypes.SWEEP_ATTACK,24);
            CombatFx.shield(j,c,r,1,true);
            danar(j,e->Geometria.anillo(e.getX(),e.getZ(),c.x,c.z,0,r),d*1.3,"steel");
        });
    }
    // F2: alterna interior/exterior; hay siempre un espacio seguro comprobable.
    static void corona(JefeVivo j,double d,boolean interior) {
        Vec3d c=centro(j); double r=radio(j), corte=Math.max(2,r*.45);
        double min=interior?0:corte,max=interior?corte:r*1.45;
        aviso(j,interior?"&6☀ LLAMARADA CENTRAL &7— refugiaos en el exterior.":"&6☀ CORONA SOLAR &7— refugiaos en el centro.","status");
        for(int k=0;k<38;k+=8) {
            final double progreso=k/38.0;
            j.despuesAlpha(k,()->{
            Instancia.circulo(j.in.mundo(),c,corte,ParticleTypes.END_ROD,45);
            for(double rr=Math.max(.8,min+.7);rr<Math.min(r,max);rr+=2.1)
                Instancia.circulo(j.in.mundo(),c,rr,ParticleTypes.FLAME,22);
                CombatFx.corona(j,c,min,Math.min(r,max),progreso,false);
            });
        }
        j.despuesAlpha(38,()->{
            j.anim("special");
            j.in.sonarTodos(SoundEvents.ENTITY_BLAZE_SHOOT,1f,.7f);
            for(double rr=Math.max(1,min);rr<Math.min(r,max);rr+=1.7)
                Instancia.circulo(j.in.mundo(),c,rr,ParticleTypes.FLAME,40);
            CombatFx.corona(j,c,min,Math.min(r,max),1,true);
            danar(j,e->Geometria.anillo(e.getX(),e.getZ(),c.x,c.z,min,max),d*1.3,"fire");
        });
    }
    static void lluvia(JefeVivo j,double d) {
        List<Vec3d> puntos=new ArrayList<>();
        for(ServerPlayerEntity p:j.in.vivos()) if(enSala(j,p)) puntos.add(limitar(j,p.getPos()));
        if(puntos.isEmpty()) puntos.add(centro(j));
        aviso(j,"&6☀ LLUVIA DE CENIZA &7— aléjate de los círculos marcados.","special");
        for(int k=0;k<34;k+=8) {
            final double progreso=k/34.0;
            j.despuesAlpha(k,()->{
                for(Vec3d c:puntos) Instancia.circulo(j.in.mundo(),c,2.8,ParticleTypes.FLAME,28);
                CombatFx.meteor(j,puntos,progreso,false);
            });
        }
        j.despuesAlpha(34,()->{
            for(Vec3d c:puntos) j.in.mundo().spawnParticles(ParticleTypes.EXPLOSION,c.x,c.y,c.z,2,.4,.2,.4,0);
            CombatFx.meteor(j,puntos,1,true);
            danar(j,e->puntos.stream().anyMatch(c->Geometria.anillo(e.getX(),e.getZ(),c.x,c.z,0,2.8)),d*1.15,"fire");
        });
    }
    // F3: canales paralelos con un corredor de seguridad entre cada uno.
    static void fractura(JefeVivo j,double d) {
        Vec3d c=centro(j); double r=radio(j); boolean eje=j.r.nextBoolean();
        List<Trazo> lineas=new ArrayList<>();
        for(double off=-r+2;off<=r-1;off+=4) {
            Vec3d a=eje?c.add(-r,0,off):c.add(off,0,-r);
            Vec3d b=eje?c.add(r,0,off):c.add(off,0,r);
            lineas.add(new Trazo(limitar(j,a),limitar(j,b),.9));
        }
        aviso(j,"&a◆ FRACTURA HEXAGONAL &7— sitúate entre los canales.","status");
        lineas(j,lineas,40,d*1.35,"ground",ParticleTypes.ELECTRIC_SPARK);
    }
    static void red(JefeVivo j,double d) {
        Vec3d c=centro(j); double r=radio(j);
        double offset=j.r.nextDouble()*Math.PI;
        List<Trazo> lineas=new ArrayList<>();
        for(int k=0;k<6;k++) {
            double a=offset+k*Math.PI/3;
            Vec3d q=limitar(j,c.add(Math.cos(a)*r,0,Math.sin(a)*r));
            lineas.add(new Trazo(c,q,.8));
        }
        aviso(j,"&a◆ RED CELULAR &7— busca las cuñas libres entre los rayos.","special");
        lineas(j,lineas,38,d*1.5,"dragon",ParticleTypes.ELECTRIC_SPARK);
    }
    static void pulso(JefeVivo j,double d) {
        Vec3d c=centro(j); double r=radio(j);
        Set<UUID> golpeados=new HashSet<>();
        aviso(j,"&a◆ PULSO TECTÓNICO &7— salta al llegar la onda.","physical");
        Instancia.circulo(j.in.mundo(),c,2,ParticleTypes.END_ROD,30);
        for(int k=1;k<=5;k++) {
            final double rad=r*k/5;
            j.despuesAlpha(20+k*6,()->{
                Instancia.circulo(j.in.mundo(),c,rad,ParticleTypes.CLOUD,Math.max(18,(int)(rad*6)));
                CombatFx.pulse(j,c,rad);
                danar(j,e->e.isOnGround() && Geometria.anillo(e.getX(),e.getZ(),c.x,c.z,Math.max(0,rad-1.1),rad+1.1) && golpeados.add(e.getUuid()),d,"ground");
            });
        }
    }
}
