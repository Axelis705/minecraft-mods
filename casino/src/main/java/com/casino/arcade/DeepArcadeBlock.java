package com.casino.arcade;

import com.casino.plat.Plat;
import com.casino.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * La máquina de canasta: un bloque de ancho, dos de fondo y dos de alto (el jugador tira desde el frente y el aro está en el bloque de
 * atrás). Se coloca de un clic (ocupa los cuatro lugares) y se rompe entera. El bloque de enfrente de abajo tiene el bloque-entidad.
 */
public class DeepArcadeBlock extends UseBlock implements EntityBlock {
    public static final DirectionProperty FACING = ArcadeBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = ArcadeBlock.HALF;
    /** 0 = el bloque de enfrente (donde tiras), 1 = el de atrás (el aro). */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 1);

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);
    /** Qué máquina es. */
    public static final int HOOP = 0, SKEE = 1;
    private final int kind;

    public DeepArcadeBlock(Properties props, int kind) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, HALF, PART);
    }

    public static BlockPos masterOf(BlockPos pos, BlockState st) {
        BlockPos p = st.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        return st.getValue(PART) == 1 ? p.relative(st.getValue(FACING)) : p;
    }

    private static BlockPos partPos(BlockPos master, Direction facing, int part, boolean upper) {
        BlockPos p = part == 1 ? master.relative(facing.getOpposite()) : master;
        return upper ? p.above() : p;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos master = ctx.getClickedPos();
        Level level = ctx.getLevel();
        for (int part = 0; part < 2; part++) {
            for (boolean up : new boolean[]{false, true}) {
                BlockPos p = partPos(master, facing, part, up);
                if (p.equals(master)) {
                    continue;
                }
                if (!level.isInWorldBounds(p) || !level.getBlockState(p).canBeReplaced(ctx)) {
                    return null;
                }
            }
        }
        return defaultBlockState().setValue(FACING, facing).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 2; part++) {
            for (boolean up : new boolean[]{false, true}) {
                BlockPos p = partPos(pos, facing, part, up);
                if (!p.equals(pos)) {
                    level.setBlock(p, state.setValue(PART, part).setValue(HALF, up ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER), 3);
                }
            }
        }
    }

    private void removeAll(Level level, BlockPos pos, BlockState state) {
        BlockPos master = masterOf(pos, state);
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 2; part++) {
            for (boolean up : new boolean[]{false, true}) {
                BlockPos p = partPos(master, facing, part, up);
                if (p.equals(pos)) {
                    continue;
                }
                BlockState s = level.getBlockState(p);
                if (s.is(this) && s.getValue(FACING) == facing) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 35);
                }
            }
        }
    }

    @Override
    //#if MC >= 1.20.2
    //$$ public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
    //#else
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
    //#endif
        if (!level.isClientSide()) {
            removeAll(level, pos, state);
            if (!player.isCreative()) {
                Block.popResource(level, masterOf(pos, state), new ItemStack(asItem()));
            }
        }
        //#if MC >= 1.20.2
        //$$ return super.playerWillDestroy(level, pos, state, player);
        //#else
        super.playerWillDestroy(level, pos, state, player);
        //#endif
    }

    //#if MC >= 1.21.5
    //$$ @Override
    //$$ protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved) {
    //$$     removeAll(level, pos, state);
    //$$     super.affectNeighborsAfterRemoval(state, level, pos, moved);
    //$$ }
    //#else
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            removeAll(level, pos, state);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
    //#endif

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        BlockPos master = masterOf(pos, state);
        BlockEntity be = level.getBlockEntity(master);
        if (!(be instanceof HoopBE) && !(be instanceof SkeeBE)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            if (be instanceof SkeeBE) {
                com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openSkee(master));
            } else {
                com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openHoop(master));
            }
        }
        return Plat.ok(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || state.getValue(PART) != 0) {
            return null;
        }
        return kind == SKEE ? new SkeeBE(pos, state) : new HoopBE(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || state.getValue(PART) != 0) {
            return null;
        }
        boolean client = level.isClientSide();
        return (lvl, p, st, be) -> {
            if (be instanceof ArcadeBE a) {
                if (client) {
                    a.clientTick();
                } else {
                    a.serverTick();
                }
            }
        };
    }
}
