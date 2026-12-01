package com.axeliscocktails.bar;

import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.util.Util;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Máquina de soda: se llena con una cubeta de agua (8 botellas) y con una botella vacía sale agua mineral con gas (soda), base de los
 * refrescos y de varios cócteles.
 */
public class DispensadorBlock extends Orientado implements InfoBlock {
    public static final IntegerProperty AGUA = IntegerProperty.create("agua", 0, 8);

    public DispensadorBlock(Properties props) {
        super(props, Shapes.or(Block.box(2, 0, 3, 14, 14, 14), Block.box(6, 4, 1, 10, 7, 3)));
        registerDefaultState(defaultBlockState().setValue(AGUA, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(AGUA);
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        ItemStack st = p.getItemInHand(hand);
        int agua = s.getValue(AGUA);
        if (st.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, s.setValue(AGUA, 8), 3);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, 1F);
                if (!p.getAbilities().instabuild) {
                    p.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
            }
            return Plat.ok(level.isClientSide());
        }
        if (st.is(Items.GLASS_BOTTLE)) {
            if (agua <= 0) {
                if (!level.isClientSide()) {
                    Plat.msg(p, Component.translatable("axelis_cocktails.soda.vacia"), true);
                }
                return Plat.ok(level.isClientSide());
            }
            if (!level.isClientSide()) {
                level.setBlock(pos, s.setValue(AGUA, agua - 1), 3);
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.BLOCKS, 1F, 1.4F);
                Util.gastarUno(p, st);
                Util.devolver(p, hand, ModRegistry.stack(Licor.SODA.itemId()));
            }
            return Plat.ok(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        int agua = s.getValue(AGUA);
        card.bar(Component.translatable("axelis_cocktails.soda.agua"), agua / 8F, 0xFF7FC8FF, agua + "/8");
        card.hint(Component.translatable(agua > 0 ? "axelis_cocktails.soda.pista" : "axelis_cocktails.soda.llenar"));
    }
}
