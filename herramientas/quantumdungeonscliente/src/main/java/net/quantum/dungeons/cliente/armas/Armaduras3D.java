package net.quantum.dungeons.cliente.armas;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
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
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Armaduras 3D de Quantum Dungeons. El servidor marca la pieza con custom_data {qdw:{m:conjunto,r:ranura,...}}.
 * Cada hueso armorX del modelo (plantilla de armadura de GeckoLib) se pega a la parte del cuerpo que le toca
 * del modelo del jugador, así sigue sus animaciones (también las de Better Combat) y se pueden mezclar piezas.
 */
public final class Armaduras3D {
    private Armaduras3D() {}
    static final String NS = Armas3D.NS;
    public static final List<String> RANURAS = List.of("casco", "pechera", "grebas", "botas");

    record Hueso(String nombre, String parte) {}
    static final class Pieza { final List<Hueso> huesos = new ArrayList<>(); float[] min, max; }
    static final class Conjunto { String id; final Map<String, Pieza> piezas = new HashMap<>(); final List<String> todos = new ArrayList<>(); }
    static final Map<String, Conjunto> META = new HashMap<>();
    static final Map<String, GeoObjectRenderer<AnimArma>> RENDER = new HashMap<>();
    static final Map<String, AnimArma> ANIM = new HashMap<>();

    public static void registrar() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return Identifier.of(NS, "armaduras3d"); }
            @Override public void reload(ResourceManager rm) { cargar(rm); }
        });
        ModelLoadingPlugin.register(ctx -> {
            List<Identifier> ids = new ArrayList<>();
            try (var in = Armaduras3D.class.getResourceAsStream("/assets/" + NS + "/qd_armaduras.json")) {
                if (in != null) for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet())
                    for (String r : e.getValue().getAsJsonObject().getAsJsonObject("piezas").keySet()) ids.add(icono(e.getKey(), r));
            } catch (Exception e) { Armas3D.LOG.warn("[Dungeons] qd_armaduras.json ilegible: {}", e.toString()); }
            ctx.addModels(ids);
        });
    }
    static Identifier icono(String m, String r) { return Identifier.of(NS, "item/armadura_" + m + "_" + r); }

    static void cargar(ResourceManager rm) {
        META.clear(); RENDER.clear(); ANIM.clear();
        try {
            var r = rm.getResource(Identifier.of(NS, "qd_armaduras.json"));
            if (r.isEmpty()) return;
            try (var rd = r.get().getReader()) {
                for (var e : JsonParser.parseReader(rd).getAsJsonObject().entrySet()) {
                    Conjunto c = new Conjunto(); c.id = e.getKey();
                    for (var p : e.getValue().getAsJsonObject().getAsJsonObject("piezas").entrySet()) {
                        JsonObject o = p.getValue().getAsJsonObject();
                        Pieza pz = new Pieza();
                        for (JsonElement h : o.getAsJsonArray("huesos")) {
                            JsonObject ho = h.getAsJsonObject();
                            Hueso hu = new Hueso(ho.get("hueso").getAsString(), ho.get("parte").getAsString());
                            pz.huesos.add(hu); c.todos.add(hu.nombre());
                        }
                        JsonArray k = o.getAsJsonArray("caja");
                        pz.min = Armas3D.f3(k.get(0).getAsJsonArray()); pz.max = Armas3D.f3(k.get(1).getAsJsonArray());
                        c.piezas.put(p.getKey(), pz);
                    }
                    META.put(c.id, c);
                }
            }
        } catch (Exception e) { Armas3D.LOG.warn("[Dungeons] no se pudieron cargar las armaduras 3D: {}", e.toString()); }
    }

    /** {conjunto, ranura} si la pieza es una armadura 3D de Quantum; null si no. */
    public static String[] marca(ItemStack s) {
        if (s == null || s.isEmpty() || META.isEmpty()) return null;
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null || !(c.contains("qdw") || c.contains("qdv"))) return null;
        NbtCompound n = c.copyNbt();
        NbtCompound q = n.contains("qdw") ? n.getCompound("qdw") : n.getCompound("qdv");
        String m = q.getString("m"), r = q.getString("r");
        Conjunto cj = META.get(m);
        return cj != null && cj.piezas.containsKey(r) ? new String[]{m, r} : null;
    }

    public static BakedModel modelo(ItemStack s) {
        String[] k = marca(s);
        if (k == null) return null;
        var mgr = MinecraftClient.getInstance().getBakedModelManager();
        BakedModel b = mgr.getModel(icono(k[0], k[1]));
        return b == null || b == mgr.getMissingModel() ? null : b;
    }

    static Identifier textura(String m) { return Identifier.of(NS, "textures/armor/" + m + ".png"); }

    static GeoObjectRenderer<AnimArma> renderer(String m) {
        return RENDER.computeIfAbsent(m, id -> new GeoObjectRenderer<>(new GeoModel<AnimArma>() {
            @Override public Identifier getModelResource(AnimArma a) { return Identifier.of(NS, "geo/armor/" + id + ".geo.json"); }
            @Override public Identifier getTextureResource(AnimArma a) { return textura(id); }
            @Override public Identifier getAnimationResource(AnimArma a) { return null; }
        }));
    }
    static BakedGeoModel horneado(String m) {
        return renderer(m).getGeoModel().getBakedModel(Identifier.of(NS, "geo/armor/" + m + ".geo.json"));
    }

    /** Dibuja los huesos de una pieza. "parte" da la parte del cuerpo para cada hueso (null = en reposo, para iconos). */
    static void dibujarPieza(String m, String ranura, MatrixStack ms, VertexConsumerProvider vcp, RenderLayer capa, int luz, int overlay,
                             java.util.function.Function<String, ModelPart> parte, String soloParte) {
        Conjunto c = META.get(m);
        Pieza pz = c == null ? null : c.piezas.get(ranura);
        if (pz == null) return;
        BakedGeoModel bm = horneado(m);
        GeoObjectRenderer<AnimArma> r = renderer(m);
        AnimArma a = ANIM.computeIfAbsent(m, x -> new AnimArma(x, List.of()));
        VertexConsumer vc = vcp.getBuffer(capa);
        float delta = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
        for (Hueso h : pz.huesos) {
            if (soloParte != null && !soloParte.equals(h.parte())) continue;
            Optional<GeoBone> ob = bm.getBone(h.nombre());
            if (ob.isEmpty()) continue;
            // cada raíz se dibuja sola: las demás (de otras piezas o partes) quedan ocultas aunque cuelguen de ella
            for (String o : c.todos) bm.getBone(o).ifPresent(b -> b.setHidden(true));
            GeoBone b = ob.get();
            b.setHidden(false);
            ms.push();
            if (parte != null) {
                ModelPart mp = parte.apply(h.parte());
                if (mp == null || !mp.visible) { ms.pop(); continue; }
                mp.rotate(ms);
                float[] rp = reposo(h.parte());
                ms.translate(-rp[0] / 16f, -rp[1] / 16f, -rp[2] / 16f);
                // espacio del modelo de Minecraft (y hacia abajo, x invertida) → espacio de Blockbench (y hacia arriba, pies en 0)
                ms.translate(0, 1.5f, 0);
                ms.scale(-1, -1, 1);
            }
            r.renderRecursively(ms, a, b, capa, vcp, vc, false, delta, luz, overlay, 0xFFFFFFFF);
            ms.pop();
        }
        for (String o : c.todos) bm.getBone(o).ifPresent(b -> b.setHidden(false));
    }

    /** Pivote en reposo de cada parte del modelo bípedo de Minecraft (en píxeles). */
    static float[] reposo(String parte) {
        return switch (parte) {
            case "rarm" -> new float[]{-5, 2, 0};
            case "larm" -> new float[]{5, 2, 0};
            case "rleg" -> new float[]{-1.9f, 12, 0};
            case "lleg" -> new float[]{1.9f, 12, 0};
            default -> new float[]{0, 0, 0};
        };
    }
    static ModelPart parteDe(BipedEntityModel<?> m, String p) {
        return switch (p) {
            case "head" -> m.head; case "body" -> m.body; case "rarm" -> m.rightArm; case "larm" -> m.leftArm;
            case "rleg" -> m.rightLeg; case "lleg" -> m.leftLeg; default -> null;
        };
    }
    static String ranura(EquipmentSlot s) {
        return switch (s) { case HEAD -> "casco"; case CHEST -> "pechera"; case LEGS -> "grebas"; case FEET -> "botas"; default -> null; };
    }

    /** Armadura puesta (ArmorFeatureRenderer#renderArmor). true si era nuestra y ya está dibujada. */
    public static boolean dibujarPuesta(MatrixStack ms, VertexConsumerProvider vcp, LivingEntity e, EquipmentSlot slot, int luz, BipedEntityModel<?> cuerpo) {
        String rn = ranura(slot);
        if (rn == null || cuerpo == null) return false;
        String[] k = marca(e.getEquippedStack(slot));
        if (k == null || !k[1].equals(rn)) return false;
        try {
            dibujarPieza(k[0], rn, ms, vcp, RenderLayer.getArmorCutoutNoCull(textura(k[0])), luz,
                net.minecraft.client.render.OverlayTexture.DEFAULT_UV, p -> parteDe(cuerpo, p), null);
            return true;
        } catch (RuntimeException ex) {
            Armas3D.LOG.warn("[Dungeons] fallo al dibujar la armadura {}: {}", k[0], ex.toString());
            return true; // no se cae a la cota de malla vanilla: mejor nada que un sustituto
        }
    }

    /** Brazo en primera persona: la manga de la pechera 3D. */
    public static void dibujarBrazo(MatrixStack ms, VertexConsumerProvider vcp, int luz, LivingEntity e, ModelPart brazo, boolean derecho) {
        String[] k = marca(e.getEquippedStack(EquipmentSlot.CHEST));
        if (k == null || !"pechera".equals(k[1])) return;
        try {
            String p = derecho ? "rarm" : "larm";
            dibujarPieza(k[0], "pechera", ms, vcp, RenderLayer.getArmorCutoutNoCull(textura(k[0])), luz,
                net.minecraft.client.render.OverlayTexture.DEFAULT_UV, x -> x.equals(p) ? brazo : null, p);
        } catch (RuntimeException ex) { Armas3D.LOG.warn("[Dungeons] fallo al dibujar el brazo {}: {}", k[0], ex.toString()); }
    }

    /** Icono de la pieza (inventario, mano, suelo, marco). */
    public static boolean dibujarIcono(ItemStack s, ModelTransformationMode modo, MatrixStack ms, VertexConsumerProvider vcp, int luz, int overlay) {
        String[] k = marca(s);
        if (k == null) return false;
        Pieza pz = META.get(k[0]).piezas.get(k[1]);
        try {
            String clave = switch (modo) {
                case GUI -> "gui"; case GROUND -> "suelo"; case FIXED -> "fijo";
                case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> "primera";
                case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> "tercera";
                default -> "ninguno";
            };
            JsonObject v = Armas3D.VISTA.has("armadura") && Armas3D.VISTA.getAsJsonObject("armadura").has(clave)
                ? Armas3D.VISTA.getAsJsonObject("armadura").getAsJsonObject(clave) : new JsonObject();
            float tam = Armas3D.num(v, "tam", switch (clave) { case "gui" -> 0.95f; case "fijo" -> 0.8f; default -> 0.5f; });
            float[] anc = Armas3D.arr(v, "ancla", new float[]{0.5f, 0.5f, 0.5f});
            float[] rot = Armas3D.arr(v, "rot", new float[]{15, 205, 0});
            float largo = Math.max(pz.max[0] - pz.min[0], Math.max(pz.max[1] - pz.min[1], pz.max[2] - pz.min[2])) / 16f;
            float esc = largo <= 0 ? 1 : tam / largo;
            ms.push();
            ms.translate(anc[0], anc[1], anc[2]);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rot[0]));
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rot[1]));
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot[2]));
            ms.scale(esc, esc, esc);
            ms.translate(-(pz.min[0] + pz.max[0]) / 32f, -(pz.min[1] + pz.max[1]) / 32f, -(pz.min[2] + pz.max[2]) / 32f);
            dibujarPieza(k[0], k[1], ms, vcp, RenderLayer.getEntityCutoutNoCull(textura(k[0])), luz, overlay, null, null);
            ms.pop();
            return true;
        } catch (RuntimeException ex) {
            Armas3D.LOG.warn("[Dungeons] fallo al dibujar el icono {}: {}", k[0], ex.toString());
            return false;
        }
    }
}
