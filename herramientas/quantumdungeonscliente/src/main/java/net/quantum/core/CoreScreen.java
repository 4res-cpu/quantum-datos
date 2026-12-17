package net.quantum.core;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.quantum.core.red.*;
import net.quantum.core.red.PhoneViewPayload.Element;

import java.util.*;

/** Pantalla holográfica del Quantum Core: inicio por categorías y renderizador genérico de vistas del servidor. */
public class CoreScreen extends Screen {
    public static CoreScreen ACTUAL;
    static final String[][] CATEGORIAS = {
        {"Aventura", "cacerias", "torre", "pokenav", "calendario", "recompensas", "wiki"},
        {"Pokémon", "crianza", "intercambio", "chapas", "piedras"},
        {"Competitivo", "marcador"},
        {"Economía", "poketienda", "cosmeticos", "rangos"},
        {"Comunidad", "quantumchat", "llamadas", "quantumfy", "protecciones"},
        {"Transporte", "monturas"}};
    static final int ACENTO = 0xFFB57BFF;

    long abierto = System.currentTimeMillis(), cerrando = -1;
    int categoria = 0;
    // vista activa
    String appVista; int token; PhoneViewPayload.View vista; boolean esperando;
    final List<Fila> filas = new ArrayList<>(); int scroll; TextFieldWidget campo; String accionCampo;

    static final int TW = 62, TH = 58;
    record Fila(Text texto, Text derecha, int color, String accion, int nivel, float progreso, boolean boton) {}

    public CoreScreen() { super(Text.literal("Quantum Core")); ACTUAL = this; }

    // RotomPhone: textura 348 px de ancho; parte superior (rayo) 132, cuerpo 184, punta 64
    float esc() { return Math.min(0.85f, 0.72f * Math.min((width - 16) / 348f, (height - 6) / 372f)); }
    int ox() { return (int) ((width - 348 * esc()) / 2); }
    int oy() { return (int) ((height - 372 * esc()) / 2); }
    int x0() { return ox() + (int) (46 * esc()); }
    int y0() { return oy() + (int) (140 * esc()); }
    int w() { return (int) (258 * esc()); }
    int h() { return (int) (168 * esc()); }

    /** Color del marco según el rango (equipo del jugador). */
    int colorRango() {
        var pl = client == null ? null : client.player;
        var team = pl == null ? null : pl.getScoreboardTeam();
        String n = team == null ? "" : team.getName();
        if (n.matches("[abcde]_.*")) return 0xC474E0;                 // dirección: morado
        if (n.matches("[fghijkl]_.*")) return 0x2E6BD6;               // staff: azul
        if (n.matches("[nop]_.*")) return 0xE8403A;                   // campeón, élite, líder: rojo
        if (n.matches("[mqr]_.*")) return 0x6CC23A;                   // booster, MVP: verde
        if (n.matches("[st]_.*")) return 0xF5D334;                    // VIP: amarillo
        return 0xF7823B;                                               // usuario: naranja
    }

    static final net.minecraft.util.Identifier R_TOP = net.minecraft.util.Identifier.of("quantumdungeonscliente", "textures/gui/rotom/top.png"),
        R_MAIN = net.minecraft.util.Identifier.of("quantumdungeonscliente", "textures/gui/rotom/main.png"),
        R_BOT = net.minecraft.util.Identifier.of("quantumdungeonscliente", "textures/gui/rotom/bottom.png"),
        R_SCREEN = net.minecraft.util.Identifier.of("quantumdungeonscliente", "textures/gui/rotom/screen.png");

    void dibujarTelefono(DrawContext c, int dy) {
        float e = esc(); int col = colorRango();
        var m = c.getMatrices(); m.push(); m.translate(ox(), oy() + dy, 0); m.scale(e, e, 1);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        c.setShaderColor(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f, 1f);
        c.drawTexture(R_TOP, 0, 0, 0, 0, 348, 132, 348, 132);
        c.drawTexture(R_MAIN, 0, 132, 0, 0, 348, 184, 348, 184);
        c.setShaderColor(1, 1, 1, 1);
        c.drawTexture(R_SCREEN, 0, 132, 0, 0, 348, 184, 348, 184);
        c.setShaderColor(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f, 1f);
        c.drawTexture(R_BOT, 0, 316, 0, 0, 348, 64, 348, 64);
        c.setShaderColor(1, 1, 1, 1);
        m.pop();
    }

    @Override protected void init() {
        campo = new TextFieldWidget(textRenderer, x0() + 12, y0() + h() - 24, w() - 24, 14, Text.literal(""));
        campo.setMaxLength(120); campo.visible = false; addDrawableChild(campo);
        if (client != null && client.player != null && abierto > System.currentTimeMillis() - 100) { client.player.swingHand(net.minecraft.util.Hand.MAIN_HAND); client.player.playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.35f, 1.8f); }
    }

    static boolean hayApagado(String id) {
        for (PhoneDataPayload.App a : QuantumCore.APPS) if (a.id().equals("-" + id)) return true;
        return false;
    }
    /** El Rotom solo se usa si el jugador lleva un RotomPhone o el auricular de CobbleSafari. */
    static boolean tieneRotom(MinecraftClient mc) {
        if (mc.player == null) return false;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            var st = inv.getStack(i); if (st.isEmpty()) continue;
            var id = net.minecraft.registry.Registries.ITEM.getId(st.getItem());
            if (id.getNamespace().equals("cobblesafari") && (id.getPath().contains("rotom") || id.getPath().contains("phone") || id.getPath().contains("earphone") || id.getPath().contains("headset"))) return true;
        }
        return false;
    }
    static boolean igual(String a, String b) {
        a = a.toLowerCase(); b = b.toLowerCase();
        return a.equals(b) || (a.length() >= 5 && b.length() >= 5 && a.substring(0, 5).equals(b.substring(0, 5)));
    }
    static List<PhoneDataPayload.App> appsDe(int cat) {
        List<PhoneDataPayload.App> r = new ArrayList<>();
        Set<String> usadas = new HashSet<>();
        for (String[] c : CATEGORIAS) for (int i = 1; i < c.length; i++) usadas.add(c[i]);
        for (PhoneDataPayload.App a : QuantumCore.APPS) {
            if (a.id().startsWith("-") || hayApagado(a.id())) continue;
            if (cat < CATEGORIAS.length) { if (Arrays.asList(CATEGORIAS[cat]).subList(1, CATEGORIAS[cat].length).stream().anyMatch(c2 -> igual(c2, a.id()))) r.add(a); }
            else if (usadas.stream().noneMatch(c2 -> igual(c2, a.id()))) r.add(a);
        }
        return r;
    }
    int nCategorias() { return appsDe(CATEGORIAS.length).isEmpty() ? CATEGORIAS.length : CATEGORIAS.length + 1; }
    String nombreCat(int i) { return i < CATEGORIAS.length ? CATEGORIAS[i][0] : "Más"; }

    /** Animación: 0..1 al abrir, 1..0 al cerrar. */
    float anim(float delta) {
        if (cerrando > 0) return Math.max(0, 1 - (System.currentTimeMillis() - cerrando) / 320f);
        return Math.min(1, (System.currentTimeMillis() - abierto) / 260f);
    }

    static final net.minecraft.item.ItemStack NUCLEO = nucleo();
    static net.minecraft.item.ItemStack nucleo() {
        var s = new net.minecraft.item.ItemStack(net.minecraft.item.Items.ECHO_SHARD);
        s.set(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(731300));
        return s;
    }

    /** Progreso del núcleo para el render en el mundo: 0 = en la mano, 1 = flotando delante. */
    public static float progresoNucleo() {
        CoreScreen c = ACTUAL;
        if (c == null) return 0;
        long t = System.currentTimeMillis();
        if (c.cerrando > 0) return Math.max(0, 1 - (t - c.cerrando) / 320f);
        return Math.min(1, (t - c.abierto) / 450f);
    }

    /** Núcleo Spilit sobre el panel: sale desde abajo (la mano), gira y crece; luego flota con su animación original. */
    void dibujarNucleo(DrawContext c) {
        float p = progresoNucleo(); if (p <= 0) return;
        float e = 1 - (1 - p) * (1 - p) * (1 - p), seg = System.currentTimeMillis() / 1000f;
        float espacio = Math.min(ox() * 1.2f, height / 3f);
        float tam = Math.max(2.5f, Math.min(5f, espacio / 16f)) * (0.3f + 0.7f * e);
        // separado del teléfono y desplazado a la izquierda, sin salirse de la pantalla
        float cx = Math.max(tam * 11, ox() - 10.5f * tam);
        float base = height + 10 + (oy() + 250 * esc() - height - 10) * e - (0.5f * (float) Math.sin(Math.toRadians(seg * 90))) * tam * e;
        var m = c.getMatrices();
        m.push();
        m.translate(cx, base, 400);
        m.scale(tam, -tam, -tam);
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(18));
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(35 + (1 - e) * 540 + 2.5f * (float) Math.sin(Math.toRadians(seg * 90))));
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(2.5f * (float) Math.sin(Math.toRadians(seg * 90 + 45))));
        m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(2.5f * (float) Math.sin(Math.toRadians(seg * 90 + 90))));
        Spilit.dibujar(m, c.getVertexConsumers(), 0.22f + 0.08f * (float) Math.sin(seg * 3));
        c.draw();
        m.pop();
        // partículas de energía que orbitan el núcleo
        for (int k = 0; k < 10; k++) {
            double ang = seg * 1.3 + k * Math.PI / 5;
            float r = tam * (9 + 2 * (float) Math.sin(seg * 2 + k));
            int px = (int) (cx + Math.cos(ang) * r), py = (int) (base - tam * 8 + Math.sin(ang) * r * 0.35f);
            boolean detras = Math.sin(ang) < 0;
            int al = (int) ((detras ? 90 : 220) * e * (0.6f + 0.4f * (float) Math.sin(seg * 4 + k)));
            int sz = detras ? 1 : 2;
            c.fill(px, py, px + sz, py + sz, (al << 24) | (k % 3 == 0 ? 0x7FE7FF : 0xD9B8FF));
        }
    }

    static float tamBase() { return 46; }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        float a = anim(delta);
        if (cerrando > 0 && a <= 0) { super.close(); return; }
        c.fill(0, 0, width, height, Holo.alpha(0x30000000, a));
        long t = System.currentTimeMillis();
        // el panel se proyecta después de que el núcleo llega
        float pa = cerrando > 0 ? a : Math.max(0, Math.min(1, (t - abierto - 450) / 260f));
        if (pa > 0) {
            int dy = (int) ((1 - pa) * (1 - pa) * height);
            dibujarTelefono(c, dy);
            if (pa >= 1 && cerrando < 0) { if (vista != null) dibujarVista(c, mx, my); else dibujarInicio(c, mx, my); super.render(c, mx, my, delta); }
        }
        dibujarNucleo(c);
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {}

    // ---------- inicio ----------
    record Casilla(int x, int y, int w, int h, PhoneDataPayload.App app, String rotom, int cat) {}
    final List<Casilla> casillas = new ArrayList<>();
    static final String[][] ROTOM = {{"gtsApp", "GTS"}, {"wonderApp", "Prodigioso"}, {"unionApp", "Sala Unión"}, {"chatApp", "Chat Rotom"},
        {"pcApp", "PC"}, {"healApp", "Curación"}, {"itemfinderApp", "Buscaobjetos"}, {"portalfinderApp", "Portales"}, {"settingsApp", "Ajustes"}};
    int pagina = 0;
    static final String[] ICONO_CAT = {"cacerias", "crianza", "marcador", "poketienda", "quantumchat", "monturas", "recompensas"};

    static String nombreBonito(PhoneDataPayload.App a) {
        String n = a.label().getString();
        if (n.equals(a.id()) && !n.isEmpty()) n = Character.toUpperCase(n.charAt(0)) + n.substring(1);
        return n;
    }

    void dibujarInicio(DrawContext c, int mx, int my) {
        casillas.clear();
        int x = x0(), y = y0(), w = w(), h = h();
        // barra de categorías: iconos en cristal y el nombre de la categoría activa
        boolean rotom = tieneRotom(client);
        int nc = nCategorias() + (rotom ? 1 : 0);
        if (categoria >= nc) categoria = 0;
        // iconos de categorías en la esquina superior derecha de la pantalla, con margen
        String titulo = rotom && categoria == nc - 1 ? "Rotom" : nombreCat(categoria);
        int mxr = Math.max(6, (int) (10 * esc())), myr = Math.max(4, (int) (7 * esc()));
        int libre = w - 2 * mxr - textRenderer.getWidth(titulo) - 8;
        int cs = Math.max(12, Math.min(18, libre / nc - 3)), ic = cs - 2;
        int tx = x + w - mxr - nc * (cs + 3) + 3, ty = y + myr;
        for (int i = 0; i < nc; i++) {
            boolean esRotom = rotom && i == nc - 1;
            boolean sel = i == categoria, hov = mx >= tx && mx < tx + cs && my >= ty && my < ty + cs;
            c.fill(tx, ty, tx + cs, ty + cs, sel ? 0xE0FFFFFF : hov ? 0x90FFFFFF : 0x45FFFFFF);
            if (sel) c.fill(tx, ty + cs, tx + cs, ty + cs + 2, 0xFF1B6FD0);
            if (esRotom) c.drawTexture(net.minecraft.util.Identifier.of("cobblesafari", "textures/gui/rotomphone/rotomphone_gui_appicon_chatapp.png"), tx + 1, ty + 1, 0, 0, ic, ic, ic, ic);
            else Holo.icono(c, ICONO_CAT[Math.min(i, ICONO_CAT.length - 1)], tx + 1, ty + 1, ic);
            if (hov) c.drawTooltip(textRenderer, Text.literal(esRotom ? "Rotom" : nombreCat(i)), mx, my);
            casillas.add(new Casilla(tx, ty, cs, cs, null, null, i));
            tx += cs + 3;
        }
        int anchoTit = x + w - mxr - nc * (cs + 3) - 4 - (x + mxr);
        c.drawText(textRenderer, textRenderer.trimToWidth(titulo, Math.max(20, anchoTit)), x + mxr, y + myr + (cs - 8) / 2, 0xFFFFFF, true);
        ty += cs + 4;
        c.fill(x + mxr, ty, x + w - mxr, ty + 1, 0x80FFFFFF);
        ty -= 6;
        int gy = ty + 16, T = 42, L = 52, col = Math.max(1, w / L), filas = Math.max(1, (y + h - gy) / (T + 12));
        List<Object> items = new ArrayList<>();
        if (rotom && categoria == nc - 1) for (String[] r : ROTOM) items.add(r); else items.addAll(appsDe(categoria));
        int porPag = col * filas, pags = Math.max(1, (items.size() + porPag - 1) / porPag);
        if (pagina >= pags) pagina = pagina == 99 ? pags - 1 : 0;
        if (QuantumCore.APPS.isEmpty() && !(rotom && categoria == nc - 1)) { centro(c, "Sincronizando con el servidor...", gy + 30, 0xFFFFFF); return; }
        if (items.isEmpty()) { centro(c, "No hay aplicaciones en esta categoría.", gy + 30, 0xFFFFFF); return; }
        int ancho = col * L, bx0 = x + (w - ancho) / 2;
        for (int k = 0; k < porPag && pagina * porPag + k < items.size(); k++) {
            Object it = items.get(pagina * porPag + k);
            int bx = bx0 + (k % col) * L + (L - T) / 2, by = gy + (k / col) * (T + 12);
            boolean hov = mx >= bx && mx < bx + T && my >= by && my < by + T;
            PhoneDataPayload.App app = it instanceof PhoneDataPayload.App a ? a : null;
            boolean bloq = app != null && app.locked();
            // icono de cristal estilo Rotom
            c.fill(bx + 2, by, bx + T - 2, by + T, hov ? 0x90FFFFFF : 0x50FFFFFF);
            c.fill(bx, by + 2, bx + T, by + T - 2, hov ? 0x90FFFFFF : 0x50FFFFFF);
            c.fill(bx + 2, by + 2, bx + T - 2, by + T - 2, hov ? 0x50FFFFFF : 0x30FFFFFF);
            int lift = hov ? -1 : 0;
            String nombre;
            if (app != null) {
                nombre = nombreBonito(app);
                if (!Holo.icono(c, app.id(), bx + 5, by + 5 + lift, 32)) Holo.nucleo(c, bx + T / 2, by + T / 2, 9, 0xFF000000 | (app.color() & 0xFFFFFF));
                if (bloq) c.fill(bx + 2, by + 2, bx + T - 2, by + T - 2, 0x99102040);
                if (app.fresh()) c.fill(bx + T - 7, by + 1, bx + T - 1, by + 7, 0xFFFF5555);
            } else {
                String[] r = (String[]) it; nombre = r[1];
                c.drawTexture(net.minecraft.util.Identifier.of("cobblesafari", "textures/gui/rotomphone/rotomphone_gui_appicon_" + r[0].toLowerCase() + ".png"), bx - 1, by - 1 + lift, 0, 0, T + 2, T + 2, T + 2, T + 2);
            }
            String n = textRenderer.trimToWidth(nombre, L - 2);
            if (n.length() < nombre.length()) n = textRenderer.trimToWidth(nombre, L - 8) + "…";
            c.drawText(textRenderer, n, bx + T / 2 - textRenderer.getWidth(n) / 2, by + T + 2, bloq ? 0xAABBCC : 0xFFFFFF, true);
            casillas.add(new Casilla(bx, by, T, T, app, app == null ? ((String[]) it)[0] : null, -1));
            if (hov && app != null && !app.tooltip().isEmpty()) c.drawTooltip(textRenderer, app.tooltip(), mx, my);
        }
        if (pags > 1) {
            String pg = (pagina + 1) + "/" + pags;
            int py = y + h - 10;
            c.drawText(textRenderer, "◀", x + w / 2 - 30, py, 0xFFFFFF, true);
            c.drawText(textRenderer, pg, x + w / 2 - textRenderer.getWidth(pg) / 2, py, 0xFFFFFF, true);
            c.drawText(textRenderer, "▶", x + w / 2 + 24, py, 0xFFFFFF, true);
            casillas.add(new Casilla(x + w / 2 - 34, py - 2, 14, 12, null, "<", -2));
            casillas.add(new Casilla(x + w / 2 + 20, py - 2, 14, 12, null, ">", -2));
        }
    }

    /** Abre una app del RotomPhone de CobbleSafari: pide el teléfono al servidor y luego entra a la app. */
    static String ROTOM_PENDIENTE; static long ROTOM_HASTA;
    void abrirRotom(String app) {
        try {
            Class<?> k = Class.forName("maxigregrze.cobblesafari.network.OpenRotomPhoneRequestPayload");
            Object pl;
            try { pl = k.getDeclaredConstructor().newInstance(); }
            catch (NoSuchMethodException ex) { pl = k.getField("INSTANCE").get(null); }
            ClientPlayNetworking.send((net.minecraft.network.packet.CustomPayload) pl);
            ROTOM_PENDIENTE = app; ROTOM_HASTA = System.currentTimeMillis() + 3000;
            click();
        } catch (Throwable ex) {
            if (client.player != null) client.player.sendMessage(Text.literal("El RotomPhone no está disponible.").formatted(net.minecraft.util.Formatting.RED), true);
        }
    }

    /** Llamado cada tick: cuando el menú del Rotom se abre, entra a la app pedida. */
    static void tickRotom(MinecraftClient mc) {
        if (ROTOM_PENDIENTE == null) return;
        if (System.currentTimeMillis() > ROTOM_HASTA) { ROTOM_PENDIENTE = null; return; }
        var sc = mc.currentScreen;
        if (sc != null && sc.getClass().getSimpleName().equals("RotomPhoneMenuScreen")) {
            String app = ROTOM_PENDIENTE; ROTOM_PENDIENTE = null;
            try { var mt = sc.getClass().getDeclaredMethod("openApp", String.class); mt.setAccessible(true); mt.invoke(sc, app); } catch (Throwable ignored) {}
        }
    }

    void centro(DrawContext c, String s, int y, int col) { c.drawText(textRenderer, s, x0() + w() / 2 - textRenderer.getWidth(s) / 2, y, col, true); }

    // ---------- vistas del servidor ----------
    static void vista(PhoneViewPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var v = p.view();
        switch (v.mode()) {
            case CLOSE_PHONE -> { if (ACTUAL != null) ACTUAL.cerrar(); return; }
            case HOME -> { if (ACTUAL != null) ACTUAL.irInicio(); return; }
            case EXPECT_MENU -> { if (ACTUAL != null) ACTUAL.esperando = true; return; }
            default -> {}
        }
        if (ACTUAL == null || mc.currentScreen != ACTUAL) mc.setScreen(new CoreScreen());
        ACTUAL.mostrar(p);
    }

    void mostrar(PhoneViewPayload p) {
        appVista = p.appId(); token = p.token(); vista = p.view(); esperando = false;
        filas.clear(); accionCampo = null;
        for (Element e : vista.body()) aplanar(e, 0);
        for (Element e : vista.footer()) aplanar(e, 0);
        if (scroll > Math.max(0, filas.size() - 1)) scroll = 0;
        if (campo != null) { campo.visible = accionCampo != null; campo.setText(""); }
    }

    void aplanar(Element e, int n) {
        Text t = e.title() == null ? Text.empty() : e.title();
        switch (e.type()) {
            case SPACER, IMAGE, MAP -> {}
            case SECTION -> { if (!t.getString().isEmpty()) filas.add(new Fila(t, e.right(), 0xD8B8FF, null, n, -1, false)); }
            case PROGRESS -> filas.add(new Fila(t, e.right(), e.color(), e.action(), n, e.progress(), false));
            case INPUT -> { accionCampo = e.action(); filas.add(new Fila(t.getString().isEmpty() ? Text.literal(e.value() == null ? "Escribe abajo y pulsa Enter" : e.value()) : t, null, 0x9F8FC0, null, n, -1, false)); }
            case EMPTY -> filas.add(new Fila(t.getString().isEmpty() ? Text.literal("Sin contenido") : t, null, 0x77708A, null, n, -1, false));
            default -> {
                boolean accion = e.action() != null && !e.action().isEmpty();
                if (!t.getString().isEmpty()) filas.add(new Fila(t, e.badge() != null && !e.badge().getString().isEmpty() ? e.badge() : e.right(), 0xFFFFFF, accion ? e.action() : null, n, -1, accion));
                if (e.lines() != null) for (Text l : e.lines()) filas.add(new Fila(l, null, 0xBFB2D9, t.getString().isEmpty() && accion ? e.action() : null, n + 1, -1, false));
            }
        }
        if (e.children() != null) for (Element h : e.children()) aplanar(h, n + (e.type() == PhoneViewPayload.Type.SECTION ? 0 : 1));
    }

    int filasVisibles() { return (h() - 44 - (campo != null && campo.visible ? 22 : 0) - (vista.tabs().isEmpty() ? 0 : 16)) / 12; }

    void dibujarVista(DrawContext c, int mx, int my) {
        int x = x0(), y = y0(), w = w();
        boolean hv = mx >= x + 8 && mx < x + 22 && my >= y + 6 && my < y + 18;
        Holo.sprite(c, "volver", x + 8 + (hv ? -1 : 0), y + 6, 15, 13);
        
        c.drawText(textRenderer, vista.title(), x + 28, y + 3, 0xFFFFFF, true);
        if (vista.subtitle() != null) c.drawText(textRenderer, vista.subtitle(), x + 28, y + 14, 0xDDEEFF, true);
        int ty = y + 32;
        if (!vista.tabs().isEmpty()) {
            int tx = x + 10;
            for (var tab : vista.tabs()) {
                int tw = textRenderer.getWidth(tab.label()) + 10;
                boolean hov = mx >= tx && mx < tx + tw && my >= ty && my < ty + 13;
                Holo.sprite(c, tab.selected() ? "tab_sel" : hov ? "tab_hover" : "tab", tx, ty, tw, 13);
                c.drawText(textRenderer, tab.label(), tx + 5, ty + 3, 0xFFFFFF, false);
                tx += tw + 3;
            }
            ty += 16;
        }
        int vis = filasVisibles();
        c.fill(x, ty - 3, x + w, ty + vis * 12 + 3, 0x50102848);
        for (int i = 0; i < vis && scroll + i < filas.size(); i++) {
            Fila f = filas.get(scroll + i); int fy = ty + i * 12, fx = x + 12 + f.nivel() * 6;
            boolean hov = f.accion() != null && mx >= x + 8 && mx < x + w - 8 && my >= fy - 1 && my < fy + 11;
            if (hov) c.fill(x + 8, fy - 1, x + w - 8, fy + 11, 0x40B57BFF);
            if (f.accion() != null) Holo.nucleo(c, fx + 2, fy + 4, 2, ACENTO);
            int ancho = w - 30 - f.nivel() * 6 - (f.derecha() != null ? textRenderer.getWidth(f.derecha()) + 6 : 0);
            if (f.progreso() >= 0) {
                c.drawText(textRenderer, textRenderer.trimToWidth(f.texto(), ancho / 2).getString(), fx + 8, fy + 1, 0xFFFFFF, false);
                { int bw = w / 2 - 50; Holo.sprite(c, "barra", x + w / 2, fy + 1, bw, 8); int fw = (int) (bw * Math.max(0, Math.min(1, f.progreso()))); if (fw > 8) Holo.sprite(c, "barra_lleno", x + w / 2, fy + 1, fw, 8); }
            } else c.drawText(textRenderer, textRenderer.trimToWidth(f.texto(), ancho).getString(), fx + 8, fy + 1, f.color(), false);
            if (f.derecha() != null) c.drawText(textRenderer, f.derecha(), x + w - 12 - textRenderer.getWidth(f.derecha()), fy + 1, 0xFFD36B, false);
        }
        if (filas.size() > vis) {
            int bh = Math.max(10, vis * 12 * vis / filas.size()), by = ty + (vis * 12 - bh) * scroll / Math.max(1, filas.size() - vis);
            c.fill(x + w - 5, by, x + w - 3, by + bh, Holo.alpha(ACENTO, 0.7f));
        }
        if (vista.toast() != null && !vista.toast().getString().isEmpty()) centro(c, vista.toast().getString(), y + h() - 22, 0xFFE08A);
        if (esperando || vista.refreshing()) centro(c, "...", y + h() - 22, 0xFFFFFF);
    }

    // ---------- entrada ----------
    void enviarVista(String accion, String arg) {
        if (accion == null || appVista == null || !ClientPlayNetworking.canSend(PhoneViewActionPayload.ID)) return;
        ClientPlayNetworking.send(new PhoneViewActionPayload(appVista, token, accion, arg == null ? "" : arg));
        click();
    }
    /** Flecha atrás: en una subpantalla vuelve a la anterior; en la pantalla principal de la app, a la lista de apps. */
    void atras() {
        if (vista != null && vista.depth() > 0) { enviarVista("@back", ""); return; }
        enviarVista("@close", "");
        irInicio();
    }
    void irInicio() { vista = null; appVista = null; esperando = false; scroll = 0; filas.clear(); if (campo != null) { campo.visible = false; campo.setText(""); } }
    void click() { if (client != null && client.player != null) client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.6f); }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        int x = x0(), y = y0(), w = w();
        if (vista == null) {
            for (Casilla k : new ArrayList<>(casillas)) {
                if (mx < k.x() || mx >= k.x() + k.w() || my < k.y() || my >= k.y() + k.h()) continue;
                if (k.cat() >= 0) { categoria = k.cat(); pagina = 0; click(); return true; }
                if (k.cat() == -2) { pagina += k.rotom().equals(">") ? 1 : -1; if (pagina < 0) pagina = 99; click(); return true; }
                if (k.rotom() != null) { cerrar(); abrirRotom(k.rotom()); return true; }
                PhoneDataPayload.App app = k.app();
                if (app.locked()) return true;
                if (ClientPlayNetworking.canSend(PhoneActionPayload.ID)) ClientPlayNetworking.send(new PhoneActionPayload(PhoneActionPayload.Action.OPEN, app.id()));
                click(); esperando = true;
                if (app.closePhone() || !app.nativeView()) cerrar();
                return true;
            }
            return false;
        }
        if (mx >= x + 8 && mx < x + 22 && my >= y + 6 && my < y + 18) { atras(); return true; }
        int ty = y + 32;
        if (!vista.tabs().isEmpty()) {
            int tx = x + 10;
            for (var tab : vista.tabs()) {
                int tw = textRenderer.getWidth(tab.label()) + 10;
                if (mx >= tx && mx < tx + tw && my >= ty && my < ty + 13) { enviarVista(tab.action(), ""); return true; }
                tx += tw + 3;
            }
            ty += 16;
        }
        int i = (int) ((my - ty + 1) / 12);
        if (i >= 0 && i < filasVisibles() && scroll + i < filas.size() && mx >= x + 8 && mx < x + w - 8) {
            Fila f = filas.get(scroll + i);
            if (f.accion() != null) {
                if (b == 1 && ClientPlayNetworking.canSend(PhoneViewLongActionPayload.ID)) { ClientPlayNetworking.send(new PhoneViewLongActionPayload(appVista, token, f.accion(), "")); click(); }
                else enviarVista(f.accion(), "");
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (vista != null) scroll = Math.max(0, Math.min(Math.max(0, filas.size() - filasVisibles()), scroll - (int) Math.signum(v) * 2));
        return true;
    }

    @Override public boolean keyPressed(int k, int s, int m) {
        if (campo != null && campo.visible && campo.isFocused() && (k == 257 || k == 335)) { enviarVista(accionCampo, campo.getText()); campo.setText(""); return true; }
        if (campo != null && campo.isFocused() && k != 256) return super.keyPressed(k, s, m);
        if (QuantumCore.TECLA.matchesKey(k, s) || k == 256) {
            if (vista != null && k == 256) { enviarVista("@close", ""); }
            cerrar(); return true;
        }
        return super.keyPressed(k, s, m);
    }

    void cerrar() { if (cerrando < 0) { cerrando = System.currentTimeMillis(); if (client != null && client.player != null) client.player.playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.3f, 1.9f); } }

    @Override public void close() { cerrar(); }

    @Override public void removed() {
        if (ACTUAL == this) ACTUAL = null;
        if (ClientPlayNetworking.canSend(PhoneStatePayload.ID)) ClientPlayNetworking.send(new PhoneStatePayload(false));
    }

    @Override public boolean shouldPause() { return false; }
}
