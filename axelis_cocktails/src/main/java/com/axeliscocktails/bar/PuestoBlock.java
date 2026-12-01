package com.axeliscocktails.bar;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlock;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Una botella, copa o bebida puesta encima de una mesa o barra (Shift + clic derecho con ella en la mano). Clic derecho para tomarla de
 * nuevo. Se dibuja con su modelo 3D, girada hacia donde miraba quien la puso.
 */
public class PuestoBlock extends CoreBlock implements EntityBlock {
    private static final VoxelShape FORMA = Block.box(5, 0, 5, 11, 12, 11);

    public PuestoBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return FORMA;
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PuestoBE(pos, state);
    }

    /** Pone lo que se tiene en la mano encima del bloque al que se apunta. */
    public static InteractionResult poner(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (ctx.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        BlockPos pos = ctx.getClickedPos().above();
        if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(ctx.getClickedPos()).isFaceSturdy(level, ctx.getClickedPos(), Direction.UP)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, ModRegistry.PUESTO.get().defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof PuestoBE be) {
                ItemStack st = ctx.getItemInHand();
                be.objeto = st.copyWithCount(1);
                be.giro = ctx.getPlayer() == null ? 0 : 180 - ctx.getPlayer().getYRot();
                be.changed();
                if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) {
                    st.shrink(1);
                }
            }
            level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
        }
        return Plat.ok(level.isClientSide());
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PuestoBE be) {
            ItemStack st = be.objeto;
            be.objeto = ItemStack.EMPTY;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (!st.isEmpty()) {
                Plat.give(p, st);
            }
            level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.7F, 1.4F);
        }
        return Plat.ok(level.isClientSide());
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PuestoBE be && !be.objeto.isEmpty()) {
            Block.popResource(level, pos, be.objeto);
            be.objeto = ItemStack.EMPTY;
        }
    }

    @Override
    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
    }

    @Override
    protected BlockState onNeighbor(BlockState state, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && level instanceof LevelReader lr && !canSurvive(state, lr, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }
}
