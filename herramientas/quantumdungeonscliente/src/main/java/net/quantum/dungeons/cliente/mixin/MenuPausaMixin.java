package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.quantum.dungeons.cliente.MenuQuantum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** En Quantum Network el menú de pausa (Esc) es el de Quantum; en otros servidores no se toca. */
@Mixin(MinecraftClient.class)
public abstract class MenuPausaMixin {
    @Shadow public abstract void setScreen(Screen screen);

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void quantum$menuPausa(Screen screen, CallbackInfo ci) {
        if (screen instanceof GameMenuScreen g && g.shouldShowMenu() && MenuQuantum.aplica()) {
            ci.cancel();
            setScreen(new MenuQuantum());
        }
    }
}
