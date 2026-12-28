package net.quantum.peluches;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.LinkedHashMap;
import java.util.Map;

public class QuantumPeluches implements ModInitializer {
    public static final String MOD_ID = "quantum_peluches";
    public static final Map<String, Block> BLOQUES = new LinkedHashMap<>();
    public static BlockEntityType<PeluchBlockEntity> PELUCHE_BE;
    public static BlockEntityType<CojinBlockEntity> COJIN_BE;

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        BlockBehaviour.Properties tela = BlockBehaviour.Properties.of()
                .strength(0.4f).sound(SoundType.WOOL).noOcclusion();

        for (String nombre : Peluches.COSMICOS.keySet()) {
            registrar("peluche_" + nombre, new PeluchBlock(tela, nombre));
        }
        for (Map.Entry<String, String> e : Peluches.COJINES.entrySet()) {
            registrar(e.getKey(), new CojinBlock(tela, e.getValue()));
        }

        PELUCHE_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("peluche"),
                FabricBlockEntityTypeBuilder.create(PeluchBlockEntity::new,
                        BLOQUES.values().stream().filter(b -> b instanceof PeluchBlock).toArray(Block[]::new)).build());
        COJIN_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("cojin"),
                FabricBlockEntityTypeBuilder.create(CojinBlockEntity::new,
                        BLOQUES.values().stream().filter(b -> b instanceof CojinBlock).toArray(Block[]::new)).build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("peluches"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.quantum_peluches"))
                .icon(() -> new ItemStack(BLOQUES.get("peluche_solaris")))
                .displayItems((params, out) -> BLOQUES.values().forEach(out::accept))
                .build());
    }

    private static void registrar(String nombre, Block bloque) {
        Registry.register(BuiltInRegistries.BLOCK, id(nombre), bloque);
        Registry.register(BuiltInRegistries.ITEM, id(nombre), new BlockItem(bloque, new Item.Properties().stacksTo(16)));
        BLOQUES.put(nombre, bloque);
    }
}
