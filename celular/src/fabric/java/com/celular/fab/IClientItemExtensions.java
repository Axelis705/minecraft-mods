package com.celular.fab;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface IClientItemExtensions {
    Pose getArmPose(LivingEntity who, InteractionHand hand, ItemStack stack);
}
