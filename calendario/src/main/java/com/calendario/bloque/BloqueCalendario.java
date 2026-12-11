package com.calendario.bloque;

import com.calendario.Cumples;
import com.calendario.Registro;
import com.calendario.plat.Plat;
import com.calendario.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.time.LocalDate;

/**
 * El calendario de pared: se cuelga en una pared, su hoja cambia sola con el mes de verdad (cada mes tiene su dibujo) y con clic
 * derecho se abre el calendario con los cumpleaños y las fechas importantes.
 */
public class BloqueCalendario extends UseBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty MES = IntegerProperty.create("mes", 1, 12);
    private static final VoxelShape N = Block.box(2, 1, 15, 14, 15, 16), S = Block.box(2, 1, 0, 14, 15, 1), E = Block.box(0, 1, 2, 1, 15, 14),
            W = Block.box(15, 1, 2, 16, 15, 14);

    public BloqueCalendario(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MES, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, MES);
    }

    public static int mesDeHoy() {
        return LocalDate.now().getMonthValue();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction cara = ctx.getClickedFace();
        if (!cara.getAxis().isHorizontal()) {
            return null;
        }
        BlockState st = defaultBlockState().setValue(FACING, cara).setValue(MES, mesDeHoy());
        return st.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? st : null;
    }

    @Override
    public boolean canSurvive(BlockState st, LevelReader level, BlockPos pos) {
        Direction f = st.getValue(FACING);
        BlockPos pared = pos.relative(f.getOpposite());
        return level.getBlockState(pared).isFaceSturdy(level, pared, f);
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == st.getValue(FACING).getOpposite() && level instanceof LevelReader lr && !canSurvive(st, lr, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return st;
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (st.getValue(FACING)) {
            case SOUTH -> S;
            case EAST -> E;
            case WEST -> W;
            default -> N;
        };
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            if (st.getValue(MES) != mesDeHoy()) {
                level.setBlock(pos, st.setValue(MES, mesDeHoy()), 3);
            }
            level.playSound(null, pos, Registro.PAGINA.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            Cumples.abrir(sp);
        }
        return Plat.ok(level.isClientSide());
    }

    /** Cada tanto revisa el mes: el primer día del mes la hoja cambia sola. */
    @Override
    public void randomTick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
        int mes = mesDeHoy();
        if (st.getValue(MES) != mes) {
            level.setBlock(pos, st.setValue(MES, mes), 3);
        }
    }
}
