package com.axelismon.mixin;

import com.axelismon.serie.Proteccion;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Los enderman no se llevan bloques de la isla. */
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public abstract class EndermanMixin {
    @Shadow
    @Final
    private EnderMan enderman;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void axelismon$noSeLoLleva(CallbackInfoReturnable<Boolean> cir) {
        if (Proteccion.activa(enderman.level())) {
            cir.setReturnValue(false);
        }
    }
}
