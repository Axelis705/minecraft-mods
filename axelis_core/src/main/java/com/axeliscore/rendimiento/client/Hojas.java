package com.axeliscore.rendimiento.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * (Cliente) Qué caras de las hojas sobran. Minecraft las dibuja todas, también las que están en medio del árbol. Aquí se quedan las de
 * afuera y las de la segunda capa (las que se alcanzan a ver por los agujeros de las primeras): el árbol se ve igual de tupido.
 */
public final class Hojas {
    /** Encendido (se lee al armar cada pedazo del mundo, en otros hilos). */
    public static volatile boolean ligeras;
    private static final ThreadLocal<BlockPos.MutableBlockPos> POS = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private Hojas() {
    }

    /** ¿Sobra la cara de esta hoja que da hacia ese lado? */
    public static boolean sobra(BlockState yo, BlockGetter mundo, BlockPos aqui, Direction lado) {
        if (!ligeras || !(yo.getBlock() instanceof LeavesBlock)) {
            return false;
        }
        BlockPos.MutableBlockPos p = POS.get();
        int x = aqui.getX(), y = aqui.getY(), z = aqui.getZ(), dx = lado.getStepX(), dy = lado.getStepY(), dz = lado.getStepZ();
        // hoja con hoja, y detrás de esa otra más (o un tronco): esta cara no se ve desde afuera
        if (!(mundo.getBlockState(p.set(x + dx, y + dy, z + dz)).getBlock() instanceof LeavesBlock)) {
            return false;
        }
        BlockState lejos = mundo.getBlockState(p.set(x + 2 * dx, y + 2 * dy, z + 2 * dz));
        return lejos.getBlock() instanceof LeavesBlock || lejos.canOcclude();
    }
}
