package com.axelismon.compat.mixin;

import com.axelismon.serie.Permisos;
import com.cobblemon.mod.common.api.riding.behaviour.RidingController;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sin el permiso de vuelo, un Pokémon montado no despega. */
@Mixin(value = RidingController.class, remap = false)
public abstract class DespegueMixin {
    @Inject(method = "canTransitionToAir", at = @At("HEAD"), cancellable = true)
    private void axelismon$permiso(LivingEntity e, CallbackInfoReturnable<Boolean> cir) {
        if (!Permisos.VUELO.tiene(e)) {
            cir.setReturnValue(false);
        }
    }
}
