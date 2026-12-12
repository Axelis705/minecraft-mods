package com.diadeplaya.bloque;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * (De la versión anterior) Arena mojada: ya no se usa (los castillos se hacen con la cubeta y la libreta), así que la que quedó en los
 * mundos se seca sola y vuelve a ser arena normal. Al romperla da arena normal.
 */
public class ArenaMojada extends Block {
    private final boolean roja;

    public ArenaMojada(Properties p, boolean roja) {
        super(p);
        this.roja = roja;
    }

    public BlockState seca() {
        return (roja ? Blocks.RED_SAND : Blocks.SAND).defaultBlockState();
    }

    @Override
    public void randomTick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
        level.setBlock(pos, seca(), 3);
    }
}
