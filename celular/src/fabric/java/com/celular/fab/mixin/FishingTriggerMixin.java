package com.celular.fab.mixin;

import com.celular.fab.ItemFishedEvent;
import com.celular.mascota.MascotaEvents;
import net.minecraft.advancements.critereon.FishingRodHookedTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;

/** Pescó algo (cuando solo engancha a una criatura la lista llega vacía). */
@Mixin(FishingRodHookedTrigger.class)
public abstract class FishingTriggerMixin {
    @Inject(method = "trigger", at = @At("HEAD"))
    private void celular$pesco(ServerPlayer p, ItemStack cana, FishingHook anzuelo, Collection<ItemStack> botin, CallbackInfo ci) {
        if (!botin.isEmpty()) {
            MascotaEvents.onFish(new ItemFishedEvent(p));
        }
    }
}
