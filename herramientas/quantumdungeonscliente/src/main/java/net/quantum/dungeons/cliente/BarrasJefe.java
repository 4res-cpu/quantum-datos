package net.quantum.dungeons.cliente;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Barras de jefe de Quantum Dungeons con su diseño propio. El nombre se dibuja en vivo con el texto que manda
 * el servidor (nombre, vida y estado) y el relleno sale de la vida real de la barra; el marco no se deforma:
 * se pinta el marco con la franja vacía y encima el trozo de relleno que toca, sin estirarlo.
 */
public final class BarrasJefe {
    private BarrasJefe() {}
    record Barra(String id, int ancho, int alto, int x0, int x1) {}
    static final Map<String, Barra> BARRAS = new HashMap<>();
    static final Map<String, String> JEFES = new LinkedHashMap<>();
    static final int ANCHO = 274;

    static {
        try (var in = BarrasJefe.class.getResourceAsStream("/assets/quantumdungeons/qd_barras.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : o.getAsJsonObject("barras").entrySet()) {
                JsonObject b = e.getValue().getAsJsonObject();
                BARRAS.put(e.getKey(), new Barra(e.getKey(), b.get("ancho").getAsInt(), b.get("alto").getAsInt(), b.get("x0").getAsInt(), b.get("x1").getAsInt()));
            }
            for (var e : o.getAsJsonObject("jefes").entrySet()) JEFES.put(e.getKey(), e.getValue().getAsString());
        } catch (Exception e) { org.slf4j.LoggerFactory.getLogger("QuantumDungeons").warn("[Dungeons] no se pudieron cargar las barras de jefe: {}", e.toString()); }
    }

    /** Diseño que toca a esta barra (por el nombre del jefe que manda el servidor), o null si es otra barra. */
    static Barra de(ClientBossBar b) {
        String n = Formatting.strip(b.getName().getString());
        if (n == null) return null;
        n = n.trim();
        for (var e : JEFES.entrySet()) if (n.startsWith(e.getKey())) return BARRAS.get(e.getValue());
        return null;
    }

    public static boolean alguna(Collection<ClientBossBar> l) {
        for (ClientBossBar b : l) if (de(b) != null) return true;
        return false;
    }

    /** Dibuja la barra en y (borde superior del texto). Devuelve el alto usado, o 0 si no es de un jefe de mazmorra. */
    public static int dibujar(DrawContext ctx, ClientBossBar b, int y) {
        Barra d = de(b);
        if (d == null) return 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = ctx.getScaledWindowWidth();
        float s = Math.min(ANCHO, sw - 16) / (float) d.ancho();
        Text t = b.getName();
        ctx.drawTextWithShadow(mc.textRenderer, t, sw / 2 - mc.textRenderer.getWidth(t) / 2, y, 0xFFFFFF);
        int top = y + mc.textRenderer.fontHeight + 1;
        float pct = Math.max(0, Math.min(1, b.getPercent()));
        int corte = Math.round(d.x0() + pct * (d.x1() - d.x0()));
        var m = ctx.getMatrices();
        m.push();
        m.translate(sw / 2f - d.ancho() * s / 2f, top, 0);
        m.scale(s, s, 1);
        ctx.drawTexture(Identifier.of("quantumdungeons", "textures/gui/jefes/" + d.id() + "_marco.png"), 0, 0, 0, 0, d.ancho(), d.alto(), d.ancho(), d.alto());
        if (corte > 0) ctx.drawTexture(Identifier.of("quantumdungeons", "textures/gui/jefes/" + d.id() + "_relleno.png"), 0, 0, 0, 0, corte, d.alto(), d.ancho(), d.alto());
        m.pop();
        return mc.textRenderer.fontHeight + 1 + Math.round(d.alto() * s) + 2;
    }
}
