package net.quantum.dungeons.reward;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.quantum.dungeons.core.Cfg;

import java.util.*;

/** Tabla de botín configurable (config/quantumdungeons/loot.json). */
public final class Botin {
    private Botin() {}
    public static class Entrada { public String item; public int min = 1, max = 1, peso = 10; public String rangoMinimo = "D"; public boolean soloMaster;
        public Entrada() {} Entrada(String i, int mi, int ma, int p, String r) { item = i; min = mi; max = ma; peso = p; rangoMinimo = r; } }
    public static class Tabla { public Map<String, Integer> tiradas = new LinkedHashMap<>(); public Map<String, Integer> esencia = new LinkedHashMap<>(); public List<Entrada> objetos = new ArrayList<>(); }
    public static Tabla T = new Tabla();
    static final List<String> ORDEN = List.of("D", "C", "B", "A", "S", "S+");

    public static void cargar() {
        Tabla d = new Tabla();
        String[] r = {"D", "C", "B", "A", "S", "S+"}; int[] t = {1, 1, 2, 3, 4, 5}; int[] e = {5, 10, 20, 35, 55, 80};
        for (int i = 0; i < r.length; i++) { d.tiradas.put(r[i], t[i]); d.esencia.put(r[i], e[i]); }
        d.objetos.addAll(List.of(
            new Entrada("cobblemon:poke_ball", 3, 6, 30, "D"), new Entrada("cobblemon:great_ball", 2, 4, 25, "C"), new Entrada("cobblemon:ultra_ball", 2, 4, 18, "B"),
            new Entrada("cobblemon:exp_candy_m", 1, 3, 20, "C"), new Entrada("cobblemon:exp_candy_l", 1, 2, 14, "B"), new Entrada("cobblemon:rare_candy", 1, 2, 12, "A"),
            new Entrada("cobblemon:ability_capsule", 1, 1, 5, "A"), new Entrada("cobblemon:bottle_cap", 1, 1, 6, "A"), new Entrada("cobblemon:gold_bottle_cap", 1, 1, 2, "S"),
            new Entrada("cobblemon:ability_patch", 1, 1, 2, "S"), new Entrada("cobblemon:master_ball", 1, 1, 1, "S+"), new Entrada("minecraft:golden_apple", 1, 2, 10, "C"),
            new Entrada("minecraft:diamond", 1, 3, 8, "B"), new Entrada("minecraft:netherite_scrap", 1, 1, 2, "S")));
        T = Cfg.leer(Cfg.DIR.resolve("loot.json"), Tabla.class, d);
    }
    static boolean alcanza(String rango, String minimo) { return ORDEN.indexOf(rango) >= Math.max(0, ORDEN.indexOf(minimo)); }

    /** Tira el botín de un rango. El multiplicador sube cantidades (Master, primera vez). */
    public static List<ItemStack> tirar(String rango, boolean master, double mult) {
        List<Entrada> ok = new ArrayList<>();
        for (Entrada e : T.objetos) if (alcanza(rango, e.rangoMinimo) && (!e.soloMaster || master)) ok.add(e);
        List<ItemStack> out = new ArrayList<>();
        if (ok.isEmpty()) return out;
        Random r = new Random();
        int tiradas = T.tiradas.getOrDefault(rango, 1) + (master ? 1 : 0);
        int total = 0; for (Entrada e : ok) total += Math.max(1, e.peso);
        for (int i = 0; i < tiradas; i++) {
            int x = r.nextInt(total);
            for (Entrada e : ok) {
                x -= Math.max(1, e.peso);
                if (x >= 0) continue;
                Identifier id = Identifier.tryParse(e.item);
                Item it = id == null ? null : Registries.ITEM.get(id);
                if (it == null || it == net.minecraft.item.Items.AIR) break;
                int n = (int) Math.max(1, Math.round((e.min + r.nextInt(Math.max(1, e.max - e.min + 1))) * mult));
                out.add(new ItemStack(it, Math.min(64, n)));
                break;
            }
        }
        return out;
    }
    public static int esencia(String rango, boolean master) { return (int) (T.esencia.getOrDefault(rango, 5) * (master ? 2 : 1)); }
}
