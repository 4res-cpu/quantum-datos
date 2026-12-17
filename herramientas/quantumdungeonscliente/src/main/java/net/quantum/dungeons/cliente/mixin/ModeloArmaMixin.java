package net.quantum.dungeons.cliente.mixin;

import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.quantum.dungeons.cliente.armas.Armas3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Las armas de Quantum usan su propio modelo, sin depender de los overrides del resource pack. */
@Mixin(ItemRenderer.class)
public abstract class ModeloArmaMixin {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void quantum$modeloArma(ItemStack stack, World world, LivingEntity entity, int seed, CallbackInfoReturnable<BakedModel> cir) {
        BakedModel m = Armas3D.modelo(stack);
        if (m == null) m = net.quantum.dungeons.cliente.armas.Armaduras3D.modelo(stack);
        if (m != null) cir.setReturnValue(m);
    }
}
