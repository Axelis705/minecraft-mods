package com.celular.fab.mixin.client;

import com.celular.fab.Luz;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guarda en cada cara la luz propia de su pieza (en el mismo lugar donde el juego pone la luz de un bloque). */
@Mixin(BlockModel.class)
public abstract class BlockModelMixin {
    @Inject(method = "bakeFace", at = @At("RETURN"))
    private static void celular$luz(BlockElement e, BlockElementFace f, TextureAtlasSprite s, Direction d, ModelState m, CallbackInfoReturnable<BakedQuad> ci) {
        int luz = ((Luz) e).celular$luz();
        if (luz != 0) {
            int[] v = ci.getReturnValue().getVertices();
            for (int i = 6; i < v.length; i += v.length / 4) {
                v[i] = luz;
            }
        }
    }
}
