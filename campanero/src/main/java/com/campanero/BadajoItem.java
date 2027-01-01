package com.campanero;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** El badajo que le falta a una campana: al ponerlo en el piso aparece El Campanero, dormido, a unos pasos. */
public class BadajoItem extends Item {
    public BadajoItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel l)) {
            return InteractionResult.SUCCESS;
        }
        Vec3 donde = Vec3.atBottomCenterOf(c.getClickedPos().relative(c.getClickedFace()));
        Campanero.invocar(l, donde, c.getRotation() + 180F, true);
        if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild) {
            c.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("item.campanero.badajo.texto").withStyle(ChatFormatting.GRAY));
    }
}
