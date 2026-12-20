package net.quantum.armor.mixin;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.quantum.armor.ArmorRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(PlayerEntityRenderer.class)
public abstract class FirstPersonArmorMixin {
 @Inject(method="renderArm",at=@At("TAIL"))
 private void quantumArmor$arm(MatrixStack ms,VertexConsumerProvider vc,int light,AbstractClientPlayerEntity p,ModelPart arm,ModelPart sleeve,CallbackInfo ci){
  boolean right=arm==((PlayerEntityRenderer)(Object)this).getModel().rightArm;
  ArmorRenderer.arm(ms,vc,light,p,arm,right);
 }
}
