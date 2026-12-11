package com.sesientereal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/** ¿Nieva aquí? ¿Hace frío? (igual en el servidor y en el cliente; en 26.x el bioma pide también el nivel del mar). */
public final class Clima {
    private Clima() {
    }

    /** Está nevando justo encima de esta posición (cielo abierto, nubes de lluvia y bioma frío). */
    public static boolean nieva(Level l, BlockPos pos) {
        if (!l.isRaining() || !l.canSeeSky(pos) || l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() > pos.getY()) {
            return false;
        }
        Biome b = l.getBiome(pos).value();
        //#if MC >= 26.1
        //$$ return b.getPrecipitationAt(pos, l.getSeaLevel()) == Biome.Precipitation.SNOW;
        //#else
        return b.getPrecipitationAt(pos) == Biome.Precipitation.SNOW;
        //#endif
    }

    /** Hace tanto frío que se ve el aliento (donde nevaría). */
    public static boolean frio(Level l, BlockPos pos) {
        Biome b = l.getBiome(pos).value();
        //#if MC >= 26.1
        //$$ return b.coldEnoughToSnow(pos, l.getSeaLevel());
        //#else
        return b.coldEnoughToSnow(pos);
        //#endif
    }
}
