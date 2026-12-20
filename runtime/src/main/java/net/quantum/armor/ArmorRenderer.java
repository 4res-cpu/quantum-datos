package net.quantum.armor;

import com.google.gson.*;
import java.util.*;
import java.util.function.Function;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.*;
import net.fabricmc.fabric.api.resource.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.resource.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Separate 3D clothing renderer inspired by Quantum's proven Dungeons renderer.
 * Only stacks with custom_data qa:{m:catalog_id,r:slot} are intercepted.
 * Resource profiles are data driven and can reload without rebuilding this mod.
 */
public final class ArmorRenderer implements ClientModInitializer {
    static final Logger LOG=LoggerFactory.getLogger("QuantumArmor");
    static final String NS="quantum_armor";
    static final Identifier STUB=Identifier.of(NS,"item/armor_stub");
    static final Set<String> SLOTS=Set.of("helmet","chestplate","leggings","boots");
    static final Set<String> PARTS=Set.of("head","body","right_arm","left_arm","right_leg","left_leg");
    record Bone(String name,String part) {}
    record Piece(List<Bone> bones,float[] min,float[] max) {}
    record Profile(String id,Map<String,Piece> pieces,Set<String> roots,boolean glow,ArmorClip clip) {}
    record Mark(Profile profile,String slot) {}
    static final Map<String,Profile> PROFILES=new HashMap<>();
    static final Map<String,GeoObjectRenderer<ArmorAnimatable>> RENDER=new HashMap<>();
    static final Map<String,ArmorAnimatable> STATES=new HashMap<>();

    @Override public void onInitializeClient(){
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener(){
            @Override public Identifier getFabricId(){return Identifier.of(NS,"armor_profiles");}
            @Override public void reload(ResourceManager manager){load(manager);}
        });
        ModelLoadingPlugin.register(ctx->ctx.addModels(List.of(STUB)));
    }
    static float[] vec(JsonArray a){
        if(a.size()!=3)throw new IllegalArgumentException("Expected vector length 3");
        float[] f={a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()};
        for(float x:f)if(!Float.isFinite(x))throw new IllegalArgumentException("Non-finite vector");
        return f;
    }
    static void load(ResourceManager rm){
        PROFILES.clear();RENDER.clear();STATES.clear();
        for(var e:rm.findResources("armor_profiles",id->id.getNamespace().equals(NS)&&id.getPath().endsWith(".json")).entrySet()){
            try(var reader=e.getValue().getReader()){
                JsonObject j=JsonParser.parseReader(reader).getAsJsonObject();
                if(j.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unsupported schema");
                String id=j.get("id").getAsString();
                if(!id.matches("[a-z0-9_]{1,64}")||!e.getKey().getPath().equals("armor_profiles/"+id+".json"))throw new IllegalArgumentException("ID mismatch");
                if(rm.getResource(Identifier.of(NS,"geo/armor/"+id+".geo.json")).isEmpty()||
                    rm.getResource(Identifier.of(NS,"textures/armor/"+id+".png")).isEmpty())throw new IllegalArgumentException("Missing geometry or texture");
                Map<String,Piece> pieces=new HashMap<>();Set<String> roots=new HashSet<>();
                for(var entry:j.getAsJsonObject("pieces").entrySet()){
                    String slot=entry.getKey();if(!SLOTS.contains(slot))throw new IllegalArgumentException("Invalid slot");
                    JsonObject p=entry.getValue().getAsJsonObject();List<Bone> bones=new ArrayList<>();
                    for(JsonElement h:p.getAsJsonArray("bones")){
                        JsonObject b=h.getAsJsonObject();String name=b.get("bone").getAsString(),part=b.get("part").getAsString();
                        if(!PARTS.contains(part)||!roots.add(name))throw new IllegalArgumentException("Invalid/duplicate bone");
                        bones.add(new Bone(name,part));
                    }
                    if(bones.isEmpty())throw new IllegalArgumentException("Empty slot");
                    JsonArray bounds=p.getAsJsonArray("bounds");float[] min=vec(bounds.get(0).getAsJsonArray()),max=vec(bounds.get(1).getAsJsonArray());
                    for(int i=0;i<3;i++)if(min[i]>max[i])throw new IllegalArgumentException("Invalid bounds");
                    pieces.put(slot,new Piece(List.copyOf(bones),min,max));
                }
                if(!pieces.keySet().equals(SLOTS))throw new IllegalArgumentException("Missing slot");
                boolean glow=j.has("emissive")&&j.get("emissive").getAsBoolean()&&rm.getResource(Identifier.of(NS,"textures/armor/"+id+"_glowmask.png")).isPresent();
                ArmorClip clip=null;
                if(j.has("clips")&&!j.getAsJsonArray("clips").isEmpty()){
                    try(var ar=rm.getResource(Identifier.of(NS,"animations/armor/"+id+".animation.json")).orElseThrow().getReader()){
                        String name=j.getAsJsonArray("clips").get(0).getAsJsonObject().get("name").getAsString();
                        clip=ArmorClip.read(JsonParser.parseReader(ar).getAsJsonObject(),name);
                    }catch(Exception ex){LOG.warn("Armor {} has no usable numeric clip",id,ex);}
                }
                PROFILES.put(id,new Profile(id,Map.copyOf(pieces),Set.copyOf(roots),glow,clip));
            }catch(Exception ex){LOG.warn("Rejected armor profile {}",e.getKey(),ex);}
        }
        LOG.info("Loaded {} Quantum Armor profiles",PROFILES.size());
    }
    static Mark mark(ItemStack stack){
        if(stack==null||stack.isEmpty())return null;NbtComponent data=stack.get(DataComponentTypes.CUSTOM_DATA);
        if(data==null||!data.contains("qa"))return null;
        NbtCompound n=data.copyNbt().getCompound("qa");Profile p=PROFILES.get(n.getString("m"));String slot=n.getString("r");
        return p!=null&&p.pieces().containsKey(slot)?new Mark(p,slot):null;
    }
    public static BakedModel model(ItemStack stack){
        if(mark(stack)==null)return null;
        var manager=MinecraftClient.getInstance().getBakedModelManager();
        BakedModel m=((FabricBakedModelManager)manager).getModel(STUB);
        return m==null||m==manager.getMissingModel()?null:m;
    }
    static Identifier texture(Profile p,boolean glow){return Identifier.of(NS,"textures/armor/"+p.id()+(glow?"_glowmask":"")+".png");}
    static GeoObjectRenderer<ArmorAnimatable> renderer(Profile p){
        return RENDER.computeIfAbsent(p.id(),id->new GeoObjectRenderer<>(new GeoModel<ArmorAnimatable>(){
            @Override public Identifier getModelResource(ArmorAnimatable a){return Identifier.of(NS,"geo/armor/"+id+".geo.json");}
            @Override public Identifier getTextureResource(ArmorAnimatable a){return texture(p,false);}
            @Override public Identifier getAnimationResource(ArmorAnimatable a){return Identifier.of(NS,"animations/armor/"+id+".animation.json");}
        }));
    }
    static final class ArmorAnimatable implements GeoAnimatable {
        private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar reg){}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
        @Override public double getTick(Object o){return System.nanoTime()/50_000_000.0;}
    }
    static float[] rest(String p){return switch(p){case "right_arm"->new float[]{-5,2,0};case "left_arm"->new float[]{5,2,0};case "right_leg"->new float[]{-1.9f,12,0};case "left_leg"->new float[]{1.9f,12,0};default->new float[]{0,0,0};};}
    static ModelPart part(BipedEntityModel<?> m,String p){return switch(p){case "head"->m.head;case "body"->m.body;case "right_arm"->m.rightArm;case "left_arm"->m.leftArm;case "right_leg"->m.rightLeg;case "left_leg"->m.leftLeg;default->null;};}
    static String slot(EquipmentSlot slot){return switch(slot){case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";case FEET->"boots";default->"";};}
    static void renderPiece(Mark m,MatrixStack ms,VertexConsumerProvider buffers,int light,int overlay,Function<String,ModelPart> parts,String only,boolean worn,double progress){
        Profile p=m.profile();Piece piece=p.pieces().get(m.slot());GeoObjectRenderer<ArmorAnimatable> renderer=renderer(p);
        BakedGeoModel model=renderer.getGeoModel().getBakedModel(Identifier.of(NS,"geo/armor/"+p.id()+".geo.json"));
        ArmorAnimatable a=STATES.computeIfAbsent(p.id(),id->new ArmorAnimatable());
        float delta=MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
        for(Bone bone:piece.bones())if(model.getBone(bone.name()).isEmpty())throw new IllegalArgumentException("Missing armor bone "+bone.name());
        List<ArmorClip.Saved> pose=p.clip()==null?List.of():p.clip().apply(model,progress);
        try {
            for(Bone bone:piece.bones()){
                if(only!=null&&!only.equals(bone.part()))continue;
                GeoBone b=model.getBone(bone.name()).orElseThrow();
                for(String root:p.roots())model.getBone(root).ifPresent(x->x.setHidden(true));
                b.setHidden(false);ms.push();
                try{
                    if(parts!=null){
                        ModelPart mp=parts.apply(bone.part());if(mp==null||!mp.visible)continue;
                        mp.rotate(ms);float[] rp=rest(bone.part());
                        ms.translate(-rp[0]/16f,-rp[1]/16f,-rp[2]/16f);ms.translate(0,1.5f,0);ms.scale(-1,-1,1);
                    }
                    RenderLayer layer=worn?RenderLayer.getArmorCutoutNoCull(texture(p,false)):RenderLayer.getEntityCutoutNoCull(texture(p,false));
                    renderer.renderRecursively(ms,a,b,layer,buffers,buffers.getBuffer(layer),false,delta,light,overlay,0xFFFFFFFF);
                    if(p.glow()){
                        RenderLayer glow=RenderLayer.getEyes(texture(p,true));
                        renderer.renderRecursively(ms,a,b,glow,buffers,buffers.getBuffer(glow),false,delta,0xF000F0,overlay,0xFFFFFFFF);
                    }
                } finally{ms.pop();}
            }
        }finally{pose.forEach(ArmorClip.Saved::restore);for(String root:p.roots())model.getBone(root).ifPresent(x->x.setHidden(false));}
    }
    static double progress(LivingEntity entity,Profile profile){
        if(profile.clip()==null)return 0;
        ItemStack chest=entity.getEquippedStack(EquipmentSlot.CHEST);
        NbtComponent data=chest.get(DataComponentTypes.CUSTOM_DATA);
        if(data==null||!data.contains("qa"))return 0;
        NbtCompound armor=data.copyNbt().getCompound("qa");
        if(!armor.getString("m").equals(profile.id())||!armor.getString("r").equals("chestplate"))return 0;
        boolean target=armor.getBoolean("a");
        double from=armor.contains("from")?armor.getDouble("from"):(target?1:0);
        double elapsed=armor.contains("t")?entity.getWorld().getTime()-armor.getLong("t"):0;
        int duration=armor.getInt("d");
        if(duration<1||duration>1200)return 0;
        // Use the world clock shared by server and clients. Partial ticks finish smooth interpolation.
        elapsed+=MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
        return GestureToggle.progress(from,target,elapsed,duration);
    }
    public static boolean worn(MatrixStack ms,VertexConsumerProvider buffers,LivingEntity e,EquipmentSlot slot,int light,BipedEntityModel<?> body){
        Mark m=mark(e.getEquippedStack(slot));if(m==null||!m.slot().equals(slot(slot)))return false;
        try{renderPiece(m,ms,buffers,light,OverlayTexture.DEFAULT_UV,p->part(body,p),null,true,progress(e,m.profile()));return true;}
        catch(RuntimeException ex){LOG.warn("Unable to render armor {}",m.profile().id(),ex);return false;}
    }
    public static void arm(MatrixStack ms,VertexConsumerProvider buffers,int light,LivingEntity e,ModelPart arm,boolean right){
        Mark m=mark(e.getEquippedStack(EquipmentSlot.CHEST));if(m==null||!m.slot().equals("chestplate"))return;
        String p=right?"right_arm":"left_arm";
        try{renderPiece(m,ms,buffers,light,OverlayTexture.DEFAULT_UV,k->k.equals(p)?arm:null,p,true,progress(e,m.profile()));}
        catch(RuntimeException ex){LOG.warn("Unable to render armor sleeve {}",m.profile().id(),ex);}
    }
    public static boolean icon(ItemStack stack,ModelTransformationMode mode,MatrixStack ms,VertexConsumerProvider buffers,int light,int overlay){
        Mark m=mark(stack);if(m==null)return false;
        { Piece p=m.profile().pieces().get(m.slot());float[] lo=p.min(),hi=p.max();
            float max=Math.max(hi[0]-lo[0],Math.max(hi[1]-lo[1],hi[2]-lo[2]));
            if(max<=0)return false;float scale=(mode==ModelTransformationMode.GUI?0.8f:0.45f)*16/max;
            ms.push();try{
                ms.translate(.5,.5,.5);ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15));ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(205));ms.scale(scale,scale,scale);
                ms.translate(-(lo[0]+hi[0])/32f,-(lo[1]+hi[1])/32f,-(lo[2]+hi[2])/32f);
                renderPiece(m,ms,buffers,light,overlay,null,null,false,0);return true;
            }catch(RuntimeException ex){LOG.warn("Unable to render armor icon {}",m.profile().id(),ex);return false;}finally{ms.pop();}
        }
    }
}
