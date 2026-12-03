package com.casino.arcade;

import com.casino.decor.Shapes;
import com.casino.plat.Plat;
import com.casino.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Las máquinas de la sala recreativa: un bloque de ancho y dos de alto (como la tragamonedas). La mitad de abajo tiene el
 * bloque-entidad; lo que se mueve (garra, monedas, bolitas, pantalla) lo dibujan los renderizadores de {@code ArcadeRenderers}.
 */
public class ArcadeBlock extends UseBlock implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final int CLAW = 0;
    public static final int PUSHER = 1;
    public static final int PACHINKO = 2;
    public static final int DUCKS = 3;
    private static final Map<Direction, VoxelShape> SHAPE = Shapes.rotated(new double[]{0.5, 0, 0.5, 15.5, 16, 15.5});

    private final int kind;

    public ArcadeBlock(Properties props, int kind) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    public int kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, HALF);
    }

    public static BlockPos masterOf(BlockPos pos, BlockState st) {
        return st.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (!level.isInWorldBounds(p.above()) || !level.getBlockState(p.above()).canBeReplaced(ctx)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    private void removeOther(Level level, BlockPos pos, BlockState state) {
        BlockPos other = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        BlockState s = level.getBlockState(other);
        if (s.is(this) && s.getValue(HALF) != state.getValue(HALF)) {
            level.setBlock(other, Blocks.AIR.defaultBlockState(), 35);
        }
    }

    @Override
    //#if MC >= 1.20.2
    //$$ public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
    //#else
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
    //#endif
        if (!level.isClientSide()) {
            removeOther(level, pos, state);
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
    //$$     removeOther(level, pos, state);
    //$$     super.affectNeighborsAfterRemoval(state, level, pos, moved);
    //$$ }
    //#else
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            removeOther(level, pos, state);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
    //#endif

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return SHAPE.get(s.getValue(FACING));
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
        switch (kind) {
            case CLAW -> {
                if (!(be instanceof ClawBE claw)) {
                    return InteractionResult.PASS;
                }
                if (player.isShiftKeyDown()) {
                    if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                        claw.interactSpecial(sp);
                    }
                } else if (level.isClientSide()) {
                    com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openClaw(master));
                }
            }
            case PUSHER -> {
                if (!level.isClientSide() && be instanceof PusherBE pusher && player instanceof ServerPlayer sp) {
                    pusher.insert(sp);
                }
            }
            case PACHINKO -> {
                if (level.isClientSide() && be instanceof PachinkoBE) {
                    com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openPachinko(master));
                }
            }
            default -> {
                if (level.isClientSide() && be instanceof DuckRaceBE) {
                    com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openDucks(master));
                }
            }
        }
        return Plat.ok(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return null;
        }
        return switch (kind) {
            case CLAW -> new ClawBE(pos, state);
            case PUSHER -> new PusherBE(pos, state);
            case PACHINKO -> new PachinkoBE(pos, state);
            default -> new DuckRaceBE(pos, state);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) {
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
