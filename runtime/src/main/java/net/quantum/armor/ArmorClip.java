package net.quantum.armor;

import com.google.gson.*;
import java.util.*;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/** Numeric Blockbench keyframes (linear, step and Catmull-Rom). Values are
 * evaluated on the original exported clip, without mutating the baked model
 * between wearers. Arbitrary Molang is not evaluated here. */
public final class ArmorClip {
    record Key(double t,float[] pre,float[] post,String mode){}
    record Channel(String kind,List<Key> keys){}
    record Track(String bone,List<Channel> channels){}
    final double length;
    final List<Track> tracks;
    ArmorClip(double length,List<Track> tracks){this.length=length;this.tracks=tracks;}
    static float[] vec(JsonElement e){
        JsonArray a=e.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("Bad animation vector");
        float[] v=new float[3];
        for(int i=0;i<3;i++){
            if(!a.get(i).isJsonPrimitive()||!a.get(i).getAsJsonPrimitive().isNumber())throw new IllegalArgumentException("Molang clips require a different animation evaluator");
            v[i]=a.get(i).getAsFloat();if(!Float.isFinite(v[i]))throw new IllegalArgumentException("Bad animation value");
        }
        return v;
    }
    static ArmorClip read(JsonObject root,String name){
        JsonObject a=root.getAsJsonObject("animations").getAsJsonObject(name);
        if(a==null)throw new IllegalArgumentException("Clip unavailable: "+name);
        double duration=a.get("animation_length").getAsDouble();
        if(!Double.isFinite(duration)||duration<=0||duration>60)throw new IllegalArgumentException("Invalid clip length");
        List<Track> tracks=new ArrayList<>();
        for(var e:a.getAsJsonObject("bones").entrySet()){
            List<Channel> channels=new ArrayList<>();
            for(var property:e.getValue().getAsJsonObject().entrySet()){
                String kind=property.getKey();if(!Set.of("rotation","position","scale").contains(kind))continue;
                List<Key> keys=new ArrayList<>();
                for(var frame:property.getValue().getAsJsonObject().entrySet()){
                    double t=Double.parseDouble(frame.getKey());
                    if(!Double.isFinite(t)||t<0||t>duration+.01)throw new IllegalArgumentException("Invalid key time");
                    JsonElement val=frame.getValue();float[] pre,post;String mode="linear";
                    if(val.isJsonArray()){pre=post=vec(val);}
                    else{
                        JsonObject v=val.getAsJsonObject();
                        if(v.has("vector"))pre=post=vec(v.get("vector"));
                        else {pre=vec(v.has("pre")?v.get("pre"):v.get("post"));post=vec(v.has("post")?v.get("post"):v.get("pre"));}
                        if(v.has("lerp_mode"))mode=v.get("lerp_mode").getAsString();
                    }
                    keys.add(new Key(t,pre,post,mode));
                }
                keys.sort(Comparator.comparingDouble(Key::t));if(!keys.isEmpty())channels.add(new Channel(kind,List.copyOf(keys)));
            }
            if(!channels.isEmpty())tracks.add(new Track(e.getKey(),List.copyOf(channels)));
        }
        return new ArmorClip(duration,List.copyOf(tracks));
    }
    static float[] at(List<Key> ks,double t){
        if(t<=ks.getFirst().t())return ks.getFirst().post();
        if(t>=ks.getLast().t())return ks.getLast().post();
        for(int i=1;i<ks.size();i++){
            Key a=ks.get(i-1),b=ks.get(i);
            if(t==b.t())return b.post();
            if(t>b.t())continue;
            if(a.mode().equals("step")||b.t()==a.t())return a.post();
            double u=(t-a.t())/(b.t()-a.t());float[] out=new float[3];
            for(int k=0;k<3;k++){
                float p=a.post()[k],q=b.pre()[k];
                if(b.mode().equals("catmullrom")||a.mode().equals("catmullrom")){
                    float p0=i>1?ks.get(i-2).post()[k]:p,p3=i+1<ks.size()?ks.get(i+1).pre()[k]:q;
                    out[k]=(float)(.5*((2*p)+(-p0+q)*u+(2*p0-5*p+4*q-p3)*u*u+(-p0+3*p-3*q+p3)*u*u*u));
                }else out[k]=(float)(p+(q-p)*u);
            }
            return out;
        }
        return ks.getLast().post();
    }
    record Saved(GeoBone b,float rx,float ry,float rz,float px,float py,float pz,float sx,float sy,float sz){
        Saved(GeoBone b){this(b,b.getRotX(),b.getRotY(),b.getRotZ(),b.getPosX(),b.getPosY(),b.getPosZ(),b.getScaleX(),b.getScaleY(),b.getScaleZ());}
        void restore(){b.setRotX(rx);b.setRotY(ry);b.setRotZ(rz);b.setPosX(px);b.setPosY(py);b.setPosZ(pz);b.setScaleX(sx);b.setScaleY(sy);b.setScaleZ(sz);}
    }
    List<Saved> apply(BakedGeoModel model,double progress){
        double time=Math.max(0,Math.min(1,progress))*length;List<Saved> saved=new ArrayList<>();
        try{
            for(Track track:tracks){
                GeoBone b=model.getBone(track.bone()).orElseThrow(()->new IllegalArgumentException("Missing clip bone "+track.bone()));
                Saved s=new Saved(b);saved.add(s);
                for(Channel c:track.channels()){
                    float[] v=at(c.keys(),time);
                    switch(c.kind()){
                        // Same axis convention as GeckoLib 4's BakedAnimationsAdapter.
                        case "rotation"->{b.setRotX(s.rx()+(float)Math.toRadians(-v[0]));b.setRotY(s.ry()+(float)Math.toRadians(-v[1]));b.setRotZ(s.rz()+(float)Math.toRadians(v[2]));}
                        case "position"->{b.setPosX(s.px()+v[0]);b.setPosY(s.py()+v[1]);b.setPosZ(s.pz()+v[2]);}
                        case "scale"->{b.setScaleX(v[0]);b.setScaleY(v[1]);b.setScaleZ(v[2]);}
                    }
                }
            }
            return saved;
        }catch(RuntimeException ex){saved.forEach(Saved::restore);throw ex;}
    }
}
