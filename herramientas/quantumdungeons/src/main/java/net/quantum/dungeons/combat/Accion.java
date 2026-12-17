package net.quantum.dungeons.combat;

import net.quantum.dungeons.core.Rf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Conversión de un movimiento de Cobblemon a una acción en tiempo real. */
public record Accion(String nombre, String tipo, Forma forma, double poder, double alcance, double area, int recarga) {
    public enum Forma { MELEE, EMBESTIDA, PROYECTIL, LASER, AREA, ESCUDO, CURAR, POTENCIAR }

    static final Set<String> DASH = Set.of("quickattack", "extremespeed", "aquajet", "machpunch", "bulletpunch", "iceshard", "shadowsneak",
        "accelerock", "flamecharge", "uturn", "flareblitz", "volttackle", "bravebird", "wildcharge", "headsmash", "takedown", "doubleedge", "outrage");
    static final Set<String> AREA_FIS = Set.of("earthquake", "bulldoze", "magnitude", "stomp", "stompingtantrum", "rockslide", "precipiceblades",
        "highhorsepower", "surf", "muddywater", "explosion", "selfdestruct");
    static final Set<String> AREA_ESP = Set.of("surf", "blizzard", "discharge", "heatwave", "hypervoice", "boomburst", "sludgewave", "lavaplume",
        "petalblizzard", "icywind", "earthpower", "eruption", "waterspout", "originpulse", "dazzlinggleam", "snarl", "bugbuzz", "overheat");
    static final Set<String> RAYO = Set.of("hyperbeam", "solarbeam", "flashcannon", "aurorabeam", "psybeam", "signalbeam", "icebeam", "thunderbolt",
        "dragonpulse", "thunder", "chargebeam", "photongeyser", "prismaticlaser", "moongeistbeam", "dynamaxcannon", "spacialrend", "roaroftime");
    static final Set<String> PROTEGER = Set.of("protect", "detect", "kingsshield", "spikyshield", "banefulbunker", "obstruct", "silktrap", "endure", "reflect", "lightscreen");
    static final Set<String> CURA = Set.of("recover", "roost", "softboiled", "synthesis", "moonlight", "morningsun", "rest", "slackoff", "milkdrink",
        "wish", "healorder", "shoreup", "lifedew", "junglehealing", "strengthsap", "aquaring", "ingrain");

    /** Acción a partir de un objeto Move de Cobblemon (por reflexión para tolerar cambios de API). */
    public static Accion de(Object move) {
        Object tpl = Rf.call(move, "getTemplate");
        String nombre = Rf.str(move, "getName", Rf.str(tpl, "getName", "tackle")).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        Object tipoObj = Rf.call(tpl, "getElementalType");
        if (tipoObj == null) tipoObj = Rf.call(move, "getType");
        String tipo = Rf.str(tipoObj, "getName", "normal").toLowerCase(Locale.ROOT);
        Object cat = Rf.call(tpl, "getDamageCategory");
        if (cat == null) cat = Rf.call(move, "getDamageCategory");
        String categoria = Rf.str(cat, "getName", cat == null ? "physical" : cat.toString()).toLowerCase(Locale.ROOT);
        double poder = Rf.num(tpl, "getPower", Rf.num(move, "getPower", 60));
        return convertir(nombre, tipo, categoria, poder);
    }

    public static Accion convertir(String nombre, String tipo, String categoria, double poder) {
        if (poder <= 0) poder = 60;
        if (categoria.contains("status")) {
            if (PROTEGER.contains(nombre)) return new Accion(nombre, tipo, Forma.ESCUDO, 0, 0, 0, 160);
            if (CURA.contains(nombre)) return new Accion(nombre, tipo, Forma.CURAR, 25, 0, 0, 200);
            return new Accion(nombre, tipo, Forma.POTENCIAR, 0, 0, 0, 200);
        }
        boolean fisico = categoria.contains("physical");
        int rec = (int) Math.max(20, Math.min(80, 15 + poder / 3));
        if (fisico) {
            if (AREA_FIS.contains(nombre)) return new Accion(nombre, tipo, Forma.AREA, poder, 0, 4.5, rec + 20);
            if (DASH.contains(nombre)) return new Accion(nombre, tipo, Forma.EMBESTIDA, poder, 8, 1.5, rec);
            return new Accion(nombre, tipo, Forma.MELEE, poder, 3.5, 1.2, rec);
        }
        if (AREA_ESP.contains(nombre)) return new Accion(nombre, tipo, Forma.AREA, poder, 0, 5, rec + 20);
        if (RAYO.contains(nombre)) return new Accion(nombre, tipo, Forma.LASER, poder, 16, 1.2, rec + 10);
        return new Accion(nombre, tipo, Forma.PROYECTIL, poder, 18, 1.4, rec);
    }

    /** Acciones de todo el moveset; si no hay ninguna utilizable, un placaje. */
    public static List<Accion> deMoveset(Object pokemon) {
        List<Accion> out = new ArrayList<>();
        try {
            Object ms = Rf.call(pokemon, "getMoveSet");
            Object lista = Rf.call(ms, "getMoves");
            if (lista instanceof Iterable<?> it) for (Object m : it) if (m != null) out.add(de(m));
        } catch (Throwable ignored) {}
        if (out.stream().noneMatch(a -> a.poder() > 0)) out.add(convertir("tackle", "normal", "physical", 40));
        return out;
    }
}
