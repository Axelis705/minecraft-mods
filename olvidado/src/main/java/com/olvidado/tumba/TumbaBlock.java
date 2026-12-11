package com.olvidado.tumba;

import com.olvidado.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** La tumba: una lápida de piedra sobre un montoncito de tierra. Clic derecho (su dueño): recupera sus cosas. */
public class TumbaBlock extends UseBlock implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape NS = Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(2, 2, 6, 14, 14, 10));
    private static final VoxelShape EW = Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(6, 2, 2, 10, 14, 14));

    public TumbaBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return s.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TumbaBE(pos, state);
    }

    @Override
    protected InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof TumbaBE be) {
            Tumba.abrir(sp, level, pos, be);
        }
        return com.olvidado.plat.Plat.ok(level.isClientSide());
    }

    //#if MC < 1.21.5
    @Override
    public void onRemove(BlockState st, Level level, BlockPos pos, BlockState nuevo, boolean moving) {
        if (!st.is(nuevo.getBlock()) && level.getBlockEntity(pos) instanceof TumbaBE be) {
            be.soltar(level, pos);
        }
        super.onRemove(st, level, pos, nuevo, moving);
    }
    //#endif
}
