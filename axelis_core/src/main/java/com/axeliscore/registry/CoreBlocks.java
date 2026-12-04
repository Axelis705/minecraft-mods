package com.axeliscore.registry;

import com.axeliscore.AxelisCore;
import com.axeliscore.luz.LuzBlock;
import com.axeliscore.plat.Reg;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Bloques del Core (por ahora, solo la luz invisible de las luces dinámicas; no tiene objeto). */
public final class CoreBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AxelisCore.MODID);

    public static final RegistryObject<Block> LUZ = BLOCKS.register("luz", () -> new LuzBlock(Reg.block(AxelisCore.MODID, "luz")
            .noCollission().replaceable().noLootTable().randomTicks().pushReaction(PushReaction.DESTROY).instabreak()
            .lightLevel(st -> st.getValue(LuzBlock.NIVEL))));

    private CoreBlocks() {
    }
}
