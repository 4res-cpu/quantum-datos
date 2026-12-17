package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.quantum.dungeons.cliente.Interfaz;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Los menús de las mazmorras (título con el icono de Quantum Dungeons) usan paneles propios en vez del cofre. */
@Mixin(GenericContainerScreen.class)
public abstract class FondoCofreMixin extends HandledScreen<GenericContainerScreenHandler> {
    protected FondoCofreMixin(GenericContainerScreenHandler h, PlayerInventory i, Text t) { super(h, i, t); }

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void qd$fondo(DrawContext c, float delta, int mx, int my, CallbackInfo ci) {
        if (!net.quantum.dungeons.cliente.MenuMazmorra.es(this.title)) return;
        ci.cancel();
        c.fill(0, 0, this.width, this.height, 0x88000000);
        Interfaz.panel(c, Interfaz.PANEL, this.x - 4, this.y - 4, this.backgroundWidth + 8, this.backgroundHeight + 8, 8);
        Interfaz.panel(c, Interfaz.TITULO, this.x + this.backgroundWidth / 2 - 70, this.y - 18, 140, 20, 6);
        // separador entre el menú y tu inventario
        int filas = this.handler.getRows(), sep = this.y + 18 + filas * 18 + 4;
        c.fill(this.x + 6, sep, this.x + this.backgroundWidth - 6, sep + 1, 0xFF2A180C);
        c.fill(this.x + 6, sep + 1, this.x + this.backgroundWidth - 6, sep + 2, 0xFFC08A4A);
        for (Slot s : this.handler.slots) {
            if (net.quantum.dungeons.cliente.MenuMazmorra.relleno(s.getStack())) continue;
            int sx = this.x + s.x, sy = this.y + s.y;
            boolean menu = s.id < filas * 9;
            // marco en relieve estilo pixel art
            c.fill(sx - 2, sy - 2, sx + 18, sy + 18, menu ? 0xFF8A5A1E : 0xFF4A2E18);
            c.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF24140A);
            c.fill(sx, sy, sx + 16, sy + 16, menu ? 0xFF6B4426 : 0xFF553620);
            c.fill(sx, sy, sx + 16, sy + 1, 0x33FFFFFF);
            c.fill(sx, sy + 15, sx + 16, sy + 16, 0x44000000);
            if (menu && s.hasStack()) c.fill(sx, sy, sx + 16, sy + 16, 0x22FFD27A);
        }
    }
}
