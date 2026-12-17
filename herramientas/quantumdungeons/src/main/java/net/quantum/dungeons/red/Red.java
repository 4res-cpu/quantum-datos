package net.quantum.dungeons.red;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Datos para el mod cliente de Quantum Dungeons (HUD y minimapa). Si el jugador no tiene el mod, no se envía nada. */
public final class Red {
    private Red() {}
    public record Hud(String json) implements CustomPayload {
        public static final Id<Hud> ID = new Id<>(Identifier.of("quantumdungeons", "hud"));
        public static final PacketCodec<RegistryByteBuf, Hud> CODEC = PacketCodecs.STRING.xmap(Hud::new, Hud::json).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record Mapa(String json) implements CustomPayload {
        public static final Id<Mapa> ID = new Id<>(Identifier.of("quantumdungeons", "mapa"));
        public static final PacketCodec<RegistryByteBuf, Mapa> CODEC = PacketCodecs.STRING.xmap(Mapa::new, Mapa::json).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** Trama visual opcional, unidireccional. Clientes 0.5.9 conservan todas las partículas anteriores. */
    public record Efecto(String datos) implements CustomPayload {
        public static final Id<Efecto> ID = new Id<>(Identifier.of("quantumdungeons", "combat_fx_v1"));
        public static final PacketCodec<RegistryByteBuf, Efecto> CODEC = PacketCodecs.STRING.xmap(Efecto::new, Efecto::datos).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public static void efecto(ServerPlayerEntity p,String datos) {
        if (datos.length() <= 8192 && ServerPlayNetworking.canSend(p,Efecto.ID))
            ServerPlayNetworking.send(p,new Efecto(datos));
    }
    /** Del cliente al servidor: tecla pulsada (habilidad, definitiva, orden, orbe, disparar, usar:<id>). */
    public record Accion(String accion) implements CustomPayload {
        public static final Id<Accion> ID = new Id<>(Identifier.of("quantumdungeons", "accion"));
        public static final PacketCodec<RegistryByteBuf, Accion> CODEC = PacketCodecs.STRING.xmap(Accion::new, Accion::accion).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** Animación de un arma 3D ("uid|clip"): la ven todos los jugadores cercanos con el mod cliente. */
    public record Anim(String datos) implements CustomPayload {
        public static final Id<Anim> ID = new Id<>(Identifier.of("quantumdungeons", "arma_anim"));
        public static final PacketCodec<RegistryByteBuf, Anim> CODEC = PacketCodecs.STRING.xmap(Anim::new, Anim::datos).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public static void animArma(ServerPlayerEntity quien, String uid, String clip) {
        if (uid == null || clip == null) return;
        Anim a = new Anim(uid + "|" + clip);
        for (ServerPlayerEntity o : quien.getServerWorld().getPlayers())
            if (o.squaredDistanceTo(quien) < 48 * 48 && ServerPlayNetworking.canSend(o, Anim.ID)) ServerPlayNetworking.send(o, a);
    }
    static final java.util.Set<String> ACCIONES = java.util.Set.of("habilidad", "definitiva", "orden", "orbe", "disparar", "arma");
    public static void registrar() {
        PayloadTypeRegistry.playS2C().register(Hud.ID, Hud.CODEC);
        PayloadTypeRegistry.playS2C().register(Mapa.ID, Mapa.CODEC);
        try { PayloadTypeRegistry.playS2C().register(Anim.ID, Anim.CODEC); } catch (RuntimeException | LinkageError t) { net.quantum.dungeons.QuantumDungeons.LOG.warn("[Dungeons] canal de animaciones no disponible: {}", t.toString()); }
        try { PayloadTypeRegistry.playS2C().register(Efecto.ID, Efecto.CODEC); }
        catch (RuntimeException | LinkageError t) { net.quantum.dungeons.QuantumDungeons.LOG.warn("[Dungeons] canal visual opcional no disponible: {}",t.toString()); }
        try { PayloadTypeRegistry.playC2S().register(Accion.ID, Accion.CODEC); } catch (Throwable t) { net.quantum.dungeons.QuantumDungeons.LOG.warn("[Dungeons] canal de teclas ya registrado: {}", t.toString()); }
        ServerPlayNetworking.registerGlobalReceiver(Accion.ID, (payload, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            String a = payload.accion();
            // validación: texto corto y acción conocida; el resto lo decide la instancia
            if (a == null || a.length() > 48) return;
            if (!ACCIONES.contains(a) && !(a.startsWith("usar:") && a.substring(5).matches("[a-z0-9_]{1,40}"))) return;
            ctx.server().execute(() -> {
                var in = net.quantum.dungeons.QuantumDungeons.instancias.de(p.getUuid());
                if (in != null) in.accion(p, a);
            });
        });
    }
    public static void limpiar(ServerPlayerEntity p) { hud(p, "{\"clear\":true}"); mapa(p, "{\"clear\":true}"); }
    public static boolean tieneCliente(ServerPlayerEntity p) { return ServerPlayNetworking.canSend(p, Hud.ID); }
    public static void hud(ServerPlayerEntity p, String json) { if (ServerPlayNetworking.canSend(p, Hud.ID)) ServerPlayNetworking.send(p, new Hud(json)); }
    public static void mapa(ServerPlayerEntity p, String json) { if (ServerPlayNetworking.canSend(p, Mapa.ID)) ServerPlayNetworking.send(p, new Mapa(json)); }
}
