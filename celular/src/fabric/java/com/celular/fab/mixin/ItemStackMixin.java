package com.celular.fab.mixin;

import com.celular.fab.LivingEntityUseItemEvent;
import com.celular.mascota.MascotaEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Terminó de comer algo. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void celular$comio(Level level, LivingEntity quien, CallbackInfoReturnable<ItemStack> ci) {
        MascotaEvents.onEat(new LivingEntityUseItemEvent.Finish(quien, (ItemStack) (Object) this));
    }
}
