package com.axelismon.mixin;

import com.axelismon.Vuelo;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** De la canasta no se baja uno a medio vuelo por agacharse. */
@Mixin(Player.class)
public abstract class BajarseMixin {
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void axelismon$enVuelo(CallbackInfoReturnable<Boolean> cir) {
        if (((Player) (Object) this).getVehicle() instanceof Vuelo) {
            cir.setReturnValue(false);
        }
    }
}
