package com.diadeplaya.bloque;

import com.diadeplaya.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Arena mojada (de la cubeta con agua): más oscura, no se cae y sirve para los castillos. Si no hay agua cerca ni está lloviendo, poco a
 * poco se seca y vuelve a ser arena normal. Al romperla da arena normal.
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
        if (r.nextInt(2) == 0 && !Arena.aguaCerca(level, pos) && !level.isRainingAt(pos.above())) {
            level.setBlock(pos, seca(), 3);
        }
    }
}
