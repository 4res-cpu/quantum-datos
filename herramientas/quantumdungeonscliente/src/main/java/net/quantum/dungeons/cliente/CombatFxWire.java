package net.quantum.dungeons.cliente;

import java.util.ArrayList;
import java.util.List;

/** Decodificador puro para el protocolo visual v1. No mantiene estado. */
public final class CombatFxWire {
    private CombatFxWire() {}
    public record Point(int type,double x,double y,double z) {}
    public static List<Point> decode(String data,String dimension,double px,double py,double pz) {
        if(data==null || dimension==null || data.length()>8192 ||
            !Double.isFinite(px) || !Double.isFinite(py) || !Double.isFinite(pz)) return List.of();
        int sep=data.indexOf('|');
        if(sep<1 || !dimension.equals(data.substring(0,sep))) return List.of();
        String[] rows=data.substring(sep+1).split(";",162);
        if(rows.length>161 || !rows[0].equals("1")) return List.of();
        List<Point> points=new ArrayList<>();
        for(int i=1;i<rows.length;i++) {
            try {
                String[] f=rows[i].split(",",5);
                if(f.length!=4) continue;
                int type=Integer.parseInt(f[0]);
                if(type<0 || type>=7) continue;
                double x=Long.parseLong(f[1])/100.0,y=Long.parseLong(f[2])/100.0,z=Long.parseLong(f[3])/100.0;
                if(Math.abs(x)>30_000_000 || Math.abs(z)>30_000_000 || y< -2048 || y>2048) continue;
                double dx=x-px,dy=y-py,dz=z-pz;
                if(dx*dx+dy*dy+dz*dz>64*64) continue;
                points.add(new Point(type,x,y,z));
            } catch(NumberFormatException ignored) { /* trama incompleta: descartar el punto */ }
        }
        return List.copyOf(points);
    }
}
