package net.quantum.dungeons.reward;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.util.*;

/**
 * Reliquias: equipo de mazmorra que vive en el perfil (no es un objeto del inventario,
 * así no se puede tirar, duplicar ni perder). Se equipa una y sus afijos solo cuentan dentro de la mazmorra.
 */
public final class Reliquias {
    public static class Reliquia {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public String nombre, rareza, base;
        public Map<String, Double> afijos = new LinkedHashMap<>();
        public int mejoras;
    }
    public record Rareza(String id, String nombre, String color, int peso, int afijos, double fuerza, int valor) {}
    public static final List<Rareza> RAREZAS = List.of(
        new Rareza("comun", "Común", "§f", 500, 1, 1.0, 10),
        new Rareza("poco_comun", "Poco común", "§a", 260, 1, 1.4, 20),
        new Rareza("raro", "Raro", "§9", 140, 2, 1.8, 40),
        new Rareza("epico", "Épico", "§5", 60, 2, 2.4, 80),
        new Rareza("legendario", "Legendario", "§6", 25, 3, 3.0, 160),
        new Rareza("mitico", "Mítico", "§d", 10, 3, 3.8, 320),
        new Rareza("cuantico", "Cuántico", "§b§l", 3, 4, 4.8, 640));
    /** afijo -> {valor base, nombre} */
    static final Map<String, String> AFIJOS = new LinkedHashMap<>();
    static final Map<String, Double> BASE = new HashMap<>();
    static {
        af("danio", "Daño", 0.02); af("defensa", "Defensa", 0.02); af("critico", "Prob. de crítico", 0.01);
        af("vida", "Regeneración", 0.02); af("esencia", "Esencia extra", 0.03); af("aliado", "Daño de tu Pokémon", 0.025);
    }
    static void af(String id, String n, double b) { AFIJOS.put(id, n); BASE.put(id, b); }
    static final String[][] BASES = {
        {"amuleto", "Amuleto"}, {"anillo", "Anillo"}, {"talisman", "Talismán"}, {"emblema", "Emblema"}, {"orbe", "Orbe"}};
    static final String[] TEMAS = {"del Vacío", "de la Tormenta", "Ígneo", "Abisal", "del Bosque Antiguo", "Espectral", "Cristalino", "del Dragón", "Cuántico"};

    public static Rareza rareza(String id) { for (Rareza r : RAREZAS) if (r.id().equals(id)) return r; return RAREZAS.get(0); }
    public static Item icono(Reliquia r) {
        return switch (r.base) { case "anillo" -> Items.GOLD_NUGGET; case "talisman" -> Items.TOTEM_OF_UNDYING; case "emblema" -> Items.SHIELD; case "orbe" -> Items.HEART_OF_THE_SEA; default -> Items.AMETHYST_SHARD; };
    }

    public static Reliquia generar(Random rnd, double suerte) {
        int total = 0; for (Rareza r : RAREZAS) total += r.id().equals("comun") ? r.peso() : (int) (r.peso() * suerte);
        int x = rnd.nextInt(Math.max(1, total)); Rareza ra = RAREZAS.get(0);
        for (Rareza r : RAREZAS) { x -= r.id().equals("comun") ? r.peso() : (int) (r.peso() * suerte); if (x < 0) { ra = r; break; } }
        Reliquia re = new Reliquia();
        String[] b = BASES[rnd.nextInt(BASES.length)];
        re.base = b[0]; re.rareza = ra.id();
        re.nombre = b[1] + " " + TEMAS[rnd.nextInt(TEMAS.length)];
        List<String> ids = new ArrayList<>(AFIJOS.keySet()); Collections.shuffle(ids, rnd);
        for (int i = 0; i < Math.min(ra.afijos(), ids.size()); i++)
            re.afijos.put(ids.get(i), Math.round(BASE.get(ids.get(i)) * ra.fuerza() * (0.8 + rnd.nextDouble() * 0.4) * 1000) / 1000.0);
        return re;
    }

    public static double valor(Reliquia r, String afijo) { return r == null ? 0 : r.afijos.getOrDefault(afijo, 0.0) * (1 + r.mejoras * 0.1); }
    public static Reliquia equipada(Perfil pf) {
        for (Reliquia r : pf.reliquias) if (r.id.equals(pf.reliquiaEquipada)) return r;
        return null;
    }
    public static double bono(UUID u, String afijo) {
        // Reliquias retiradas en el sistema RPG (se compensaron con esencias): ya no dan bonificaciones.
        return 0;
    }

    public static String[] lore(Reliquia r, boolean equipada) {
        Rareza ra = rareza(r.rareza);
        List<String> l = new ArrayList<>();
        l.add(ra.color() + ra.nombre() + (r.mejoras > 0 ? " §e+" + r.mejoras : ""));
        for (var e : r.afijos.entrySet()) l.add("§7" + AFIJOS.get(e.getKey()) + ": §a+" + String.format("%.1f", valor(r, e.getKey()) * 100) + "%");
        l.add("");
        l.add(equipada ? "§a✔ Equipada" : "§eClic izquierdo: equipar");
        l.add("§7Shift + clic izq.: §bmejorar §8(" + costoMejora(r) + " Esencia)");
        l.add("§7Clic derecho: §creciclar §8(+" + ra.valor() * (1 + r.mejoras) + " Esencia)");
        return l.toArray(new String[0]);
    }
    public static int costoMejora(Reliquia r) { return rareza(r.rareza).valor() * (r.mejoras + 1); }

    /** Al ganar: probabilidad de reliquia según rango y dificultad. */
    public static void premio(ServerPlayerEntity p, Perfil pf, String rango, double botin, boolean master) {
        double prob = switch (rango) { case "S+" -> 0.8; case "S" -> 0.6; case "A" -> 0.4; case "B" -> 0.25; default -> 0.12; } * Math.min(2, botin) * (master ? 1.5 : 1);
        Random rnd = new Random();
        if (rnd.nextDouble() > prob) return;
        if (pf.reliquias.size() >= 27) { Txt.msg(p, "&c" + Txt.CRUZ + " Tu colección de reliquias está llena (27). Recicla alguna en /dungeons."); return; }
        Reliquia r = generar(rnd, botin * (master ? 1.5 : 1) * (rango.startsWith("S") ? 1.5 : 1));
        pf.reliquias.add(r);
        Rareza ra = rareza(r.rareza);
        Txt.msg(p, "&6" + Txt.REGALO + " ¡Reliquia nueva! " + ra.color() + r.nombre + " §8(" + ra.color() + ra.nombre() + "§8) &7· míralas en tu Perfil.");
        if (RAREZAS.indexOf(ra) >= 4) for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList())
            Txt.msg(o, "&6" + Txt.ESTRELLA + " &f" + p.getGameProfile().getName() + " &7consiguió " + ra.color() + r.nombre + " &7en las mazmorras.");
    }
}
