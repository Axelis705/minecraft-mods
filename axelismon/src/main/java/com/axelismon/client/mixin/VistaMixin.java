package com.axelismon.client.mixin;

import com.axelismon.client.PantallaCharla;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Al hablar con un personaje, la cámara se acerca y no se ve la mano. */
@Mixin(GameRenderer.class)
public abstract class VistaMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void axelismon$cerca(Camera c, float pt, boolean ajuste, CallbackInfoReturnable<Double> cir) {
        if (ajuste) {
            cir.setReturnValue(PantallaCharla.vista(cir.getReturnValue()));
        }
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void axelismon$sinMano(Camera c, float pt, Matrix4f m, CallbackInfo ci) {
        if (PantallaCharla.abierta()) {
            ci.cancel();
        }
    }
}
