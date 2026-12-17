package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Título centrado y claro en los menús de las mazmorras. */
@Mixin(HandledScreen.class)
public abstract class TituloMenuMixin {
    @Shadow protected int backgroundWidth;
    @Shadow protected int titleY;
    @Inject(method = "drawSlot", at = @At("HEAD"), cancellable = true)
    private void qd$relleno(DrawContext c, net.minecraft.screen.slot.Slot s, CallbackInfo ci) {
        if (net.quantum.dungeons.cliente.MenuMazmorra.es(((net.minecraft.client.gui.screen.Screen) (Object) this).getTitle()) && net.quantum.dungeons.cliente.MenuMazmorra.relleno(s.getStack())) ci.cancel();
    }

    @Inject(method = "drawForeground", at = @At("HEAD"), cancellable = true)
    private void qd$titulo(DrawContext c, int mx, int my, CallbackInfo ci) {
        Text t = ((net.minecraft.client.gui.screen.Screen) (Object) this).getTitle();
        if (!net.quantum.dungeons.cliente.MenuMazmorra.es(t)) return;
        ci.cancel();
        var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        c.drawCenteredTextWithShadow(tr, t, backgroundWidth / 2, -12, 0xFFFFFF);
    }
}
