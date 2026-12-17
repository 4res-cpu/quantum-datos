package net.quantum.dungeons.cliente;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

/** Reconoce los menús de las mazmorras y sus cristales de relleno. */
public final class MenuMazmorra {
    private MenuMazmorra() {}
    public static boolean es(Text t) { if (t == null) return false; String s = net.minecraft.util.Formatting.strip(t.getString()); return s != null && s.startsWith("\ue773"); }
    public static boolean relleno(ItemStack st) {
        return !st.isEmpty() && Registries.ITEM.getId(st.getItem()).getPath().endsWith("stained_glass_pane") && st.getName().getString().isBlank();
    }
}
