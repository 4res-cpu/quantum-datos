package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.quantum.dungeons.cliente.armas.Armaduras3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Primera persona: dibuja la manga de la pechera 3D sobre el brazo. */
@Mixin(PlayerEntityRenderer.class)
public abstract class BrazoArmaduraMixin {
    @Inject(method = "renderArm", at = @At("TAIL"))
    private void quantum$brazo(MatrixStack ms, VertexConsumerProvider vcp, int luz, AbstractClientPlayerEntity p, ModelPart brazo, ModelPart manga, CallbackInfo ci) {
        boolean derecho = brazo == ((PlayerEntityRenderer) (Object) this).getModel().rightArm;
        Armaduras3D.dibujarBrazo(ms, vcp, luz, p, brazo, derecho);
    }
}
