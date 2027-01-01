package com.axelismon.compat.mixin;

import com.axelismon.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sin el botón Bank: el servidor tampoco acepta que le vendan objetos, aunque alguien lo pida por otro lado. */
@Pseudo
@Mixin(targets = {"fr.harmex.cobbledollars.common.network.handlers.server.OpenBankHandler", "fr.harmex.cobbledollars.common.network.handlers.server.SellHandler"}, remap = false)
public abstract class VenderMixin {
    @Inject(method = "handle*", at = @At("HEAD"), cancellable = true, remap = false)
    private void axelismon$no(CallbackInfo ci) {
        if (!Config.actual.venderObjetos) {
            ci.cancel();
        }
    }
}
