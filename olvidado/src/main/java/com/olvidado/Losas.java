package com.olvidado;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Media losa: al romper una losa doble, solo se rompe la mitad que estás mirando (la de arriba o la de abajo). Suelta una losa (si
 * la herramienta sirve), gasta la herramienta como siempre y la otra mitad se queda.
 */
public final class Losas {
    private Losas() {
    }

    /** Devuelve true si rompió solo media losa (entonces Minecraft no debe romper el bloque entero). */
    static boolean romper(ServerLevel level, BlockPos pos, BlockState st, Player p) {
        if (!Config.mediaLosa || p == null || !(st.getBlock() instanceof SlabBlock) || !st.hasProperty(SlabBlock.TYPE)
                || st.getValue(SlabBlock.TYPE) != SlabType.DOUBLE) {
            return false;
        }
        boolean arriba = mitadDeArriba(p, pos);
        BlockState queda = st.setValue(SlabBlock.TYPE, arriba ? SlabType.BOTTOM : SlabType.TOP);
        if (queda.hasProperty(SlabBlock.WATERLOGGED)) {
            queda = queda.setValue(SlabBlock.WATERLOGGED, false);
        }
        ItemStack mano = p.getMainHandItem();
        level.setBlock(pos, queda, 3);
        level.levelEvent(2001, pos, Block.getId(st));
        if (!p.isCreative()) {
            if (p.hasCorrectToolForDrops(st)) {
                for (ItemStack s : Block.getDrops(st.setValue(SlabBlock.TYPE, SlabType.BOTTOM), level, pos, null, p, mano)) {
                    Block.popResource(level, pos, s);
                }
            }
            mano.mineBlock(level, st, pos, p);
            p.awardStat(Stats.BLOCK_MINED.get(st.getBlock()));
            p.causeFoodExhaustion(0.005F);
        }
        return true;
    }

    /** ¿Mira a la mitad de arriba? Se calcula con lo que el jugador tiene enfrente (si no se puede, por la altura de sus ojos). */
    static boolean mitadDeArriba(Player p, BlockPos pos) {
        HitResult hr = p.pick(7.0, 1.0F, false);
        if (hr instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK && bh.getBlockPos().equals(pos)) {
            if (bh.getDirection() == Direction.UP) {
                return true;
            }
            if (bh.getDirection() == Direction.DOWN) {
                return false;
            }
            return bh.getLocation().y - pos.getY() >= 0.5;
        }
        return p.getEyeY() >= pos.getY() + 0.5;
    }
}
