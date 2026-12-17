package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.quantum.dungeons.cliente.armas.Armaduras3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sustituye la armadura vanilla por el modelo 3D cuando la pieza es de Quantum Dungeons. */
@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmaduraPuestaMixin {
    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private void quantum$armadura3d(MatrixStack ms, VertexConsumerProvider vcp, LivingEntity e, EquipmentSlot slot, int luz, BipedEntityModel<?> modelo, CallbackInfo ci) {
        Object ctx = ((FeatureRenderer<?, ?>) (Object) this).getContextModel();
        if (ctx instanceof BipedEntityModel<?> cuerpo && Armaduras3D.dibujarPuesta(ms, vcp, e, slot, luz, cuerpo)) ci.cancel();
    }
}
