package net.quantum.peluches.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;
import net.quantum.peluches.CojinBlockEntity;
import net.quantum.peluches.PeluchBlockEntity;
import net.quantum.peluches.QuantumPeluches;

public class QuantumPeluchesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(QuantumPeluches.PELUCHE_BE, ctx -> new PeluchRenderer());
        BlockEntityRenderers.register(QuantumPeluches.COJIN_BE, ctx -> new CojinRenderer());

        // El objeto en la mano o el inventario se dibuja con el mismo modelo animado
        PeluchRenderer peluches = new PeluchRenderer();
        CojinRenderer cojines = new CojinRenderer();
        QuantumPeluches.BLOQUES.forEach((nombre, bloque) -> {
            BlockRenderLayerMap.INSTANCE.putBlock(bloque, RenderType.cutout());
            // Una sola instancia por objeto, para que la animación avance en la mano y el inventario
            if (nombre.startsWith("peluche_")) {
                PeluchBlockEntity be = new PeluchBlockEntity(BlockPos.ZERO, bloque.defaultBlockState());
                BuiltinItemRendererRegistry.INSTANCE.register(bloque.asItem(), (stack, mode, pose, buffers, light, overlay) ->
                        peluches.render(be, 0, pose, buffers, light, overlay));
            } else {
                CojinBlockEntity be = new CojinBlockEntity(BlockPos.ZERO, bloque.defaultBlockState());
                BuiltinItemRendererRegistry.INSTANCE.register(bloque.asItem(), (stack, mode, pose, buffers, light, overlay) ->
                        cojines.render(be, 0, pose, buffers, light, overlay));
            }
        });
    }
}
