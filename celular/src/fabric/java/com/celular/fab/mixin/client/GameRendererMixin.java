package com.celular.fab.mixin.client;

import com.celular.client.ClientGameEvents;
import com.celular.fab.ViewportEvent;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El zoom de la cámara del celular. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double celular$zoom(double fov, Camera c, float pt, boolean configurado) {
        var e = new ViewportEvent.ComputeFov(fov, configurado);
        ClientGameEvents.onFov(e);
        return e.getFOV();
    }
}
