package com.celular.fab.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Al dibujar un objeto, la cara usa la luz más fuerte entre la del lugar y la suya (la pantalla prendida se ve de noche). */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @WrapOperation(method = "renderQuadList", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData("
            + "Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFFII)V"))
    private void celular$luz(VertexConsumer vc, PoseStack.Pose p, BakedQuad q, float r, float g, float b, float a, int luz, int ov, Operation<Void> op) {
        int[] v = q.getVertices();
        int suya = v.length > 6 ? v[6] : 0;
        if (suya != 0) {
            luz = Math.max(luz & 0xFFFF, suya & 0xFFFF) | Math.max(luz >>> 16, suya >>> 16) << 16;
        }
        op.call(vc, p, q, r, g, b, a, luz, ov);
    }
}
