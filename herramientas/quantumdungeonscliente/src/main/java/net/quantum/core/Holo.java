package net.quantum.core;

import net.minecraft.client.gui.DrawContext;

/** Componentes gráficos holográficos propios de Quantum Core (pixel art dibujado por código, sin recursos externos). */
public final class Holo {
    private Holo() {}
    static final String NS = "quantumdungeonscliente";
    /** Pieza pixel art de la interfaz (sprites/core, escalado nine-slice). */
    public static void sprite(DrawContext c, String n, int x, int y, int w, int h) {
        c.drawGuiTexture(net.minecraft.util.Identifier.of(NS, "core/" + n), x, y, w, h);
    }
    static final java.util.Map<String, String> RUTA = new java.util.HashMap<>();
    static final String[] CONOCIDOS = {"cacerias","calendario","chapas","cosmeticos","crianza","intercambio","llamadas","marcador","monturas","pokenav","poketienda","protecciones","quantumchat","quantumfy","recompensas","torre"};
    /** Icono pixel art de una app (textures/gui/core/apps/<id>.png); false si no existe. */
    public static boolean icono(DrawContext c, String app, int x, int y, int t) {
        var id = net.minecraft.util.Identifier.of(NS, "textures/gui/core/apps/" + app + ".png");
        String real = RUTA.computeIfAbsent(app, k -> {
            var rm = net.minecraft.client.MinecraftClient.getInstance().getResourceManager();
            if (rm.getResource(id).isPresent()) return k;
            for (String n : CONOCIDOS) if (CoreScreen.igual(n, k)) return n;
            return "";
        });
        if (real.isEmpty()) return false;
        c.drawTexture(net.minecraft.util.Identifier.of(NS, "textures/gui/core/apps/" + real + ".png"), x, y, 0, 0, t, t, t, t);
        return true;
    }
    public static int alpha(int c, float a) { return ((int) (((c >>> 24) & 0xFF) * a) << 24) | (c & 0x00FFFFFF); }
    /** Panel translúcido con borde luminoso y esquinas recortadas en pixel art. */
    public static void panel(DrawContext c, int x, int y, int w, int h, int acento) { panel(c, x, y, w, h, acento, 1f); }
    public static void panel(DrawContext c, int x, int y, int w, int h, int acento, float a) {
        c.fill(x + 2, y, x + w - 2, y + h, alpha(0xD0140A26, a));
        c.fill(x, y + 2, x + 2, y + h - 2, alpha(0xD0140A26, a));
        c.fill(x + w - 2, y + 2, x + w, y + h - 2, alpha(0xD0140A26, a));
        // degradado interior
        c.fillGradient(x + 2, y + 2, x + w - 2, y + h / 2, alpha(0x40B57BFF, a), alpha(0x00B57BFF, a));
        // borde luminoso
        int b = alpha(acento, 0.85f * a), b2 = alpha(acento, 0.35f * a);
        c.fill(x + 2, y, x + w - 2, y + 1, b); c.fill(x + 2, y + h - 1, x + w - 2, y + h, b2);
        c.fill(x, y + 2, x + 1, y + h - 2, b2); c.fill(x + w - 1, y + 2, x + w, y + h - 2, b2);
        c.fill(x + 1, y + 1, x + 2, y + 2, b); c.fill(x + w - 2, y + 1, x + w - 1, y + 2, b);
        c.fill(x + 1, y + h - 2, x + 2, y + h - 1, b2); c.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, b2);
        // marcas de esquina
        c.fill(x + 4, y + 3, x + 10, y + 4, b); c.fill(x + 3, y + 4, x + 4, y + 10, b);
        c.fill(x + w - 10, y + h - 4, x + w - 4, y + h - 3, b2); c.fill(x + w - 4, y + h - 10, x + w - 3, y + h - 4, b2);
    }
    /** Botón: normal, encima o desactivado. */
    public static void boton(DrawContext c, int x, int y, int w, int h, int color, boolean hover, boolean off) {
        int base = off ? 0xC0201A2A : hover ? alpha(color, 0.55f) : 0xC02A1E3F;
        c.fill(x + 1, y, x + w - 1, y + h, base);
        c.fill(x, y + 1, x + 1, y + h - 1, base); c.fill(x + w - 1, y + 1, x + w, y + h - 1, base);
        int borde = off ? 0xFF3A3346 : alpha(color, hover ? 1f : 0.7f);
        c.fill(x + 1, y, x + w - 1, y + 1, borde); c.fill(x + 1, y + h - 1, x + w - 1, y + h, alpha(borde, 0.5f));
    }
    /** Núcleo cuántico pixel art (rombo con brillo) usado como icono y marcador. */
    public static void nucleo(DrawContext c, int cx, int cy, int r, int color) {
        for (int i = 0; i <= r; i++) c.fill(cx - (r - i), cy - i, cx + (r - i) + 1, cy - i + 1, alpha(color, 0.9f));
        for (int i = 1; i <= r; i++) c.fill(cx - (r - i), cy + i, cx + (r - i) + 1, cy + i + 1, alpha(color, 0.65f));
        c.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
    }
    public static void barra(DrawContext c, int x, int y, int w, float p, int color) {
        c.fill(x, y, x + w, y + 4, 0xA0000000);
        int f = (int) (w * Math.max(0, Math.min(1, p)));
        c.fill(x, y, x + f, y + 4, color); c.fill(x, y, x + f, y + 1, 0x66FFFFFF);
    }
}
