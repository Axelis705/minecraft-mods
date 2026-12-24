package com.axeliscore.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** El momento justo después de dibujar el mundo y la mano, y antes de la interfaz: el acabado de los shaders propios. */
@Mixin(value = LevelRenderer.class, remap = false)
public abstract class AcabadoMixin {
    //#if MC < 1.21.2
    @org.spongepowered.asm.mixin.injection.Inject(method = {"doEntityOutline", "m_109769_"},
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"), remap = false, require = 0)
    private void axelis$acabado(org.spongepowered.asm.mixin.injection.callback.CallbackInfo r) {
        com.axeliscore.shaders.client.Sombreado.acabado();
    }
    //#endif
}
