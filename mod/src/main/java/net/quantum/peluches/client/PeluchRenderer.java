package net.quantum.peluches.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.quantum.peluches.PeluchBlockEntity;
import net.quantum.peluches.Peluches;
import net.quantum.peluches.QuantumPeluches;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class PeluchRenderer extends GeoBlockRenderer<PeluchBlockEntity> {
    public PeluchRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(PeluchBlockEntity be) {
                return QuantumPeluches.id("geo/block/peluche_" + be.nombre() + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(PeluchBlockEntity be) {
                return QuantumPeluches.id("textures/block/peluche_" + be.nombre() + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(PeluchBlockEntity be) {
                return QuantumPeluches.id("animations/block/peluche_" + be.nombre() + ".animation.json");
            }

            @Override
            public RenderType getRenderType(PeluchBlockEntity be, ResourceLocation texture) {
                // el casco de astronauta es translúcido
                return RenderType.entityTranslucent(texture);
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void preRender(PoseStack pose, PeluchBlockEntity be, software.bernie.geckolib.cache.object.BakedGeoModel model,
                          MultiBufferSource buffers, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender,
                          float partialTick, int light, int overlay, int colour) {
        super.preRender(pose, be, model, buffers, buffer, isReRender, partialTick, light, overlay, colour);
        if (!isReRender) {
            float[] d = Peluches.COSMICOS.get(be.nombre());
            // los modelos originales miden de 25 a 80 píxeles; se reducen a ~13 y se apoyan en el suelo
            pose.scale(d[0], d[0], d[0]);
            pose.translate(0, -d[1] / 16f, 0);
        }
    }
}
