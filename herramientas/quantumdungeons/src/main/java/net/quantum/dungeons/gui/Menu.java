package net.quantum.dungeons.gui;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.quantum.dungeons.core.Txt;

import java.util.ArrayList;
import java.util.List;

/** Menú de cofre propio: no se puede sacar nada; cada hueco tiene su acción. */
public class Menu {
    public interface Click { void click(ServerPlayerEntity p, boolean derecho, boolean shift); }
    final int filas;
    final String titulo;
    final SimpleInventory inv;
    final Click[] acciones;

    public Menu(String titulo, int filas) {
        this.titulo = titulo; this.filas = filas;
        inv = new SimpleInventory(filas * 9);
        acciones = new Click[filas * 9];
    }
    public Menu poner(int slot, ItemStack it, Click c) { if (slot >= 0 && slot < inv.size()) { inv.setStack(slot, it); acciones[slot] = c; } return this; }
    public Menu marco(Item cristal) {
        for (int i = 0; i < inv.size(); i++) {
            int f = i / 9, c = i % 9;
            if ((f == 0 || f == filas - 1 || c == 0 || c == 8) && inv.getStack(i).isEmpty()) inv.setStack(i, icono(cristal, " "));
        }
        return this;
    }

    /** Iconos propios del paquete de recursos (papel con custom_model_data 72300+). */
    static final java.util.Map<String, Integer> ICONOS = java.util.Map.ofEntries(java.util.Map.entry("pisos", 72300), java.util.Map.entry("grupo", 72301), java.util.Map.entry("finder", 72302), java.util.Map.entry("clase", 72303), java.util.Map.entry("perfil", 72304), java.util.Map.entry("ranking", 72305), java.util.Map.entry("retos", 72306), java.util.Map.entry("reciclar", 72307), java.util.Map.entry("reliquia", 72308), java.util.Map.entry("cofre", 72309), java.util.Map.entry("vida", 72310), java.util.Map.entry("escudo", 72311), java.util.Map.entry("llave", 72312), java.util.Map.entry("tiempo", 72313), java.util.Map.entry("dificultad", 72314), java.util.Map.entry("pocion", 72315), java.util.Map.entry("diario", 72316), java.util.Map.entry("jefe", 72317), java.util.Map.entry("portal", 72318), java.util.Map.entry("salir", 72319), java.util.Map.entry("bloqueado", 72320), java.util.Map.entry("corona", 72321), java.util.Map.entry("esencia", 72322), java.util.Map.entry("resultado", 72323), java.util.Map.entry("mochila", 72324), java.util.Map.entry("pergamino", 72325), java.util.Map.entry("espada", 72326), java.util.Map.entry("baculo", 72327), java.util.Map.entry("arco", 72328), java.util.Map.entry("alas", 72329));
    public static ItemStack ic(String id) {
        ItemStack s = new ItemStack(net.minecraft.item.Items.PAPER);
        s.set(DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(ICONOS.getOrDefault(id, 72300)));
        s.set(DataComponentTypes.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        return s;
    }
    public static ItemStack icono(String id, String nombre, String... lore) { return icono(ic(id), nombre, lore); }
    public static ItemStack icono(Item it, String nombre, String... lore) { return icono(new ItemStack(it), nombre, lore); }
    public static ItemStack icono(ItemStack s, String nombre, String... lore) {
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r" + nombre));
        List<Text> l = new ArrayList<>();
        for (String x : lore) for (String linea : x.split("\n")) l.add(Txt.t("§r" + linea));
        s.set(DataComponentTypes.LORE, new LoreComponent(l));
        return s;
    }

    public void abrir(ServerPlayerEntity p) {
        p.openHandledScreen(new SimpleNamedScreenHandlerFactory((sync, pinv, pl) -> new Pantalla(sync, pinv), Txt.t(titulo)));
    }
    static ScreenHandlerType<GenericContainerScreenHandler> tipo(int filas) {
        return switch (filas) { case 1 -> ScreenHandlerType.GENERIC_9X1; case 2 -> ScreenHandlerType.GENERIC_9X2; case 3 -> ScreenHandlerType.GENERIC_9X3; case 4 -> ScreenHandlerType.GENERIC_9X4; case 5 -> ScreenHandlerType.GENERIC_9X5; default -> ScreenHandlerType.GENERIC_9X6; };
    }

    class Pantalla extends GenericContainerScreenHandler {
        Pantalla(int sync, PlayerInventory pinv) { super(tipo(filas), sync, pinv, inv, filas); }
        @Override public void onSlotClick(int slot, int boton, SlotActionType accion, PlayerEntity pl) {
            if (pl instanceof ServerPlayerEntity sp && slot >= 0 && slot < acciones.length && acciones[slot] != null && accion != SlotActionType.QUICK_CRAFT) {
                Click c = acciones[slot];
                sp.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.MASTER, 0.4f, 1.2f);
                sp.getServer().execute(() -> c.click(sp, boton == 1, accion == SlotActionType.QUICK_MOVE));
            }
            this.setCursorStack(ItemStack.EMPTY);
            this.syncState();
        }
        @Override public ItemStack quickMove(PlayerEntity p, int s) { return ItemStack.EMPTY; }
        @Override public boolean canUse(PlayerEntity p) { return true; }
    }
    public static ItemStack vacio() { return icono(Items.GRAY_STAINED_GLASS_PANE, " "); }
}
