package net.quantum.dungeons.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Menú de pausa de Quantum Network (diseño de las piezas en textures/gui/menu). Solo sustituye al vanilla cuando el
 * jugador está conectado a una dirección de Quantum; en cualquier otro servidor o en un mundo propio sigue el vanilla.
 */
public class MenuQuantum extends Screen {
    record Pieza(String id, int x, int y, int w, int h) {}
    record Zona(String accion, int x0, int y0, int x1, int y1) {}
    static final List<Pieza> PIEZAS = new ArrayList<>();
    static final Map<String, int[][]> CAJAS = new HashMap<>();
    static final Map<String, String[][]> TEXTOS = new HashMap<>();
    static final Map<String, String> ENLACES = new HashMap<>();
    static final Set<String> SERVIDORES = new HashSet<>();
    static int LW = 540, LH = 485;

    static {
        try (var in = MenuQuantum.class.getResourceAsStream("/assets/quantumdungeons/qd_menu.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : o.entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                JsonObject p = e.getValue().getAsJsonObject();
                PIEZAS.add(new Pieza(e.getKey(), p.get("x").getAsInt(), p.get("y").getAsInt(), p.get("w").getAsInt(), p.get("h").getAsInt()));
                if (p.has("texto")) {
                    JsonArray t = p.getAsJsonArray("texto");
                    List<int[]> l = new ArrayList<>();
                    if (t.get(0).isJsonArray()) for (var c : t) l.add(caja(c.getAsJsonArray())); else l.add(caja(t));
                    CAJAS.put(e.getKey(), l.toArray(new int[0][]));
                }
            }
            LW = o.getAsJsonObject("_lienzo").get("w").getAsInt(); LH = o.getAsJsonObject("_lienzo").get("h").getAsInt();
            for (var e : o.getAsJsonObject("_textos").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                if (a.get(0).isJsonArray()) { String[][] r = new String[a.size()][]; for (int i = 0; i < a.size(); i++) r[i] = new String[]{a.get(i).getAsJsonArray().get(0).getAsString(), a.get(i).getAsJsonArray().get(1).getAsString()}; TEXTOS.put(e.getKey(), r); }
                else TEXTOS.put(e.getKey(), new String[][]{{a.get(0).getAsString(), a.get(1).getAsString()}});
            }
            for (var e : o.getAsJsonObject("_enlaces").entrySet()) ENLACES.put(e.getKey(), e.getValue().getAsString());
            for (var e : o.getAsJsonArray("_servidores")) SERVIDORES.add(e.getAsString().toLowerCase(Locale.ROOT));
        } catch (Exception e) { org.slf4j.LoggerFactory.getLogger("QuantumDungeons").warn("[Quantum] no se pudo cargar el menú de pausa: {}", e.toString()); }
    }
    static int[] caja(JsonArray a) { return new int[]{a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt()}; }

    /** Conectado a Quantum Network (por la dirección del servidor). */
    public static boolean aplica() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (PIEZAS.isEmpty() || mc.isInSingleplayer()) return false;
        ServerInfo s = mc.getCurrentServerEntry();
        if (s == null || s.address == null) return false;
        String host = s.address.trim().toLowerCase(Locale.ROOT);
        int i = host.lastIndexOf(':');
        if (i > 0 && host.indexOf(':') == i) host = host.substring(0, i);
        return SERVIDORES.contains(host);
    }

    float s; int ox, oy;
    final List<Zona> zonas = new ArrayList<>();

    public MenuQuantum() { super(Text.literal("Quantum")); }

    @Override protected void init() {
        s = Math.min(height * 0.94f / LH, width * 0.94f / LW);
        ox = Math.round(width / 2f - LW * s / 2f); oy = Math.round(height / 2f - LH * s / 2f);
        zonas.clear();
        for (Pieza p : PIEZAS) {
            if (p.id().equals("jaula")) continue;
            if (p.id().equals("panel")) {
                int[][] c = CAJAS.get("panel");
                zonas.add(zona("discord", p, c[1])); zonas.add(zona("tienda", p, c[3]));
            } else zonas.add(new Zona(p.id(), ox + Math.round(p.x() * s), oy + Math.round(p.y() * s), ox + Math.round((p.x() + p.w()) * s), oy + Math.round((p.y() + p.h()) * s)));
        }
    }
    Zona zona(String a, Pieza p, int[] c) { return new Zona(a, ox + Math.round((p.x() + c[0]) * s), oy + Math.round((p.y() + c[1]) * s), ox + Math.round((p.x() + c[2]) * s), oy + Math.round((p.y() + c[3]) * s)); }

    Zona bajo(double mx, double my) { for (Zona z : zonas) if (mx >= z.x0() && mx < z.x1() && my >= z.y0() && my < z.y1()) return z; return null; }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        Zona sobre = bajo(mx, my);
        var m = c.getMatrices();
        for (Pieza p : PIEZAS) {
            m.push(); m.translate(ox + p.x() * s, oy + p.y() * s, 0); m.scale(s, s, 1);
            c.drawTexture(Identifier.of("quantumdungeons", "textures/gui/menu/" + p.id() + ".png"), 0, 0, 0, 0, p.w(), p.h(), p.w(), p.h());
            m.pop();
            String[][] t = TEXTOS.get(p.id()); int[][] cj = CAJAS.get(p.id());
            if (t == null || cj == null) continue;
            for (int i = 0; i < t.length && i < cj.length; i++) {
                int[] b = cj[i];
                boolean luz = sobre != null && (sobre.accion().equals(p.id()) || (p.id().equals("panel") && ((i == 1 && sobre.accion().equals("discord")) || (i == 3 && sobre.accion().equals("tienda")))));
                texto(c, t[i][0], Integer.parseInt(t[i][1], 16), ox + (p.x() + (b[0] + b[2]) / 2f) * s, oy + (p.y() + (b[1] + b[3]) / 2f) * s, (b[2] - b[0]) * s, (b[3] - b[1]) * s, luz);
            }
        }
        if (sobre != null && !sobre.accion().equals("discord") && !sobre.accion().equals("tienda"))
            c.fill(sobre.x0() + 3, sobre.y0() + 3, sobre.x1() - 3, sobre.y1() - 3, 0x22FFFFFF);
    }

    void texto(DrawContext c, String t, int color, float cx, float cy, float bw, float bh, boolean luz) {
        int tw = textRenderer.getWidth(t);
        float k = Math.max(0.5f, Math.min(bh / 9f, bw * 1.05f / tw));
        k = Math.min(k, 2.5f);
        var m = c.getMatrices();
        m.push(); m.translate(cx, cy, 0); m.scale(k, k, 1);
        c.drawTextWithShadow(textRenderer, Text.literal(t), -tw / 2, -4, luz ? 0xFFFF80 : color);
        m.pop();
    }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        Zona z = b == 0 ? bajo(mx, my) : null;
        if (z == null) return super.mouseClicked(mx, my, b);
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        switch (z.accion()) {
            case "volver" -> client.setScreen(null);
            case "progresos" -> { if (client.player != null) client.setScreen(new AdvancementsScreen(client.player.networkHandler.getAdvancementHandler(), this)); }
            case "estadisticas" -> { if (client.player != null) client.setScreen(new StatsScreen(this, client.player.getStatHandler())); }
            case "opciones" -> client.setScreen(new OptionsScreen(this, client.options));
            case "sugerencias", "reportes" -> ConfirmLinkScreen.open(this, ENLACES.get("soporte"));
            case "web" -> ConfirmLinkScreen.open(this, ENLACES.get("web"));
            case "discord" -> ConfirmLinkScreen.open(this, ENLACES.get("discord"));
            case "tienda" -> ConfirmLinkScreen.open(this, ENLACES.get("tienda"));
            case "salir" -> salir();
            default -> { return false; }
        }
        return true;
    }

    /** Igual que «Desconectarse» del menú vanilla en un servidor. */
    void salir() {
        if (client.world != null) client.world.disconnect();
        client.disconnect();
        client.setScreen(new MultiplayerScreen(new TitleScreen()));
    }

    @Override public boolean shouldPause() { return true; }
}
