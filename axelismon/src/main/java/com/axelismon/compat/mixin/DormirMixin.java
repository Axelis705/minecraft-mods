package com.axelismon.compat.mixin;

import com.axelismon.Config;
import com.cobblemon.mod.common.api.storage.party.PartyStore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dormir ya no cura al equipo: para eso están las máquinas de las ciudades. */
@Mixin(value = PartyStore.class, remap = false)
public abstract class DormirMixin {
    @Inject(method = "didSleep", at = @At("HEAD"), cancellable = true)
    private void axelismon$sinCurar(CallbackInfo ci) {
        if (Config.actual.curarSoloEnMaquinas) {
            ci.cancel();
        }
    }
}
