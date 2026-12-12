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

/**
 * Una figura de arena (se dibuja en la libreta): estrella de mar, concha, tortuga, pez o corazón. Bajita y frágil: no se puede pisar
 * sin deshacerla (al pasar encima se derrumba; agachado no).
 */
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

    @Override
    public VoxelShape getCollisionShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    /** Alguien pasa encima: se deshace (como al pisarla de verdad). */
    //#if MC >= 26.1
    //$$ @Override
    //$$ protected void entityInside(BlockState st, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity e,
    //$$         net.minecraft.world.entity.InsideBlockEffectApplier fx, boolean intersects) {
    //$$     pisada(level, pos, e);
    //$$ }
    //#else
    @Override
    public void entityInside(BlockState st, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity e) {
        pisada(level, pos, e);
    }
    //#endif

    /** Para las pruebas: alguien pasa por encima. */
    public static void pasar(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity e) {
        pisada(level, pos, e);
    }

    private static void pisada(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity e) {
        if (!level.isClientSide() && com.diadeplaya.Config.pisarDerrumba && e instanceof net.minecraft.world.entity.LivingEntity && !e.isSteppingCarefully()
                && !e.isSpectator() && e.getY() < pos.getY() + 0.5) {
            derrumbar(level, pos);
        }
    }
}
