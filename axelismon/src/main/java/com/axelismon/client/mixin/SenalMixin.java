package com.axelismon.client.mixin;

import com.axelismon.client.Marcas;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La rueda del ratón también señala para el equipo. Usa la misma tecla que tenga "Elegir bloque". */
@Mixin(Minecraft.class)
public abstract class SenalMixin {
    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void axelismon$senala(CallbackInfo ci) {
        if (Marcas.senalar()) {
            ci.cancel();
        }
    }
}
