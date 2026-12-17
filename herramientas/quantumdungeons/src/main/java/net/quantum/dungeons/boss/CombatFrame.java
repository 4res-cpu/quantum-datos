package net.quantum.dungeons.boss;

import java.util.ArrayList;
import java.util.List;

/** Geometría procedural propia de Quantum FX; no depende de Minecraft ni de otros mods. */
public final class CombatFrame {
    public static final int MAX_POINTS = 160;
    public static final int MAX_WIRE = 8192;
    public enum Color { STEEL, GOLD, FIRE, CELL, WHITE, SMOKE, GHOST }
    public record Point(Color color, double x, double y, double z) {}
    public record Pos(double x, double y, double z) {
        public Pos add(double dx, double dy, double dz) { return new Pos(x+dx,y+dy,z+dz); }
    }
    private final List<Point> points = new ArrayList<>();
    private final java.util.function.Predicate<Point> inside;
    public CombatFrame(java.util.function.Predicate<Point> inside) { this.inside = inside; }
    public List<Point> points() { return List.copyOf(points); }
    public void point(Color c, Pos p) {
        if (points.size() >= MAX_POINTS || !Double.isFinite(p.x) || !Double.isFinite(p.y) || !Double.isFinite(p.z)) return;
        Point q = new Point(c,p.x,p.y,p.z);
        if (inside.test(q)) points.add(q);
    }
    /** Perfil vertical de un filo dentro del segmento original. */
    public void blade(Color c, Pos a, Pos b, double progress, boolean thrust, boolean impact) {
        double dx=b.x-a.x, dz=b.z-a.z, length=Math.hypot(dx,dz);
        if (length < .001) return;
        double span=impact ? 1 : .25+.75*progress;
        for(int i=0;i<=16;i++) {
            double t=i/16.0*span;
            double h=.12+Math.sin(Math.PI*i/16.0)*(thrust ? .7 : 2.2)*(impact ? 1 : .6);
            Pos p=a.add(dx*t,h,dz*t);
            point(c,p);
            if(impact) point(Color.WHITE,p.add(0,-.12,0));
        }
    }
    /** Anillo elevado y nervaduras de energía. El radio horizontal nunca se amplía. */
    public void ring(Color c, Pos center, double radius, double height, double rotation, int n) {
        if (radius<0 || n<3 || n>64) return;
        for(int i=0;i<n;i++) {
            double a=rotation+2*Math.PI*i/n;
            point(c, center.add(radius*Math.cos(a),height,radius*Math.sin(a)));
        }
    }
    public void shield(Pos center,double radius,double progress,boolean impact) {
        for(int layer=0;layer<3;layer++) {
            double angle=(layer+1)*Math.PI/8;
            ring(layer==1?Color.WHITE:Color.GOLD,center,radius*Math.cos(angle),Math.min(3,radius*Math.sin(angle)),
                progress*Math.PI+layer*.25,24);
        }
        if(impact) ring(Color.STEEL,center,radius,.25,0,32);
    }
    /** Vórtice de fuego en un anillo que ya estaba marcado como peligroso. */
    public void corona(Pos center,double min,double max,double progress,boolean impact) {
        if (max<=min) return;
        double radius=min+(max-min)*.65;
        for(int i=0;i<32;i++) {
            double a=2*Math.PI*i/32+progress*3;
            double h=.25+(impact?2.1:1.0)*(1+Math.sin(3*a-progress*4))*.5;
            point(Color.FIRE,center.add(radius*Math.cos(a),h,radius*Math.sin(a)));
            if(impact) point(Color.GOLD,center.add(radius*Math.cos(a),.2,radius*Math.sin(a)));
        }
    }
    public void meteor(Pos center,double progress,boolean impact) {
        if(impact) {
            ring(Color.FIRE,center,2.2,.25,0,12);
            ring(Color.GOLD,center,1.3,.65,.2,10);
            return;
        }
        double h=.6+(1-progress)*5;
        for(int i=0;i<8;i++) {
            double a=i*Math.PI/4+progress*5;
            point(i%2==0?Color.FIRE:Color.GOLD, center.add(.45*Math.cos(a),h+i*.18,.45*Math.sin(a)));
        }
    }
    /** Canales celulares: espiral estrecha, sin dibujar el corredor seguro. */
    public void cellular(Pos a,Pos b,double width,double progress,boolean impact) {
        double dx=b.x-a.x,dz=b.z-a.z,len=Math.hypot(dx,dz);
        if(len<.001) return;
        for(int i=0;i<=14;i++) {
            double t=i/14.0, angle=2*Math.PI*(2*t+progress);
            double off=Math.cos(angle)*Math.min(width*.55,.55);
            point(Color.CELL,a.add(dx*t-dz/len*off,.65+.45*Math.sin(angle),dz*t+dx/len*off));
            if(impact && i%2==0) point(Color.WHITE,a.add(dx*t,.12,dz*t));
        }
    }
    public void pulse(Pos center,double radius) {
        ring(Color.CELL,center,radius,.14,0,36);
        ring(Color.WHITE,center,radius,.55,Math.PI/36,24);
    }
    /** Aura no ofensiva: entrada, cambio de fase, victoria. */
    public void aura(Color c,Pos center,double progress,boolean victory) {
        double radius=1.0+progress*2.0;
        for(int i=0;i<32;i++) {
            double a=i*Math.PI/8+progress*6;
            double h=.15+(i/31.0)*2.6;
            point(c,center.add(radius*Math.cos(a),h,radius*Math.sin(a)));
            if(victory && i%2==0) point(Color.WHITE,center.add(radius*Math.cos(a),h+.5,radius*Math.sin(a)));
        }
    }
    /** Portal vertical orientado hacia el disparo: arcos púrpura y anillo interior. */
    public void ghostPortal(Pos center,Pos toward,double radius,boolean launch) {
        double dx=toward.x-center.x,dz=toward.z-center.z, len=Math.hypot(dx,dz);
        double lx=len<.001?1:-dz/len, lz=len<.001?0:dx/len;
        for(int i=0;i<24;i++){
            double a=i*Math.PI/12;
            point(Color.GHOST,center.add(lx*radius*Math.cos(a),radius*Math.sin(a),lz*radius*Math.cos(a)));
            if(launch && i%2==0) point(Color.WHITE,center.add(lx*radius*.8*Math.cos(a),radius*.8*Math.sin(a),lz*radius*.8*Math.cos(a)));
        }
    }
    /** Anillo de sombra de la zona ya anunciada por el combate clásico. */
    public void ghostRing(Pos center,double radius,boolean impact) {
        ring(Color.GHOST,center,radius,.16,0,32);
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6;
            point(impact?Color.WHITE:Color.GHOST,center.add(radius*.88*Math.cos(a),impact?.8:.4,radius*.88*Math.sin(a)));
        }
    }
    public void ghostTrail(Pos a,Pos b,boolean impact) {
        double dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z,len=Math.hypot(dx,dz);
        double lx=len<.001?1:-dz/len,lz=len<.001?0:dx/len;
        for(int i=0;i<=18;i++){
            double t=i/18.0, k=Math.sin(t*Math.PI*6)*.32;
            Pos q=a.add(dx*t+lx*k,dy*t+.22*Math.cos(t*Math.PI*6),dz*t+lz*k);
            point(Color.GHOST,q);
            if(impact && i%2==0) point(Color.WHITE,a.add(dx*t,dy*t,dz*t));
        }
    }
    public void ghostVortex(Pos center,double radius,double progress,boolean impact) {
        for(int i=0;i<40;i++){
            double t=i/39.0,a=t*4*Math.PI+progress*5;
            double r=radius*(1-t*.7);
            point(Color.GHOST,center.add(r*Math.cos(a),.15+t*1.8,r*Math.sin(a)));
            if(impact && i%3==0) point(Color.SMOKE,center.add(r*Math.cos(a),.3,r*Math.sin(a)));
        }
    }
    public void ghostFall(Pos center,double radius,double progress,boolean impact) {
        if(impact) { ghostRing(center,radius,true); return; }
        double h=.6+5*(1-progress);
        for(int i=0;i<9;i++){
            double a=i*2*Math.PI/9+progress*5;
            point(i%3==0?Color.WHITE:Color.GHOST,center.add(.5*Math.cos(a),h+i*.18,.5*Math.sin(a)));
        }
    }
    /** Centímetros enteros: una sola trama compacta y acotada por callback del servidor. */
    public String encode() {
        StringBuilder s = new StringBuilder("1");
        for(Point p:points) s.append(';').append(p.color.ordinal()).append(',').append(Math.round(p.x*100))
            .append(',').append(Math.round(p.y*100)).append(',').append(Math.round(p.z*100));
        return s.length()<=MAX_WIRE ? s.toString() : "1";
    }
}
