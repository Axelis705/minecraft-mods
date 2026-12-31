package com.cajitamusical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tronco y ramas delgadas que se unen unas con otras: secos y con nieve, o ya vivos ({@code VIVA}). */
public class RamaBlock extends Block {
    public static final IntegerProperty GROSOR = IntegerProperty.create("grosor", 0, 2);
    public static final BooleanProperty VIVA = BooleanProperty.create("viva"), NIEVE = BooleanProperty.create("nieve");
    private static final VoxelShape[] FORMA = {box(4, 4, 4, 12, 12, 12), box(3, 0, 3, 13, 16, 13), box(1, 0, 1, 15, 16, 15)};

    public RamaBlock(BlockBehaviour.Properties p) {
        super(p);
        BlockState s = stateDefinition.any().setValue(GROSOR, 1).setValue(VIVA, false).setValue(NIEVE, false);
        for (Direction d : Direction.values()) {
            s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), false);
        }
        registerDefaultState(s);
    }

    /** El bloque de ese grosor, unido hacia los lados de {@code lados} (un bit por dirección). */
    public BlockState de(int lados, int grosor, boolean viva, boolean nieve) {
        BlockState s = defaultBlockState().setValue(GROSOR, grosor).setValue(VIVA, viva).setValue(NIEVE, nieve);
        for (Direction d : Direction.values()) {
            s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), (lados >> d.get3DDataValue() & 1) == 1);
        }
        return s;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(GROSOR, VIVA, NIEVE, PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST, PipeBlock.UP, PipeBlock.DOWN);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return FORMA[s.getValue(GROSOR)];
    }
}
