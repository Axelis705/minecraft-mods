package com.diadeplaya.bloque;

import com.diadeplaya.Registro;
import com.diadeplaya.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Un trozo de muralla de arena: se une sola con las torres, los portones y otras murallas de al lado. */
public class Muralla extends Pieza {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty CONCHAS = Torre.CONCHAS;
    private static final VoxelShape POSTE = Block.box(5, 0, 5, 11, 11, 11);
    private static final VoxelShape[] LADO = {Block.box(6, 0, 0, 10, 11, 5), Block.box(11, 0, 6, 16, 11, 10), Block.box(6, 0, 11, 10, 11, 16),
            Block.box(0, 0, 6, 5, 11, 10)};
    private static final VoxelShape[] FORMAS = new VoxelShape[16];

    static {
        for (int i = 0; i < 16; i++) {
            VoxelShape s = POSTE;
            for (int k = 0; k < 4; k++) {
                if ((i & (1 << k)) != 0) {
                    s = Shapes.or(s, LADO[k]);
                }
            }
            FORMAS[i] = s;
        }
    }

    public Muralla(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(CONCHAS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, EAST, SOUTH, WEST, CONCHAS);
    }

    private static BooleanProperty prop(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    private static int bit(Direction d) {
        return switch (d) {
            case NORTH -> 1;
            case EAST -> 2;
            case SOUTH -> 4;
            default -> 8;
        };
    }

    /** ¿Se une con ese vecino? ({@code d}: de la muralla hacia el vecino) Con un portón, solo por sus lados de muralla. */
    public static boolean une(BlockState vecino, Direction d) {
        return vecino.getBlock() instanceof Torre || vecino.getBlock() instanceof Muralla
                || vecino.getBlock() instanceof Porton && Porton.ladoDeMuralla(vecino, d);
    }

    /** El estado con los lados unidos a lo que haya alrededor (al ponerla). */
    public BlockState conVecinos(BlockGetter level, BlockPos pos) {
        BlockState st = defaultBlockState();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            st = st.setValue(prop(d), une(level.getBlockState(pos.relative(d)), d));
        }
        return st;
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int i = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (st.getValue(prop(d))) {
                i |= bit(d);
            }
        }
        return FORMAS[i];
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        st = super.onNeighbor(st, dir, neighbor, level, pos, neighborPos);
        if (dir.getAxis().isHorizontal() && st.getBlock() == this) {
            st = st.setValue(prop(dir), une(neighbor, dir));
        }
        return st;
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack it = player.getItemInHand(hand);
        if (it.is(Registro.CONCHA.get()) && !st.getValue(CONCHAS)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, st.setValue(CONCHAS, true), 3);
                Torre.gastar(player, it);
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8F, 1.4F);
                Torre.chispas(level, pos);
            }
            return Plat.ok(level.isClientSide());
        }
        return InteractionResult.PASS;
    }
}
