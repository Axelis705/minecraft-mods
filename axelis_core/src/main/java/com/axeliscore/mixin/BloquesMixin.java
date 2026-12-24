package com.axeliscore.mixin;

import com.axeliscore.rendimiento.client.Tapadas;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** Los bloques con dibujo propio (cofres, letreros, camas, estandartes...) que están detrás de una pared no se dibujan. */
@Mixin(value = BlockEntityRenderDispatcher.class, remap = false)
public abstract class BloquesMixin {
    //#if MC >= 26.1
    //$$ @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    //$$ private void axelis$tapado(BlockEntity b, float parcial, net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay o,
    //$$         boolean otro, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Object> r) {
    //$$     if (Tapadas.bloque(b)) {
    //$$         r.setReturnValue(null);
    //$$     }
    //$$ }
    //#else
    @Inject(method = {"render", "m_112267_"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void axelis$tapado(BlockEntity b, float parcial, com.mojang.blaze3d.vertex.PoseStack p,
            net.minecraft.client.renderer.MultiBufferSource s, org.spongepowered.asm.mixin.injection.callback.CallbackInfo r) {
        if (Tapadas.bloque(b)) {
            r.cancel();
        }
    }
    //#endif
}
