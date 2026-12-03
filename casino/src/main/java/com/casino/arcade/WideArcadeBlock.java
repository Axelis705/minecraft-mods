package com.casino.arcade;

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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * La carrera de patos: un mueble de feria de tres bloques de ancho y dos de alto. Se coloca de un clic (ocupa los seis lugares) y se
 * rompe entero. El bloque del centro de abajo tiene el bloque-entidad. Al frente hay seis botones de colores: clic = apostar 1 moneda
 * a ese pato (agachado = 5). Clic en cualquier otro lado abre el tablero de apuestas.
 */
public class WideArcadeBlock extends UseBlock implements EntityBlock {
    public static final DirectionProperty FACING = ArcadeBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = ArcadeBlock.HALF;
    /** 0 = izquierda del jugador, 1 = centro, 2 = derecha. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    /** Los botones: centro en x (coordenadas de la máquina), altura y profundidad; radio. */
    public static final float BUTTON_Y = 0.64F, BUTTON_Z = 0.545F, BUTTON_R = 0.075F;

    public static float buttonX(int duck) {
        return -1.0F + 0.4F * duck;
    }

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public WideArcadeBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, HALF, PART);
    }

    /** Hacia dónde queda la derecha del jugador que está enfrente. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockPos masterOf(BlockPos pos, BlockState st) {
        BlockPos p = st.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        return p.relative(right(st.getValue(FACING)), 1 - st.getValue(PART));
    }

    private static BlockPos partPos(BlockPos master, Direction facing, int part, boolean upper) {
        BlockPos p = master.relative(right(facing), part - 1);
        return upper ? p.above() : p;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos master = ctx.getClickedPos();
        Level level = ctx.getLevel();
        for (int part = 0; part < 3; part++) {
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
        return defaultBlockState().setValue(FACING, facing).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PART, 1);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 3; part++) {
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
        for (int part = 0; part < 3; part++) {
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

    /** ¿En qué botón cayó el clic? (-1 en ninguno). */
    public static int buttonAt(BlockPos master, Direction facing, Vec3 hit) {
        double cx = master.getX() + 0.5, cz = master.getZ() + 0.5;
        Direction r = right(facing);
        double lx = (hit.x - cx) * r.getStepX() + (hit.z - cz) * r.getStepZ();
        double lz = (hit.x - cx) * facing.getStepX() + (hit.z - cz) * facing.getStepZ();
        double ly = hit.y - master.getY();
        if (ly < BUTTON_Y - 0.08 || ly > BUTTON_Y + 0.08 || lz < 0.40) {
            return -1;
        }
        for (int i = 0; i < com.casino.game.DuckRace.N; i++) {
            if (Math.abs(lx - buttonX(i)) < BUTTON_R + 0.06) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        BlockPos master = masterOf(pos, state);
        if (!(level.getBlockEntity(master) instanceof DuckRaceBE ducks)) {
            return InteractionResult.PASS;
        }
        int b = buttonAt(master, state.getValue(FACING), hit.getLocation());
        if (b >= 0) {
            if (level.isClientSide()) {
                ducks.pressedAt[b] = level.getGameTime();
            } else if (player instanceof ServerPlayer sp) {
                ducks.bet(sp, b, player.isShiftKeyDown() ? 5 : 1);
            }
        } else if (level.isClientSide()) {
            com.casino.plat.Net.onClient(() -> com.casino.client.ArcadeClient.openDucks(master));
        }
        return Plat.ok(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || state.getValue(PART) != 1) {
            return null;
        }
        return new DuckRaceBE(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || state.getValue(PART) != 1) {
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
