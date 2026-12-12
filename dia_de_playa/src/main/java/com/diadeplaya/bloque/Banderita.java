package com.diadeplaya.bloque;

import com.diadeplaya.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Una banderita clavada en la arena (o en lo alto de una muralla): un palito con su tela. */
public class Banderita extends UseBlock {
    private static final VoxelShape FORMA = Block.box(6, 0, 6, 10, 12, 10);

    public Banderita(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FORMA;
    }

    /** Se clava en algo firme o en una pieza de castillo. */
    @Override
    public boolean canSurvive(BlockState st, LevelReader level, BlockPos pos) {
        BlockPos b = pos.below();
        BlockState abajo = level.getBlockState(b);
        return abajo.getBlock() instanceof Pieza || abajo.isFaceSturdy(level, b, Direction.UP);
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && level instanceof LevelReader lr && !canSurvive(st, lr, pos) || !neighbor.getFluidState().isEmpty()) {
            return Blocks.AIR.defaultBlockState();
        }
        return st;
    }
}
