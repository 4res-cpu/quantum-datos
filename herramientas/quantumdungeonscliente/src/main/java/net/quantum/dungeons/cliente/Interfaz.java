package net.quantum.dungeons.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Dibujo de la interfaz: paneles con borde (9 cortes) de Kenney, HUD de la expedición y minimapa. */
public final class Interfaz {
    private Interfaz() {}
    public static final Identifier PANEL = Identifier.of("quantumdungeonscliente", "textures/gui/panel.png");
    public static final Identifier HUD = Identifier.of("quantumdungeonscliente", "textures/gui/hud.png");
    public static final Identifier ANILLO = Identifier.of("quantumdungeonscliente", "textures/gui/anillo.png");
    public static final Identifier TITULO = Identifier.of("quantumdungeonscliente", "textures/gui/titulo.png");

    /** Panel escalable: esquinas fijas de b píxeles, bordes y centro estirados (textura de 64x64). */
    public static void panel(DrawContext c, Identifier t, int x, int y, int w, int h, int b) {
        int T = 64, m = T - 2 * b;
        c.drawTexture(t, x, y, b, b, 0, 0, b, b, T, T);
        c.drawTexture(t, x + w - b, y, b, b, T - b, 0, b, b, T, T);
        c.drawTexture(t, x, y + h - b, b, b, 0, T - b, b, b, T, T);
        c.drawTexture(t, x + w - b, y + h - b, b, b, T - b, T - b, b, b, T, T);
        c.drawTexture(t, x + b, y, w - 2 * b, b, b, 0, m, b, T, T);
        c.drawTexture(t, x + b, y + h - b, w - 2 * b, b, b, T - b, m, b, T, T);
        c.drawTexture(t, x, y + b, b, h - 2 * b, 0, b, b, m, T, T);
        c.drawTexture(t, x + w - b, y + b, b, h - 2 * b, T - b, b, b, m, T, T);
        c.drawTexture(t, x + b, y + b, w - 2 * b, h - 2 * b, b, b, m, m, T, T);
    }
    static String s(JsonObject o, String k, String d) { JsonElement e = o.get(k); return e == null || e.isJsonNull() ? d : e.getAsString(); }
    static double n(JsonObject o, String k) { JsonElement e = o.get(k); return e == null || e.isJsonNull() ? 0 : e.getAsDouble(); }
    static void barra(DrawContext c, int x, int y, int w, double v, double max, int color) {
        c.fill(x, y, x + w, y + 4, 0xAA000000);
        int f = (int) Math.round(w * Math.max(0, Math.min(1, max <= 0 ? 0 : v / max)));
        c.fill(x, y, x + f, y + 4, color);
        c.fill(x, y, x + f, y + 1, 0x55FFFFFF);
    }

    public static void dibujarHud(DrawContext c, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!ClienteMazmorras.activo() || mc.options.hudHidden || mc.player == null) return;
        JsonObject h = ClienteMazmorras.hud;
        TextRenderer tr = mc.textRenderer;
        java.util.List<String> l = new java.util.ArrayList<>();
        String piso = s(h, "piso", "");
        l.add("§b§l" + piso);
        l.add(s(h, "colorDif", "§7") + s(h, "dificultad", "") + " §8· §f " + s(h, "tiempo", ""));
        l.add("§b " + (int) n(h, "secretos") + "/" + (int) n(h, "totalSecretos") + " §8· §7Rango " + s(h, "colorRango", "§7") + "§l" + s(h, "rango", "D") + " §7" + (int) n(h, "puntos"));
        String bend = s(h, "bendiciones", "");
        if (!bend.isEmpty()) l.add(bend);
        double h1 = n(h, "hab1"), h2 = n(h, "hab2");
        if (h.has("final") && h.get("final").getAsBoolean()) l.add("§eExpedición terminada");
        else {
            // Z, X y G se ven como iconos junto a la barra rápida (HudHabilidades)
            if (h.has("mana")) l.add("§bManá §f" + (int)n(h,"mana") + "/" + (int)n(h,"manaMax"));
        }
        boolean al = h.has("aliado");
        JsonArray eq = h.has("equipo") ? h.getAsJsonArray("equipo") : new JsonArray();
        int w = 0;
        for (String t : l) w = Math.max(w, tr.getWidth(Text.literal(t)));
        if (al) w = Math.max(w, tr.getWidth(Text.literal("⚔ " + s(h, "aliado", "") + " 999/999")));
        w = Math.max(110, w) + 14;
        int alto = 12 + l.size() * 10 + (al ? 16 : 0) + eq.size() * 10;
        int x = 4, y = Math.max(4, c.getScaledWindowHeight() / 2 - alto / 2 - 10);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 0.85f);
        panel(c, HUD, x, y, w, alto, 6);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        int ty = y + 6;
        for (String t : l) { c.drawTextWithShadow(tr, Text.literal(t), x + 7, ty, 0xFFFFFF); ty += 10; }
        if (al) {
            String rol = s(h, "aliadoRol", "melee");
            String ic = switch (rol) { case "sanador" -> "§a❤"; case "protector" -> "§9⛨"; case "distancia" -> "§d✦"; default -> "§c⚔"; };
            c.drawTextWithShadow(tr, Text.literal(ic + " §b" + s(h, "aliado", "") + " §7" + (int) n(h, "aliadoHp")), x + 7, ty, 0xFFFFFF); ty += 10;
            barra(c, x + 7, ty, w - 14, n(h, "aliadoHp"), n(h, "aliadoMax"), 0xFF4FD8FF); ty += 6;
        }
        for (JsonElement e : eq) {
            JsonObject m = e.getAsJsonObject();
            boolean f = m.get("f").getAsBoolean();
            String nom = s(m, "n", "");
            c.drawTextWithShadow(tr, Text.literal((f ? "§8☠ " : "§f") + nom), x + 7, ty, 0xFFFFFF);
            int bx = x + 9 + Math.min(70, tr.getWidth(nom) + 4);
            barra(c, bx, ty + 2, x + w - 7 - bx, f ? 0 : n(m, "hp"), n(m, "max"), 0xFFE04848);
            ty += 10;
        }
        HudHabilidades.dibujar(c, mc, h);
        dibujarMapa(c, mc);
    }

    static void dibujarMapa(DrawContext c, MinecraftClient mc) {
        if (!ClienteMazmorras.mapaActivo()) return;
        JsonObject mp = ClienteMazmorras.mapa;
        if (mp == null || !mp.has("salas")) return;
        JsonArray ss = mp.getAsJsonArray("salas");
        if (ss == null || ss.isEmpty()) return;
        int tam = Math.min(142, Math.min(c.getScaledWindowWidth()/3, c.getScaledWindowHeight()/2));
        if (tam < 70) return;
        int x0 = c.getScaledWindowWidth() - tam - 5, y0 = 6;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (JsonElement e : ss) {
            JsonObject o = e.getAsJsonObject(); int gx=(int)n(o,"x"), gz=(int)n(o,"z");
            minX=Math.min(minX,gx); maxX=Math.max(maxX,gx); minZ=Math.min(minZ,gz); maxZ=Math.max(maxZ,gz);
        }
        if (mp.has("minX") && mp.has("maxX") && mp.has("minZ") && mp.has("maxZ")) {
            minX=(int)n(mp,"minX"); maxX=(int)n(mp,"maxX"); minZ=(int)n(mp,"minZ"); maxZ=(int)n(mp,"maxZ");
        }
        if (minX>maxX || minZ>maxZ) return;
        double unit=Math.min(25.0, (tam-20.0)/Math.max(maxX-minX+1,maxZ-minZ+1));
        int ox=x0+tam/2-(int)Math.round((maxX-minX+1)*unit/2);
        int oz=y0+10+(tam-20)/2-(int)Math.round((maxZ-minZ+1)*unit/2);
        c.fill(x0,y0,x0+tam,y0+tam,0xE6122028);
        c.fill(x0,y0,x0+tam,y0+1,0xFF3BD7C2);
        c.fill(x0,y0+tam-1,x0+tam,y0+tam,0xFF326675);
        c.fill(x0,y0,x0+1,y0+tam,0xFF326675); c.fill(x0+tam-1,y0,x0+tam,y0+tam,0xFF326675);
        c.drawCenteredTextWithShadow(mc.textRenderer, Text.literal("MAZMORRA"), x0+tam/2,y0+3,0xBDE7E4);
        // Conectores: sólo los pasajes conocidos.
        for (JsonElement e : ss) {
            JsonObject o=e.getAsJsonObject(); JsonArray vs=o.getAsJsonArray("v");
            if(vs==null) continue;
            int ax=ox+(int)Math.round((n(o,"x")-minX+.5)*unit), az=oz+(int)Math.round((n(o,"z")-minZ+.5)*unit);
            for(int i=0;i+1<vs.size();i+=2) {
                int bx=ox+(int)Math.round((vs.get(i).getAsInt()-minX+.5)*unit), bz=oz+(int)Math.round((vs.get(i+1).getAsInt()-minZ+.5)*unit);
                c.fill(Math.min(ax,bx)-2,Math.min(az,bz)-2,Math.max(ax,bx)+2,Math.max(az,bz)+2,0xFF64848B);
            }
        }
        for (JsonElement e : ss) {
            JsonObject o=e.getAsJsonObject();
            String tipo=s(o,"t","COMBATE"), estado=s(o,"e","DESCUBIERTA");
            boolean limpia=estado.equals("LIMPIA"), activa=estado.equals("ACTIVA");
            int px=ox+(int)Math.round((n(o,"x")-minX)*unit)+2, pz=oz+(int)Math.round((n(o,"z")-minZ)*unit)+2;
            int lado=Math.max(3,(int)Math.floor(unit)-4);
            int tipoCol=switch(tipo) {
                case "ENTRADA"->0xFFB8F4FF; case "PUZLE"->0xFFFFCE67; case "SECRETO"->0xFF5AC8F0;
                case "MINIBOSS"->0xFFF09A3A; case "GUARDIAN"->0xFFD26A48; case "JEFE"->0xFFEF5252; default->0xFFD1D8DD;
            };
            int col=limpia?0xFF216447:activa?0xFF825725:0xFF344851;
            int borde=limpia?0xFF66E9A4:activa?0xFFFFC56D:0xFFA9BDC2;
            c.fill(px,pz,px+lado,pz+lado,borde);
            if(lado>=5) c.fill(px+1,pz+1,px+lado-1,pz+lado-1,col);
            int cx=px+lado/2, cz=pz+lado/2;
            if(limpia && lado>=8) {
                // Marca de verificación dibujada como píxeles, no depende de la fuente del pack.
                c.fill(cx-3,cz,cx-1,cz+2,0xFFE3FFE7);
                c.fill(cx-1,cz+1,cx+1,cz+3,0xFFE3FFE7);
                c.fill(cx+1,cz-1,cx+3,cz+1,0xFFE3FFE7);
                c.fill(cx+2,cz-3,cx+4,cz-1,0xFFE3FFE7);
            } else if (lado>=10) {
                String simbolo=activa?"!":switch(tipo){case "JEFE"->"J";case "MINIBOSS"->"M";case "GUARDIAN"->"G";case "PUZLE"->"?";case "SECRETO"->"+"; default->"·";};
                c.drawCenteredTextWithShadow(mc.textRenderer,Text.literal(simbolo),cx,cz-4,tipoCol&0xFFFFFF);
            }
            if(limpia && n(o,"st")>0 && lado>=9) {
                int hallados=(int)n(o,"sh"), total=(int)n(o,"st");
                c.fill(px+1,pz+lado-2,px+lado-1,pz+lado-1,0xFF193D35);
                c.fill(px+1,pz+lado-2,px+1+(int)Math.round((lado-2)*Math.min(1,hallados/(double)total)),pz+lado-1,0xFFFFD366);
            }
        }
        if(mp.has("jugadores")) for(JsonElement e:mp.getAsJsonArray("jugadores")) {
            JsonObject o=e.getAsJsonObject();
            int px=ox+(int)Math.round((n(o,"x")-minX)*unit),pz=oz+(int)Math.round((n(o,"z")-minZ)*unit);
            if(px<x0+2 || px>x0+tam-2 || pz<y0+11 || pz>y0+tam-2) continue;
            boolean yo=o.has("yo")&&o.get("yo").getAsBoolean(), fantasma=o.has("f")&&o.get("f").getAsBoolean();
            int color=fantasma?0xFFB3BBBB:yo?0xFFFFE67D:0xFF56DFFF;
            c.fill(px-2,pz-2,px+3,pz+3,0xFF0B151A); c.fill(px-1,pz-1,px+2,pz+2,color);
            if(yo) {
                double a=Math.toRadians(n(o,"yaw"));
                int dx=(int)Math.round(-Math.sin(a)*4),dz=(int)Math.round(Math.cos(a)*4);
                c.fill(px+dx-1,pz+dz-1,px+dx+2,pz+dz+2,color);
            }
        }
    }
}
