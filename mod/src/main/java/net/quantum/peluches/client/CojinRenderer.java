package net.quantum.peluches.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.item.PokemonItem;
import com.cobblemon.mod.common.pokemon.Species;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.quantum.peluches.CojinBlockEntity;
import net.quantum.peluches.QuantumPeluches;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** Dibuja el cojín (GeckoLib) y, encima, el modelo de Cobblemon de la especie, sin copiar ningún modelo. */
public class CojinRenderer extends GeoBlockRenderer<CojinBlockEntity> {
    private final Map<String, ItemStack> cache = new HashMap<>();

    public CojinRenderer() {
        super(new DefaultedBlockGeoModel<>(QuantumPeluches.id("cojin_exhibicion")));
    }

    @Override
    public void actuallyRender(PoseStack pose, CojinBlockEntity be, software.bernie.geckolib.cache.object.BakedGeoModel model,
                               net.minecraft.client.renderer.RenderType type, MultiBufferSource buffers,
                               com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick,
                               int light, int overlay, int colour) {
        super.actuallyRender(pose, be, model, type, buffers, buffer, isReRender, partialTick, light, overlay, colour);
        if (isReRender) return;
        ItemStack figura = cache.computeIfAbsent(be.especie(), this::crearFigura);
        if (figura.isEmpty()) return;
        // sube y baja con el hueso "display" del cojín
        float y = model.getBone("display").map(b -> b.getPosY() / 16f).orElse(0f);
        pose.pushPose();
        pose.translate(0, 0.25 + y, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(0.75f, 0.75f, 0.75f);
        Minecraft.getInstance().getItemRenderer().renderStatic(figura, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    private ItemStack crearFigura(String especie) {
        Species s = PokemonSpecies.INSTANCE.getByName(especie);
        if (s == null) return ItemStack.EMPTY;
        // Cobblemon dibuja este objeto con el modelo y la animación de reposo de la especie
        return PokemonItem.Companion.from(s, new HashSet<>(), 1, null);
    }
}
