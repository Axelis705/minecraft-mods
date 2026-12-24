package com.axeliscore.mixin;

import com.axeliscore.rendimiento.client.Tapadas;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cuando el juego ya decidió dibujar una criatura, se mira si está detrás de una pared (los dos nombres: el normal y el de 1.20.1). */
@Mixin(value = EntityRenderDispatcher.class, remap = false)
public abstract class CriaturasMixin {
    @Inject(method = {"shouldRender", "m_114397_"}, at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    //#if MC >= 26.1
    //$$ private void axelis$tapada(Entity e, Frustum f, double x, double y, double z, float parcial, CallbackInfoReturnable<Boolean> r) {
    //#else
    private void axelis$tapada(Entity e, Frustum f, double x, double y, double z, CallbackInfoReturnable<Boolean> r) {
    //#endif
        if (r.getReturnValueZ() && Tapadas.criatura(e, x, y, z)) {
            r.setReturnValue(false);
        }
    }
}
