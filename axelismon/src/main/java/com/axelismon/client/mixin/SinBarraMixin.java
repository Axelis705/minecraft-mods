package com.axelismon.client.mixin;

import com.axelismon.client.PantallaCharla;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mientras habla un personaje no se dibujan la barra ni los corazones, que quedarían debajo de sus palabras. */
@Mixin(Gui.class)
public abstract class SinBarraMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void axelismon$sinBarra(GuiGraphics g, DeltaTracker t, CallbackInfo ci) {
        if (PantallaCharla.abierta()) {
            ci.cancel();
        }
    }
}
