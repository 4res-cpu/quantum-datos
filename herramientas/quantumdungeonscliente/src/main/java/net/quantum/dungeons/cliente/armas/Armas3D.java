package net.quantum.dungeons.cliente.armas;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Armas, orbe y cofre en 3D. El servidor marca el objeto con custom_data {qdw:{m:modelo,u:uid}};
 * aquí se elige el modelo (GeckoLib para los free de Blockbench, modelo Java para los java_block)
 * y se reproducen solo los clips que trae cada archivo.
 */
public final class Armas3D {
    private Armas3D() {}
    static final Logger LOG = LoggerFactory.getLogger("QuantumDungeons");
    public static final String NS = "quantumdungeons";

    /** Datos que escribe el conversor (modelos/convertir.py). */
    static final class Meta {
        String id; boolean geo; List<String> clips = List.of(); float[] min, max, agarre; boolean brillo;
    }
    static final Map<String, Meta> META = new HashMap<>();
    /** Ajustes de vista por modo (qd_vista.json): se recargan con F3+T para afinar sin recompilar. */
    static JsonObject VISTA = new JsonObject();
    static final Map<String, GeoObjectRenderer<AnimArma>> RENDER = new HashMap<>();
    static final Map<String, AnimArma> ANIM = new HashMap<>();
    static final Map<ItemStack, String[]> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    // ------------------------------------------------------------------ red: el servidor pide un clip (habilidad, cofre que se abre...)
    public record Anim(String datos) implements CustomPayload {
        public static final Id<Anim> ID = new Id<>(Identifier.of(NS, "arma_anim"));
        public static final PacketCodec<RegistryByteBuf, Anim> CODEC = PacketCodecs.STRING.xmap(Anim::new, Anim::datos).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void registrar() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return Identifier.of(NS, "armas3d"); }
            @Override public void reload(ResourceManager rm) { cargar(rm); }
        });
        ModelLoadingPlugin.register(ctx -> {
            List<Identifier> ids = new ArrayList<>();
            for (String m : modelosDeclarados()) ids.add(Identifier.of(NS, "item/" + m));
            ctx.addModels(ids);
        });
        try {
            PayloadTypeRegistry.playS2C().register(Anim.ID, Anim.CODEC);
            ClientPlayNetworking.registerGlobalReceiver(Anim.ID, (p, ctx) -> {
                String d = p.datos();
                if (d == null || d.length() > 96) return;
                int i = d.indexOf('|');
                if (i < 1) return;
                String uid = d.substring(0, i), clip = d.substring(i + 1);
                ctx.client().execute(() -> { AnimArma a = ANIM.get(uid); if (a != null) a.disparar(clip); });
            });
        } catch (RuntimeException | LinkageError e) { LOG.warn("[Dungeons] canal de animaciones de armas no disponible: {}", e.toString()); }
        ClientTickEvents.END_CLIENT_TICK.register(Armas3D::tick);
    }

    /** Lista fija de modelos que vienen en el jar (la lee el cargador de modelos antes de los recursos). */
    static List<String> modelosDeclarados() {
        try (var in = Armas3D.class.getResourceAsStream("/assets/" + NS + "/qd_modelos.json")) {
            if (in == null) return List.of();
            return new ArrayList<>(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().keySet());
        } catch (Exception e) { LOG.warn("[Dungeons] qd_modelos.json ilegible: {}", e.toString()); return List.of(); }
    }

    static void cargar(ResourceManager rm) {
        META.clear(); RENDER.clear(); ANIM.clear(); CACHE.clear();
        try {
            var r = rm.getResource(Identifier.of(NS, "qd_modelos.json"));
            if (r.isPresent()) try (var rd = r.get().getReader()) {
                JsonObject o = JsonParser.parseReader(rd).getAsJsonObject();
                for (var e : o.entrySet()) {
                    JsonObject j = e.getValue().getAsJsonObject();
                    Meta m = new Meta(); m.id = e.getKey(); m.geo = "geo".equals(j.get("formato").getAsString());
                    List<String> c = new ArrayList<>(); for (JsonElement x : j.getAsJsonArray("clips")) c.add(x.getAsString()); m.clips = List.copyOf(c);
                    if (j.has("caja")) { JsonArray k = j.getAsJsonArray("caja"); m.min = f3(k.get(0).getAsJsonArray()); m.max = f3(k.get(1).getAsJsonArray()); }
                    if (j.has("agarre")) m.agarre = f3(j.getAsJsonArray("agarre"));
                    m.brillo = j.has("brillo") && j.get("brillo").getAsBoolean();
                    META.put(m.id, m);
                }
            }
            var v = rm.getResource(Identifier.of(NS, "qd_vista.json"));
            if (v.isPresent()) try (var rd = v.get().getReader()) { VISTA = JsonParser.parseReader(rd).getAsJsonObject(); }
        } catch (Exception e) { LOG.warn("[Dungeons] no se pudieron cargar los modelos 3D: {}", e.toString()); }
    }
    static float[] f3(JsonArray a) { return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()}; }

    // ------------------------------------------------------------------ identificación del objeto
    /** {modelo, uid} si el objeto es un arma 3D de Quantum; null si no. */
    public static String[] marca(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null || !(c.contains("qdw") || c.contains("qdv"))) return null;
        String[] hit = CACHE.get(s);
        if (hit != null) return hit.length == 0 ? null : hit;
        // qdw: arma física del jugador; qdv: solo vista (iconos de menú, cofre final, orbe colocado)
        NbtCompound q = c.contains("qdw") ? c.copyNbt().getCompound("qdw") : c.copyNbt().getCompound("qdv");
        String m = q.getString("m"), u = q.getString("u");
        hit = META.containsKey(m) ? new String[]{m, u.isEmpty() ? "modelo:" + m : u} : new String[0];
        CACHE.put(s, hit);
        return hit.length == 0 ? null : hit;
    }

    /** Modelo horneado que sustituye al vanilla (ItemRenderer#getModel). */
    public static BakedModel modelo(ItemStack s) {
        String[] k = marca(s);
        if (k == null) return null;
        BakedModel b = MinecraftClient.getInstance().getBakedModelManager().getModel(Identifier.of(NS, "item/" + k[0]));
        return b == null || b == MinecraftClient.getInstance().getBakedModelManager().getMissingModel() ? null : b;
    }

    static AnimArma anim(String modelo, String uid) {
        Meta m = META.get(modelo);
        return ANIM.computeIfAbsent(uid, u -> new AnimArma(modelo, m == null ? List.of() : m.clips));
    }

    static GeoObjectRenderer<AnimArma> renderer(Meta m) {
        return RENDER.computeIfAbsent(m.id, id -> {
            GeoModel<AnimArma> gm = new GeoModel<>() {
                @Override public Identifier getModelResource(AnimArma a) { return Identifier.of(NS, "geo/item/" + id + ".geo.json"); }
                @Override public Identifier getTextureResource(AnimArma a) { return Identifier.of(NS, "textures/item/" + id + ".png"); }
                @Override public Identifier getAnimationResource(AnimArma a) { return Identifier.of(NS, "animations/item/" + id + ".animation.json"); }
                @Override public void setCustomAnimations(AnimArma a, long instanceId, software.bernie.geckolib.animation.AnimationState<AnimArma> st) {
                    // fuera de primera persona el hueso "rig" (movimiento de cámara/brazo) se queda en reposo
                    if (!PRIMERA.get()) getBone("rig").ifPresent(b -> {
                        var i = b.getInitialSnapshot();
                        b.setRotX(i.getRotX()); b.setRotY(i.getRotY()); b.setRotZ(i.getRotZ());
                        b.setPosX(i.getOffsetX()); b.setPosY(i.getOffsetY()); b.setPosZ(i.getOffsetZ());
                    });
                }
            };
            GeoObjectRenderer<AnimArma> r = new GeoObjectRenderer<>(gm);
            if (m.brillo) r.addRenderLayer(new AutoGlowingGeoLayer<>(r));
            return r;
        });
    }
    static final ThreadLocal<Boolean> PRIMERA = ThreadLocal.withInitial(() -> false);

    /** Dibuja el objeto 3D (BuiltinModelItemRenderer#render). Devuelve false si no es nuestro. */
    public static boolean dibujar(ItemStack s, ModelTransformationMode modo, MatrixStack ms, VertexConsumerProvider vc, int luz, int overlay) {
        String[] k = marca(s);
        if (k == null) return false;
        Meta m = META.get(k[0]);
        if (m == null || !m.geo || m.min == null) return false;
        try {
            AnimArma a = anim(k[0], k[1]);
            boolean primera = modo == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND || modo == ModelTransformationMode.FIRST_PERSON_LEFT_HAND;
            PRIMERA.set(primera);
            ms.push();
            aplicarVista(ms, m, modo);
            renderer(m).render(ms, a, vc, null, null, luz, MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true));
            ms.pop();
            return true;
        } catch (RuntimeException e) {
            LOG.warn("[Dungeons] fallo al dibujar {}: {}", k[0], e.toString());
            return false;
        } finally { PRIMERA.set(false); }
    }

    /**
     * Coloca el modelo dentro del cubo del objeto (0..1). Base: el lado más largo mide "tam" bloques
     * y el punto de agarre del archivo queda en "ancla". Todo sale de qd_vista.json (por modo y por modelo).
     */
    static void aplicarVista(MatrixStack ms, Meta m, ModelTransformationMode modo) {
        String clave = switch (modo) {
            case GUI -> "gui"; case GROUND -> "suelo"; case FIXED -> "fijo"; case HEAD -> "cabeza";
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> "primera";
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> "tercera";
            default -> "ninguno";
        };
        JsonObject v = seccion(m.id, clave);
        float largo = Math.max(m.max[0] - m.min[0], Math.max(m.max[1] - m.min[1], m.max[2] - m.min[2])) / 16f;
        float tam = num(v, "tam", 1f);
        float esc = largo <= 0 ? 1 : tam / largo;
        float[] anc = arr(v, "ancla", new float[]{0.5f, 0.5f, 0.5f});
        float[] rot = arr(v, "rot", new float[]{0, 0, 0});
        boolean centro = !v.has("agarre") || v.get("agarre").getAsBoolean() == false;
        float[] p = centro || m.agarre == null
            ? new float[]{(m.min[0] + m.max[0]) / 32f, (m.min[1] + m.max[1]) / 32f, (m.min[2] + m.max[2]) / 32f}
            : new float[]{m.agarre[0] / 16f, m.agarre[1] / 16f, m.agarre[2] / 16f};
        ms.translate(anc[0], anc[1], anc[2]);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rot[0]));
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rot[1]));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot[2]));
        ms.scale(esc, esc, esc);
        ms.translate(-p[0], -p[1], -p[2]);
        // GeoObjectRenderer#preRender suma (0.5, 0.51, 0.5): se compensa para que el punto elegido quede en el ancla
        ms.translate(-0.5f, -0.51f, -0.5f);
    }
    static JsonObject seccion(String modelo, String modo) {
        JsonObject out = new JsonObject();
        for (String k : new String[]{"defecto", modelo}) {
            if (!VISTA.has(k)) continue;
            JsonObject o = VISTA.getAsJsonObject(k);
            if (o.has(modo)) for (var e : o.getAsJsonObject(modo).entrySet()) out.add(e.getKey(), e.getValue());
        }
        return out;
    }
    static float num(JsonObject o, String k, float d) { return o.has(k) ? o.get(k).getAsFloat() : d; }
    static float[] arr(JsonObject o, String k, float[] d) { return o.has(k) ? f3(o.getAsJsonArray(k)) : d; }

    // ------------------------------------------------------------------ animaciones del arma en mano
    static String ultimoUid;
    static boolean balanceando, usando;
    static int usoTicks;
    static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) { if (!ANIM.isEmpty()) ANIM.clear(); ultimoUid = null; return; }
        ItemStack s = p.getMainHandStack();
        String[] k = marca(s);
        if (k == null) { ultimoUid = null; return; }
        AnimArma a = anim(k[0], k[1]);
        if (!k[1].equals(ultimoUid)) { ultimoUid = k[1]; a.disparar("draw"); }
        // ballestas: base según esté cargada
        if (s.getItem() instanceof CrossbowItem) a.base = CrossbowItem.isCharged(s) ? (a.tiene("cocked_idle") ? "cocked_idle" : a.base) : (a.tiene("unstrung") ? "unstrung" : a.base);
        boolean usa = p.isUsingItem() && p.getActiveItem() == s;
        if (usa) {
            usoTicks++;
            if (!usando) {
                if (a.tiene("block")) a.base = "block";
                else if (a.tiene("channel")) a.base = "channel";
                else if (a.tiene("work_lever")) a.disparar("work_lever");
            }
        } else if (usando) {
            a.base = a.tiene("idle") ? "idle" : null;
            if (usoTicks >= 20) a.disparar(a.tiene("heavy_attack") ? "heavy_attack" : a.tiene("charge_attack") ? "charge_attack" : "shoot");
            else if (s.getItem() instanceof CrossbowItem) a.disparar("shoot");
            usoTicks = 0;
        }
        usando = usa;
        if (p.handSwinging && !balanceando) {
            if (a.tiene("attack_1")) a.disparar((a.golpe++ & 1) == 0 ? "attack_1" : "attack_2");
            else if (a.tiene("swing")) a.disparar("swing");
        }
        balanceando = p.handSwinging;
        // limpieza: animaciones de objetos que llevan un rato sin verse
        if (p.age % 200 == 0) ANIM.values().removeIf(x -> System.currentTimeMillis() - x.ultimoUso > 600_000 && !x.modelo.equals(k[0]));
    }

    /** Tecla de inspeccionar. */
    public static void inspeccionar() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        String[] k = marca(mc.player.getMainHandStack());
        if (k != null) anim(k[0], k[1]).disparar("inspect");
    }
}
