package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.BuiltinModelItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.quantum.dungeons.cliente.armas.Armas3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dibuja con GeckoLib los modelos 3D animados (armas, orbe y cofre final). */
@Mixin(BuiltinModelItemRenderer.class)
public abstract class DibujoArmaMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void quantum$dibujarArma(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider vc, int light, int overlay, CallbackInfo ci) {
        if (Armas3D.dibujar(stack, mode, matrices, vc, light, overlay)
            || net.quantum.dungeons.cliente.armas.Armaduras3D.dibujarIcono(stack, mode, matrices, vc, light, overlay)) ci.cancel();
    }
}
