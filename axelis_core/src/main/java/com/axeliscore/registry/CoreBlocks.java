package com.axeliscore.registry;

import com.axeliscore.AxelisCore;
import com.axeliscore.luz.LuzBlock;
import com.axeliscore.plat.Reg;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Bloques del Core: la luz invisible de las luces dinámicas y el cofre reforzado (ninguno tiene objeto propio). */
public final class CoreBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AxelisCore.MODID);

    public static final RegistryObject<Block> LUZ = BLOCKS.register("luz", () -> new LuzBlock(Reg.block(AxelisCore.MODID, "luz")
            .noCollission().replaceable().noLootTable().randomTicks().pushReaction(PushReaction.DESTROY).instabreak()
            .lightLevel(st -> st.getValue(LuzBlock.NIVEL))));

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, AxelisCore.MODID);

    /** El cofre reforzado (API 20): un cofre normal con una placa de refuerzo. Ver {@link com.axeliscore.cofre.CofreReforzadoBlock}. */
    public static final RegistryObject<Block> COFRE_REFORZADO = BLOCKS.register("cofre_reforzado",
            () -> new com.axeliscore.cofre.CofreReforzadoBlock(Reg.block(AxelisCore.MODID, "cofre_reforzado").strength(2.5F, 6F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable().mapColor(MapColor.WOOD).pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<BlockEntityType<com.axeliscore.cofre.CofreReforzadoBE>> COFRE_REFORZADO_BE = BLOCK_ENTITIES.register(
            "cofre_reforzado", () -> Reg.blockEntity(com.axeliscore.cofre.CofreReforzadoBE::new, COFRE_REFORZADO.get()));

    private CoreBlocks() {
    }
}
