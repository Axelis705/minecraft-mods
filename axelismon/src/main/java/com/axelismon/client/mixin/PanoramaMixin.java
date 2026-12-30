package com.axelismon.client.mixin;

import com.axelismon.client.Fondo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opciones, mundos y servidores llevan el mismo fondo que la pantalla de inicio (el menú clásico conserva el suyo). */
@Mixin(Screen.class)
public abstract class PanoramaMixin {
    @Shadow
    public int width;
    @Shadow
    public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void axelismon$fondo(GuiGraphics g, float pt, CallbackInfo ci) {
        if (Fondo.propio()) {
            Fondo.dibujar(g, width, height, false);
            ci.cancel();
        }
    }
}
