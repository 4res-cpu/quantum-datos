package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.text.Text;
import net.quantum.dungeons.cliente.BarrasJefe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

/** Si hay un jefe de mazmorra en pantalla, las barras se dibujan aquí: las de jefe con su diseño y el resto como vanilla. */
@Mixin(BossBarHud.class)
public abstract class BarraJefeMixin {
    @Shadow @Final Map<UUID, ClientBossBar> bossBars;
    @Shadow @Final private MinecraftClient client;
    @Shadow private void renderBossBar(DrawContext context, int x, int y, BossBar bossBar) { throw new AssertionError(); }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void quantum$barrasJefe(DrawContext ctx, CallbackInfo ci) {
        if (bossBars.isEmpty() || !BarrasJefe.alguna(bossBars.values())) return;
        ci.cancel();
        int w = ctx.getScaledWindowWidth(), y = 3;
        for (ClientBossBar b : bossBars.values()) {
            int h = BarrasJefe.dibujar(ctx, b, y);
            if (h > 0) { y += h; } else {
                y += 9;
                renderBossBar(ctx, w / 2 - 91, y, b);
                Text t = b.getName();
                ctx.drawTextWithShadow(client.textRenderer, t, w / 2 - client.textRenderer.getWidth(t) / 2, y - 9, 0xFFFFFF);
                y += 10 + client.textRenderer.fontHeight - 9;
            }
            if (y >= ctx.getScaledWindowHeight() / 3) break;
        }
    }
}
