package net.quantum.dungeons.cliente;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Map;

/**
 * Iconos de las habilidades que ya existen (Z activa de la clase, X definitiva, G orbe de apoyo), a la derecha de la
 * barra rápida. Muestran la tecla asignada, si están listas, la recarga (icono oscurecido que se va aclarando con
 * los segundos restantes) y un destello al activarse. No hay habilidades con cargas, así que no se dibujan cargas.
 */
public final class HudHabilidades {
    private HudHabilidades() {}
    /** Icono de cada habilidad: clase → {activa, definitiva}. */
    static final Map<String, String[]> ICONOS = Map.of(
        "asesino", new String[]{"espada", "ondas"},      // Furia · Torbellino
        "mago", new String[]{"energia", "fuego"},        // Orbe arcano · Meteoro
        "arquero", new String[]{"ojo", "movilidad"},     // Lluvia de flechas (marca) · Disparo perforante
        "tanque", new String[]{"cruz", "corona"},        // Provocar · Bastión
        "sanador", new String[]{"corazon", "hielo"});    // Curación · Renacer
    static final String ORBE = "rayo", DESCONOCIDA = "interrogacion";
    static final int LADO = 20;

    static JsonObject visto;
    static long recibido;
    static final double[] valor = new double[3], total = new double[3];
    static final long[] destello = new long[3];

    static void actualizar(JsonObject h, long ahora) {
        if (h == visto) return;
        double[] n = {Interfaz.n(h, "hab1"), Interfaz.n(h, "hab2"), Interfaz.n(h, "orbeCd")};
        for (int i = 0; i < 3; i++) {
            double antes = restante(i, ahora);
            // la recarga ha subido de golpe: se acaba de usar → destello y nueva duración total
            if (n[i] > antes + 0.25) { total[i] = n[i]; if (antes <= 0.05) destello[i] = ahora; }
            if (n[i] <= 0) total[i] = 0;
            valor[i] = n[i];
        }
        visto = h; recibido = ahora;
    }

    static double restante(int i, long ahora) { return visto == null ? 0 : Math.max(0, valor[i] - (ahora - recibido) / 1000.0); }

    public static void dibujar(DrawContext c, MinecraftClient mc, JsonObject h) {
        if (h.has("final") && h.get("final").getAsBoolean()) return;
        long ahora = System.currentTimeMillis();
        actualizar(h, ahora);
        String clase = Interfaz.s(h, "claseId", "");
        String[] ic = ICONOS.getOrDefault(clase, new String[]{DESCONOCIDA, DESCONOCIDA});
        boolean orbe = h.has("orbe") && h.get("orbe").getAsBoolean();
        int n = orbe ? 3 : 2;
        int x = c.getScaledWindowWidth() / 2 + 91 + 8, y = c.getScaledWindowHeight() - LADO - 3;
        if (mc.player != null && !mc.player.getOffHandStack().isEmpty() && mc.player.getMainArm() == net.minecraft.util.Arm.LEFT) x += 29;
        KeyBinding[] teclas = {ClienteMazmorras.habilidad, ClienteMazmorras.definitiva, ClienteMazmorras.orbe};
        for (int i = 0; i < n; i++) {
            String id = i < 2 ? ic[i] : ORBE;
            icono(c, mc, x + i * (LADO + 4), y, id, teclas[i], restante(i, ahora), total[i], ahora - destello[i]);
        }
    }

    static void icono(DrawContext c, MinecraftClient mc, int x, int y, String id, KeyBinding tecla, double rest, double tot, long desde) {
        Identifier tex = Identifier.of("quantumdungeons", "textures/gui/habilidades/" + id + ".png");
        int[] tam = TAMANOS.getOrDefault(id, new int[]{160, 170});
        float s = LADO / (float) Math.max(tam[0], tam[1]);
        boolean lista = rest <= 0;
        var m = c.getMatrices();
        m.push();
        m.translate(x + (LADO - tam[0] * s) / 2f, y + (LADO - tam[1] * s) / 2f, 0);
        m.scale(s, s, 1);
        RenderSystem.enableBlend();
        if (!lista) RenderSystem.setShaderColor(0.35f, 0.35f, 0.4f, 1);
        c.drawTexture(tex, 0, 0, 0, 0, tam[0], tam[1], tam[0], tam[1]);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        if (!lista && tot > 0) {
            // parte ya recargada, de abajo arriba, a color normal
            int hecho = (int) Math.round(tam[1] * (1 - Math.min(1, rest / tot)));
            if (hecho > 0) c.drawTexture(tex, 0, tam[1] - hecho, 0, tam[1] - hecho, tam[0], hecho, tam[0], tam[1]);
        }
        m.pop();
        if (desde < 400) { int a = (int) (180 * (1 - desde / 400.0)); c.fill(x, y, x + LADO, y + LADO, (a << 24) | 0xFFFFFF); }
        var tr = mc.textRenderer;
        m.push();
        m.translate(0, 0, 200);
        if (!lista) { String t = String.valueOf((int) Math.ceil(rest)); c.drawTextWithShadow(tr, t, x + LADO / 2 - tr.getWidth(t) / 2, y + LADO / 2 - 4, 0xFFFFFF); }
        Text k = tecla == null ? Text.literal("?") : tecla.getBoundKeyLocalizedText();
        m.translate(x + LADO + 1, y + LADO - 5, 0);
        m.scale(0.6f, 0.6f, 1);
        c.drawTextWithShadow(tr, k, -tr.getWidth(k), 0, lista ? 0x7CFF7C : 0xAAAAAA);
        m.pop();
    }

    /** Tamaño real de cada PNG (no se reescalan los archivos). */
    static final Map<String, int[]> TAMANOS = Map.ofEntries(
        Map.entry("corazon", new int[]{164, 158}), Map.entry("corona", new int[]{144, 182}), Map.entry("cruz", new int[]{146, 158}),
        Map.entry("energia", new int[]{146, 166}), Map.entry("espada", new int[]{144, 166}), Map.entry("fuego", new int[]{162, 182}),
        Map.entry("hielo", new int[]{164, 182}), Map.entry("interrogacion", new int[]{162, 158}), Map.entry("movilidad", new int[]{164, 166}),
        Map.entry("ojo", new int[]{162, 166}), Map.entry("ondas", new int[]{146, 182}), Map.entry("rayo", new int[]{144, 158}));
}
