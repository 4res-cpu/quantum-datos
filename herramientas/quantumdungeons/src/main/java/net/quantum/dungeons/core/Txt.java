package net.quantum.dungeons.core;

import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

/** Mensajes con la identidad de Quantum (iconos del pack en la fuente por defecto). */
public final class Txt {
    private Txt() {}
    public static final String ESPADAS = "", CHECK = "", CRUZ = "", RELOJ = "", TROFEO = "", ESTRELLA = "",
        REGALO = "", CORAZON = "", ESCUDO = "", COFRE = "", LUPA = "", CRISTAL = "", LLAVE = "",
        JEFE = "", BOMBA = "", LIBRO = "", ENGRANAJE = "", FLECHA = "", TP = "";
    public static final String P = "§f" + JEFE + " §5§lMazmorras §8» §7";

    public static MutableText t(String s) { return Text.literal(s.replace('&', '§')); }
    public static void msg(ServerPlayerEntity p, String s) { p.sendMessage(t(P + s), false); }
    public static void raw(ServerPlayerEntity p, String s) { p.sendMessage(t(s), false); }
    public static void bar(ServerPlayerEntity p, String s) { p.sendMessage(t(s), true); }
    public static void title(ServerPlayerEntity p, String t, String sub, int stay) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(5, stay, 10));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(t(sub)));
        p.networkHandler.sendPacket(new TitleS2CPacket(t(t)));
    }
    public static MutableText boton(String label, String cmd, String hover) {
        return t(label).styled(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, t(hover))));
    }
}
