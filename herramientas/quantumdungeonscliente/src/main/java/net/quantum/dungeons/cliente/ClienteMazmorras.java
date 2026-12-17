package net.quantum.dungeons.cliente;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Mod cliente de Quantum Dungeons: recibe el estado de la expedición y lo dibuja (HUD, minimapa) y viste los menús del servidor. */
public class ClienteMazmorras implements ClientModInitializer {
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

    /** Del cliente al servidor: tecla de mazmorra pulsada. El servidor valida todo. */
    public record Accion(String accion) implements CustomPayload {
        public static final Id<Accion> ID = new Id<>(Identifier.of("quantumdungeons", "accion"));
        public static final PacketCodec<RegistryByteBuf, Accion> CODEC = PacketCodecs.STRING.xmap(Accion::new, Accion::accion).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    static KeyBinding habilidad, definitiva, orden, orbe, inspeccionar;

    public static volatile JsonObject hud, mapa;
    public static volatile long ultimo;
    public static volatile long ultimoMapa;
    static String run(JsonObject o) { return o != null && o.has("run") ? o.get("run").getAsString() : ""; }
    static boolean limpiar(JsonObject o) { return o.has("clear") && o.get("clear").getAsBoolean(); }
    public static boolean mapaActivo() { return activo() && mapa != null && System.currentTimeMillis() - ultimoMapa < 3000 && run(hud).equals(run(mapa)); }
    /** El HUD se oculta si no llegan datos en 3 s (saliste de la mazmorra). */
    public static boolean activo() { return hud != null && System.currentTimeMillis() - ultimo < 3000; }

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.playS2C().register(Hud.ID, Hud.CODEC);
        PayloadTypeRegistry.playS2C().register(Mapa.ID, Mapa.CODEC);
        try { CombatFxCliente.register(); }
        catch (RuntimeException | LinkageError e) { org.slf4j.LoggerFactory.getLogger("QuantumDungeons").warn("Combat FX opcional no disponible",e); }
        ClientPlayNetworking.registerGlobalReceiver(Hud.ID, (p, ctx) -> { try { JsonObject n = JsonParser.parseString(p.json()).getAsJsonObject(); if (limpiar(n)) { hud=null; mapa=null; ultimo=0; ultimoMapa=0; } else { hud=n; ultimo=System.currentTimeMillis(); } } catch (Exception ignored) {} });
        ClientPlayNetworking.registerGlobalReceiver(Mapa.ID, (p, ctx) -> { try { JsonObject n = JsonParser.parseString(p.json()).getAsJsonObject(); mapa=limpiar(n)?null:n; ultimoMapa=System.currentTimeMillis(); } catch (Exception ignored) {} });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> { hud = null; mapa = null; ultimo = 0; ultimoMapa = 0; });
        HudRenderCallback.EVENT.register(Interfaz::dibujarHud);
        try { PayloadTypeRegistry.playC2S().register(Accion.ID, Accion.CODEC); } catch (Throwable ignored) {}
        String cat = "category.quantumdungeons";
        habilidad = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumdungeons.habilidad", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, cat));
        definitiva = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumdungeons.definitiva", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, cat));
        orden = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumdungeons.orden", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, cat));
        orbe = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumdungeons.orbe", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, cat));
        inspeccionar = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumdungeons.inspeccionar", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_I, cat));
        try { net.quantum.dungeons.cliente.armas.Armas3D.registrar(); net.quantum.dungeons.cliente.armas.Armaduras3D.registrar(); }
        catch (RuntimeException | LinkageError e) { org.slf4j.LoggerFactory.getLogger("QuantumDungeons").warn("Armas 3D no disponibles", e); }
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            // solo dentro de una expedición (con HUD activo) y si el servidor acepta el canal
            boolean dentro = activo() && c.currentScreen == null && !(hud.has("final") && hud.get("final").getAsBoolean()) && ClientPlayNetworking.canSend(Accion.ID);
            while (habilidad.wasPressed()) if (dentro) ClientPlayNetworking.send(new Accion("habilidad"));
            while (definitiva.wasPressed()) if (dentro) ClientPlayNetworking.send(new Accion("definitiva"));
            while (orden.wasPressed()) if (dentro) ClientPlayNetworking.send(new Accion("orden"));
            while (orbe.wasPressed()) if (dentro) ClientPlayNetworking.send(new Accion("orbe"));
            while (inspeccionar.wasPressed()) if (c.currentScreen == null) net.quantum.dungeons.cliente.armas.Armas3D.inspeccionar();
        });
    }
}
