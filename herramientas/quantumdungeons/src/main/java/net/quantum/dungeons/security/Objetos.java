package net.quantum.dungeons.security;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.core.Txt;

import java.util.ArrayList;
import java.util.List;

/** Objetos que solo existen dentro de la mazmorra: se marcan y se retiran al salir (no pueden sacarse al survival). */
public final class Objetos {
    private Objetos() {}
    public static final String KEY = "quantumdungeons";

    public static ItemStack crear(Item it, String tipo, String nombre, String... lore) {
        ItemStack s = new ItemStack(it);
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r" + nombre));
        List<Text> l = new ArrayList<>();
        for (String x : lore) l.add(Txt.t("§r" + x));
        l.add(Txt.t("§r§8Objeto de mazmorra · se retira al salir"));
        s.set(DataComponentTypes.LORE, new LoreComponent(l));
        NbtCompound n = new NbtCompound(); n.putString(KEY, tipo);
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
        return s;
    }
    public static String tipo(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null) return null;
        NbtCompound n = c.copyNbt();
        return n.contains(KEY) ? n.getString(KEY) : null;
    }
    /** Arma de clase con modelo propio (pack Quantum, custom_model_data 72001-72005) y estadísticas fijas. */
    public static ItemStack arma(Clases.Def c) {
        Item it; int cmd; double dano, vel;
        switch (c.id) {
            case "mago" -> { it = Items.BLAZE_ROD; cmd = 72002; dano = 3; vel = -2.0; }
            case "arquero" -> { it = Items.BOW; cmd = 72003; dano = 2; vel = -2.0; }
            case "tanque" -> { it = Items.NETHERITE_AXE; cmd = 72004; dano = 7; vel = -3.0; }
            case "sanador" -> { it = Items.GOLDEN_HOE; cmd = 72005; dano = 4; vel = -2.2; }
            default -> { it = Items.NETHERITE_SWORD; cmd = 72001; dano = 9; vel = -2.4; }
        }
        String nombre = switch (c.id) { case "mago" -> "Báculo del Vacío"; case "arquero" -> "Arco de Tormenta"; case "tanque" -> "Lanza Ígnea"; case "sanador" -> "Espada del Árbol Vital"; default -> "Espada del Gladiador"; };
        ItemStack s = crear(it, c.id.equals("arquero") ? "arco" : "nucleo", c.color + "§l" + nombre,
            c.id.equals("arquero") ? "§7Dispara normalmente. Habilidades con el §dNúcleo§7." : "§7Clic derecho: §f" + c.activa,
            c.id.equals("arquero") ? "" : "§7Agachado + clic derecho: §d" + c.definitiva, "§7Pasiva: §f" + c.pasiva, "§c" + (int) (dano + 1) + " de daño base");
        s.set(DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(cmd));
        s.set(DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
        s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, net.minecraft.component.type.AttributeModifiersComponent.builder()
            .add(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_DAMAGE, new net.minecraft.entity.attribute.EntityAttributeModifier(net.minecraft.util.Identifier.of("quantumdungeons", "dano"), dano, net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_VALUE), net.minecraft.component.type.AttributeModifierSlot.MAINHAND)
            .add(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ATTACK_SPEED, new net.minecraft.entity.attribute.EntityAttributeModifier(net.minecraft.util.Identifier.of("quantumdungeons", "velocidad"), vel, net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_VALUE), net.minecraft.component.type.AttributeModifierSlot.MAINHAND)
            .build());
        return s;
    }
    public static ItemStack nucleo(Clases.Def c) {
        return crear(Items.AMETHYST_SHARD, "nucleo", c.color + "§lNúcleo de " + c.nombre,
            "§7Clic derecho: §f" + c.activa, "§7Agachado + clic derecho: §d" + c.definitiva, "§7Pasiva: §f" + c.pasiva);
    }
    public static ItemStack silbato() { return crear(Items.GOAT_HORN, "silbato", "§b§lSilbato de órdenes", "§7Clic derecho: cambia la orden de tu Pokémon", "§8atacar → seguir → quieto"); }
    public static ItemStack mapa() { return crear(Items.MAP, "mapa", "§e§lMapa de la mazmorra", "§7Clic derecho: ver el mapa"); }
    public static ItemStack pluma() { return crear(Items.FEATHER, "pluma", "§a§lPluma de Renacer", "§7Clic derecho: reanima a un compañero caído"); }
    public static ItemStack pocion() { return crear(Items.HONEY_BOTTLE, "pocion", "§d§lPoción de mazmorra", "§7Clic derecho: cura 8 corazones"); }

    public static void dar(ServerPlayerEntity p, ItemStack s) { if (!p.getInventory().insertStack(s)) p.dropItem(s, false); }
    /** Quita todos los objetos de mazmorra del inventario (también al conectarse fuera de una expedición). */
    public static int retirar(ServerPlayerEntity p) {
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) if (tipo(inv.getStack(i)) != null) { inv.setStack(i, ItemStack.EMPTY); n++; }
        if (tipo(p.currentScreenHandler.getCursorStack()) != null) p.currentScreenHandler.setCursorStack(ItemStack.EMPTY);
        for (int i = 0; i < p.getEnderChestInventory().size(); i++) if (tipo(p.getEnderChestInventory().getStack(i)) != null) { p.getEnderChestInventory().setStack(i, ItemStack.EMPTY); n++; }
        return n;
    }
}
