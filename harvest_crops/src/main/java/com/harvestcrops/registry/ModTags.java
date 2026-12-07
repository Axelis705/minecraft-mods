package com.harvestcrops.registry;

import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/** Etiquetas: {@code harvest_crops:cultivos} = plantas de otros mods que también se defienden (además de las de Minecraft). */
public final class ModTags {
    public static final TagKey<Block> CULTIVOS = TagKey.create(Registries.BLOCK, Ids.rl(HarvestCrops.MODID, "cultivos"));

    private ModTags() {
    }
}
