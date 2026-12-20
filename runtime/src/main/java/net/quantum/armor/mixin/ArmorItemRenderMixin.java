package net.quantum.armor.mixin;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.BuiltinModelItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.quantum.armor.ArmorRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(BuiltinModelItemRenderer.class)
public abstract class ArmorItemRenderMixin {
 @Inject(method="render",at=@At("HEAD"),cancellable=true)
 private void quantumArmor$icon(ItemStack stack,ModelTransformationMode mode,MatrixStack matrices,VertexConsumerProvider vc,int light,int overlay,CallbackInfo ci){
  if(ArmorRenderer.icon(stack,mode,matrices,vc,light,overlay))ci.cancel();
 }
}
