package com.axeliscocktails.bar;

import com.axeliscore.block.CoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bloque con frente (mira hacia quien lo pone) y su forma girada según el frente. Las formas se dan mirando al norte. */
public class Orientado extends CoreBlock {
    public static final DirectionProperty FRENTE = BlockStateProperties.HORIZONTAL_FACING;
    private final VoxelShape[] formas = new VoxelShape[4];

    public Orientado(Properties props, VoxelShape norte) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FRENTE, Direction.NORTH));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            formas[d.get2DDataValue()] = girar(norte, d);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FRENTE);
    }

    /** Mira hacia el jugador (o, en los de pared, la pared queda detrás). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FRENTE, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return formas[s.getValue(FRENTE).get2DDataValue()];
    }

    /** Gira una forma hecha mirando al norte hacia otra dirección. */
    public static VoxelShape girar(VoxelShape norte, Direction d) {
        VoxelShape[] out = {Shapes.empty()};
        norte.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            double ax0, az0, ax1, az1;
            switch (d) {
                case SOUTH -> {
                    ax0 = 1 - x1;
                    ax1 = 1 - x0;
                    az0 = 1 - z1;
                    az1 = 1 - z0;
                }
                case EAST -> {
                    ax0 = 1 - z1;
                    ax1 = 1 - z0;
                    az0 = x0;
                    az1 = x1;
                }
                case WEST -> {
                    ax0 = z0;
                    ax1 = z1;
                    az0 = 1 - x1;
                    az1 = 1 - x0;
                }
                default -> {
                    ax0 = x0;
                    ax1 = x1;
                    az0 = z0;
                    az1 = z1;
                }
            }
            out[0] = Shapes.or(out[0], Shapes.box(ax0, y0, az0, ax1, y1, az1));
        });
        return out[0];
    }
}
