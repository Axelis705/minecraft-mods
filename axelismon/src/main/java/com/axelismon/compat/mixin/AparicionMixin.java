package com.axelismon.compat.mixin;

import com.axelismon.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Los avisos en inglés de Cobblemon Spawn Notification se callan: los nuestros (ver CobblemonRaros) dicen de quién es. */
@Pseudo
@Mixin(targets = "us.timinc.mc.cobblemon.spawnnotification.Broadcaster", remap = false)
public abstract class AparicionMixin {
    @Inject(method = "broadcast", at = @At("HEAD"), cancellable = true, remap = false)
    private void axelismon$callado(CallbackInfo ci) {
        if (Config.actual.rarosConDueno) {
            ci.cancel();
        }
    }
}
