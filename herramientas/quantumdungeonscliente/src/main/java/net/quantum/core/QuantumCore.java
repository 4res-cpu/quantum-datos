package net.quantum.core;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.quantum.core.red.*;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Quantum Core: cliente del sistema de apps de Quantum Network (protocolo quantumphone v9). Se abre con B. */
public final class QuantumCore {
    private QuantumCore() {}
    public static KeyBinding TECLA;
    public static volatile List<PhoneDataPayload.App> APPS = new ArrayList<>();
    public static volatile PhoneDataPayload.Theme TEMA;
    public static final List<PhoneNotifyPayload> AVISOS = new ArrayList<>();

    static <T extends net.minecraft.network.packet.CustomPayload> void s2c(net.minecraft.network.packet.CustomPayload.Id<T> id, net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, T> c) {
        try { PayloadTypeRegistry.playS2C().register(id, c); } catch (IllegalArgumentException ignored) {}
    }
    static <T extends net.minecraft.network.packet.CustomPayload> void c2s(net.minecraft.network.packet.CustomPayload.Id<T> id, net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, T> c) {
        try { PayloadTypeRegistry.playC2S().register(id, c); } catch (IllegalArgumentException ignored) {}
    }

    public static void iniciar() {
        s2c(PhoneDataPayload.ID, PhoneDataPayload.CODEC);
        s2c(PhoneViewPayload.ID, PhoneViewPayload.CODEC);
        s2c(PhoneNotifyPayload.ID, PhoneNotifyPayload.CODEC);
        c2s(PhoneActionPayload.ID, PhoneActionPayload.CODEC);
        c2s(PhoneViewActionPayload.ID, PhoneViewActionPayload.CODEC);
        c2s(PhoneViewLongActionPayload.ID, PhoneViewLongActionPayload.CODEC);
        c2s(PhoneStatePayload.ID, PhoneStatePayload.CODEC);
        TECLA = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.quantumcore.abrir", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.quantumcore"));
        ClientPlayNetworking.registerGlobalReceiver(PhoneDataPayload.ID, (p, ctx) -> ctx.client().execute(() -> {
            APPS = new ArrayList<>(p.apps()); TEMA = p.theme();
            if (p.open()) abrir();
        }));
        ClientPlayNetworking.registerGlobalReceiver(PhoneViewPayload.ID, (p, ctx) -> ctx.client().execute(() -> CoreScreen.vista(p)));
        ClientPlayNetworking.registerGlobalReceiver(PhoneNotifyPayload.ID, (p, ctx) -> ctx.client().execute(() -> Aviso.mostrar(p)));
        QuantumFy.iniciar();
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> { APPS = new ArrayList<>(); CoreScreen.ACTUAL = null; c.execute(QuantumFy::desconectar); });
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            CoreScreen.tickRotom(c);
            QuantumFy.tick(c);
            while (TECLA.wasPressed()) if (c.currentScreen == null && c.player != null) abrir();
        });
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(Aviso::dibujar);
    }

    public static void abrir() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        mc.setScreen(new CoreScreen());
        if (ClientPlayNetworking.canSend(PhoneStatePayload.ID)) ClientPlayNetworking.send(new PhoneStatePayload(true));
    }
}
