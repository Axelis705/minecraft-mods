package com.diadeplaya.bloque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El portón del castillo: un trozo de muralla con su arco. Va de lado a lado del bloque (de frente a quien lo hizo), así las murallas y
 * las torres de sus lados se le unen.
 */
public class Porton extends Pieza {
    /** De frente al norte o al sur (el portón va de este a oeste) y de frente al este o al oeste. */
    private static final VoxelShape NS = Shapes.or(Block.box(0, 0, 5, 5, 13, 11), Block.box(11, 0, 5, 16, 13, 11), Block.box(5, 8, 5, 11, 13, 11));
    private static final VoxelShape EO = Shapes.or(Block.box(5, 0, 0, 11, 13, 5), Block.box(5, 0, 11, 11, 13, 16), Block.box(5, 8, 5, 11, 13, 11));

    public Porton(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    /** ¿Ese lado del portón es parte de la muralla (y no su frente o su espalda)? */
    public static boolean ladoDeMuralla(BlockState st, Direction d) {
        return d.getAxis().isHorizontal() && d.getAxis() != st.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return st.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z ? NS : EO;
    }
}
