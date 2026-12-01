package com.axeliscocktails.bar;

import com.axeliscocktails.item.BebidaItem;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** Estante de pared para lucir tres botellas: clic con una botella la pone en el lugar señalado; con la mano vacía se toma. */
public class EstanteBlock extends Orientado implements EntityBlock {
    public EstanteBlock(Properties props) {
        super(props, Shapes.or(Block.box(0, 2, 9, 16, 4, 16), Block.box(0, 4, 15, 16, 14, 16)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EstanteBE(pos, state);
    }

    /** Cuál de los tres lugares se señaló (0 izquierda, 2 derecha, viéndolo de frente). */
    private static int lugar(BlockState s, BlockPos pos, BlockHitResult hit) {
        Direction f = s.getValue(FRENTE);
        double x = hit.getLocation().x - pos.getX(), z = hit.getLocation().z - pos.getZ();
        double t = switch (f) {
            case NORTH -> 1 - x;
            case SOUTH -> x;
            case EAST -> 1 - z;
            default -> z;
        };
        return Math.max(0, Math.min(2, (int) (t * 3)));
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof EstanteBE be)) {
            return InteractionResult.PASS;
        }
        int i = lugar(s, pos, hit);
        ItemStack st = p.getItemInHand(hand);
        if (st.getItem() instanceof BebidaItem && be.botellas[i].isEmpty()) {
            if (!level.isClientSide()) {
                be.botellas[i] = st.copyWithCount(1);
                if (!p.getAbilities().instabuild) {
                    st.shrink(1);
                }
                be.changed();
                level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
            }
            return Plat.ok(level.isClientSide());
        }
        if (st.isEmpty() && !be.botellas[i].isEmpty()) {
            if (!level.isClientSide()) {
                Plat.give(p, be.botellas[i]);
                be.botellas[i] = ItemStack.EMPTY;
                be.changed();
                level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.7F, 1.3F);
            }
            return Plat.ok(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EstanteBE be) {
            for (int i = 0; i < 3; i++) {
                if (!be.botellas[i].isEmpty()) {
                    Block.popResource(level, pos, be.botellas[i]);
                    be.botellas[i] = ItemStack.EMPTY;
                }
            }
        }
    }
}
