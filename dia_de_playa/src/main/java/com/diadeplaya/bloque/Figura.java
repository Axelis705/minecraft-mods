package com.diadeplaya.bloque;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/** Una figura de arena hecha con un molde: estrella de mar, concha, tortuga, pez o corazón. Bajita y frágil. */
public class Figura extends Pieza {
    public enum Forma implements StringRepresentable {
        ESTRELLA, CONCHA, TORTUGA, PEZ, CORAZON;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Forma> FORMA = EnumProperty.create("forma", Forma.class);
    private static final VoxelShape FORMA_BAJA = Block.box(1, 0, 1, 15, 3, 15);

    public Figura(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FORMA, Forma.ESTRELLA).setValue(BlockStateProperties.HORIZONTAL_FACING,
                net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FORMA, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FORMA_BAJA;
    }
}
