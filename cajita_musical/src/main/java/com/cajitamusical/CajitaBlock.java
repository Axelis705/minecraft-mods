package com.cajitamusical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** La cajita: clic derecho la abre (empieza todo) y otro clic la cierra (todo vuelve a como estaba). */
public class CajitaBlock extends BaseEntityBlock {
    /** Hacia dónde mira el frente (de donde sale el camino). */
    public static final DirectionProperty FRENTE = HorizontalDirectionalBlock.FACING;
    /** Cuánta luz da (solo cambia en el cliente, mientras se abre). */
    public static final IntegerProperty LUZ = IntegerProperty.create("luz", 0, 12);
    private static final VoxelShape X = Block.box(3, 0, 1.5, 13, 9, 14.5), Z = Block.box(1.5, 0, 3, 14.5, 9, 13);

    public CajitaBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FRENTE, Direction.NORTH).setValue(LUZ, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FRENTE, LUZ);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FRENTE, c.getHorizontalDirection());
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FRENTE, r.rotate(s.getValue(FRENTE)));
    }

    @Override
    public BlockState mirror(BlockState s, Mirror m) {
        return s.rotate(m.getRotation(s.getValue(FRENTE)));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(FRENTE).getAxis() == Direction.Axis.X ? X : Z;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new CajitaBE(p, s);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, CajitaMusical.CAJITA_BE.get(), CajitaBE::tick);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player j, InteractionHand h, BlockHitResult r) {
        if (h != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!l.isClientSide && l.getBlockEntity(p) instanceof CajitaBE b && b.tocar()) {
            l.playSound(null, p, b.abierta() ? CajitaMusical.S_ABRIR.get() : CajitaMusical.S_CERRAR.get(), SoundSource.BLOCKS, 0.8F, 1F);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
