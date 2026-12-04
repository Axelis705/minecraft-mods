package com.axeliscore.luz;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La luz de las {@link Luces luces dinámicas}: un bloque invisible, sin choque y reemplazable que alumbra con la fuerza de
 * {@link #NIVEL}. Puede estar dentro del agua ({@link #AGUA}). El servidor la mueve detrás de lo que alumbra; si alguna se queda
 * olvidada (por ejemplo, si el servidor se cerró de golpe), se borra sola con el tiempo.
 */
public class LuzBlock extends Block implements SimpleWaterloggedBlock {
    public static final IntegerProperty NIVEL = IntegerProperty.create("nivel", 1, 15);
    public static final BooleanProperty AGUA = BlockStateProperties.WATERLOGGED;

    public LuzBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(NIVEL, 15).setValue(AGUA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NIVEL, AGUA);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return Shapes.empty();
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public FluidState getFluidState(BlockState s) {
        return s.getValue(AGUA) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!Luces.enUso(level, pos)) {
            Luces.borrar(level, pos, state);
        }
    }
}
