package com.diadeplaya.bloque;

import com.diadeplaya.Registro;
import com.diadeplaya.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La torre de arena (se dibuja en la libreta). Se apilan hasta 3 (la de arriba lleva las almenas), se adornan con conchas y la de
 * arriba puede llevar una banderita (dibujada o de papel). Por los lados donde hay una muralla o un portón, les sale un tramo de muralla
 * para quedar unidos.
 */
public class Torre extends Pieza {
    public static final BooleanProperty ARRIBA = BooleanProperty.create("arriba");
    public static final BooleanProperty BANDERA = BooleanProperty.create("bandera");
    public static final BooleanProperty CONCHAS = BooleanProperty.create("conchas");
    public static final BooleanProperty NORTH = net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST;
    public static final int ALTURA_MAX = 3;
    private static final VoxelShape TOPE = Block.box(3, 0, 3, 13, 15, 13);
    private static final VoxelShape MEDIO = Block.box(3, 0, 3, 13, 16, 13);

    public Torre(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(ARRIBA, false).setValue(BANDERA, false).setValue(CONCHAS, false)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ARRIBA, BANDERA, CONCHAS, NORTH, EAST, SOUTH, WEST);
    }

    private static BooleanProperty lado(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    /** ¿Le sale un tramo de muralla hacia ese lado? (hay una muralla, o un portón puesto de lado) */
    static boolean une(BlockState vecino, Direction d) {
        return vecino.getBlock() instanceof Muralla || vecino.getBlock() instanceof Porton && Porton.ladoDeMuralla(vecino, d);
    }

    /** El estado con los tramos de muralla hacia lo que haya alrededor (al ponerla). */
    public static BlockState conVecinos(BlockGetter level, BlockPos pos, BlockState st) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            st = st.setValue(lado(d), une(level.getBlockState(pos.relative(d)), d));
        }
        BlockState arriba = level.getBlockState(pos.above());
        return st.setValue(ARRIBA, arriba.getBlock() instanceof Torre);
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return st.getValue(ARRIBA) ? MEDIO : TOPE;
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        st = super.onNeighbor(st, dir, neighbor, level, pos, neighborPos);
        if (dir.getAxis().isHorizontal() && st.getBlock() == this) {
            st = st.setValue(lado(dir), une(neighbor, dir));
        }
        if (dir == Direction.UP && st.getBlock() == this) {
            boolean arriba = neighbor.getBlock() instanceof Torre;
            st = st.setValue(ARRIBA, arriba);
            if (arriba) {
                st = st.setValue(BANDERA, false); // la bandera va solo en la de hasta arriba
            }
        }
        return st;
    }

    /** Cuántas torres hay apiladas desde la base hasta esta (incluida). */
    public static int altura(Level level, BlockPos pos) {
        int n = 0;
        BlockPos q = pos;
        while (level.getBlockState(q).getBlock() instanceof Torre && n < 16) {
            n++;
            q = q.below();
        }
        return n;
    }

    /** La torre de hasta arriba de la pila donde está esta. */
    public static BlockPos tope(Level level, BlockPos pos) {
        BlockPos q = pos;
        while (level.getBlockState(q.above()).getBlock() instanceof Torre) {
            q = q.above();
        }
        return q;
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack it = player.getItemInHand(hand);
        if (it.is(Registro.CONCHA.get()) && !st.getValue(CONCHAS)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, st.setValue(CONCHAS, true), 3);
                gastar(player, it);
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8F, 1.4F);
                chispas(level, pos);
            }
            return Plat.ok(level.isClientSide());
        }
        if (it.is(Items.PAPER) && !st.getValue(ARRIBA) && !st.getValue(BANDERA)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, st.setValue(BANDERA, true), 3);
                gastar(player, it);
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 1.2F);
                chispas(level, pos);
            }
            return Plat.ok(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    static void gastar(Player p, ItemStack it) {
        if (!p.getAbilities().instabuild) {
            it.shrink(1);
        }
    }

    static void chispas(Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
        }
    }
}
