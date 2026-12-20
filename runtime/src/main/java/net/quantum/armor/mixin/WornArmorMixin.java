package net.quantum.armor.mixin;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.quantum.armor.ArmorRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ArmorFeatureRenderer.class)
public abstract class WornArmorMixin {
 @Inject(method="renderArmor",at=@At("HEAD"),cancellable=true)
 private void quantumArmor$worn(MatrixStack ms,VertexConsumerProvider vc,LivingEntity e,EquipmentSlot slot,int light,BipedEntityModel<?> model,CallbackInfo ci){
  Object ctx=((FeatureRenderer<?,?>)(Object)this).getContextModel();
  if(ctx instanceof BipedEntityModel<?> body&&ArmorRenderer.worn(ms,vc,e,slot,light,body))ci.cancel();
 }
}
