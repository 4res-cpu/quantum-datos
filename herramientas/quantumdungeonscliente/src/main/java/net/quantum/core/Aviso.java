package net.quantum.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundEvents;
import net.quantum.core.red.PhoneNotifyPayload;

/** Notificaciones del Quantum Core: tarjeta holográfica arriba a la derecha. */
public final class Aviso {
    private Aviso() {}
    static PhoneNotifyPayload actual; static long hasta;
    static void mostrar(PhoneNotifyPayload p) {
        actual = p; hasta = System.currentTimeMillis() + Math.max(2500, p.duration() * 50L);
        if (p.sound() && MinecraftClient.getInstance().player != null) MinecraftClient.getInstance().player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.6f);
    }
    static void dibujar(DrawContext c, RenderTickCounter t) {
        if (actual == null || System.currentTimeMillis() > hasta) return;
        var tr = MinecraftClient.getInstance().textRenderer;
        int w = Math.max(150, Math.max(tr.getWidth(actual.title()), tr.getWidth(actual.message())) + 30), x = c.getScaledWindowWidth() - w - 6, y = 140;
        Holo.panel(c, x, y, w, 32, 0xFFB57BFF);
        Holo.nucleo(c, x + 12, y + 16, 5, 0xFFB57BFF);
        c.drawTextWithShadow(tr, actual.title(), x + 22, y + 6, 0xFFFFFF);
        c.drawTextWithShadow(tr, actual.message(), x + 22, y + 18, 0xCFC3E6);
    }
}
