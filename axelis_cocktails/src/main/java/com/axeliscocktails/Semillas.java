package com.axeliscocktails;

import com.axeliscocktails.cultivo.Cultivo;
import com.axeliscocktails.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * De dónde salen las semillas: al cortar pasto, helechos o arbustos secos, a veces sale una (según el bioma). Así todo se empieza desde
 * cero: en llanuras y bosques, vid, lúpulo y menta; en la selva, café, piña y naranjo; en la sabana, limonero, chile y naranjo; en el
 * desierto (arbustos secos), hijuelos de agave.
 */
public final class Semillas {
    private Semillas() {
    }

    public static void alRomper(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
        if (p.getAbilities().instabuild) {
            return;
        }
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean pasto = id.equals("grass") || id.equals("short_grass") || id.equals("tall_grass") || id.equals("fern") || id.equals("large_fern");
        boolean seco = id.equals("dead_bush");
        if (!pasto && !seco) {
            return;
        }
        if (level.getRandom().nextFloat() > (seco ? 0.25F : 0.07F)) {
            return;
        }
        String bioma = level.getBiome(pos).unwrapKey().map(Object::toString).orElse("");  // "ResourceKey[minecraft:worldgen/biome / minecraft:plains]"
        Cultivo[] posibles;
        if (seco || bioma.contains("desert") || bioma.contains("badlands")) {
            posibles = new Cultivo[] {Cultivo.AGAVE};
        } else if (bioma.contains("jungle") || bioma.contains("bamboo")) {
            posibles = new Cultivo[] {Cultivo.CAFETO, Cultivo.PINA, Cultivo.NARANJO, Cultivo.CAFETO};
        } else if (bioma.contains("savanna") || bioma.contains("mangrove")) {
            posibles = new Cultivo[] {Cultivo.LIMONERO, Cultivo.CHILE, Cultivo.NARANJO, Cultivo.LIMONERO};
        } else if (bioma.contains("taiga") || bioma.contains("snowy") || bioma.contains("grove") || bioma.contains("meadow")) {
            posibles = new Cultivo[] {Cultivo.LUPULO, Cultivo.MENTA, Cultivo.UVA_BLANCA};
        } else {
            posibles = new Cultivo[] {Cultivo.UVA_ROJA, Cultivo.UVA_BLANCA, Cultivo.UVA_ROJA, Cultivo.LUPULO, Cultivo.MENTA, Cultivo.LIMONERO, Cultivo.CHILE};
        }
        Cultivo c = posibles[level.getRandom().nextInt(posibles.length)];
        ItemStack st = ModRegistry.stack(c.semilla);
        Block.popResource(level, pos, st);
    }
}
