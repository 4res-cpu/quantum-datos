package net.quantum.armor.mixin;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.quantum.armor.ArmorRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ItemRenderer.class)
public abstract class ArmorItemModelMixin {
 @Inject(method="getModel",at=@At("HEAD"),cancellable=true)
 private void quantumArmor$model(ItemStack stack,World world,LivingEntity e,int seed,CallbackInfoReturnable<BakedModel> cir){
  BakedModel model=ArmorRenderer.model(stack);if(model!=null)cir.setReturnValue(model);
 }
}
