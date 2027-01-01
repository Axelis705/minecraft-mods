package com.axelismon.mixin;

import com.axelismon.serie.Parcelas;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Revisa la protección justo al poner un bloque: así, con un bloque en la mano, se siguen pudiendo abrir cofres, puertas y PCs. */
@Mixin(BlockItem.class)
public abstract class PonerBloqueMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void axelismon$protegido(BlockPlaceContext ctx, CallbackInfoReturnable<InteractionResult> cir) {
        if (ctx.getPlayer() != null && !Parcelas.alPoner(ctx.getPlayer(), ctx.getLevel(), ctx.getClickedPos())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /** Lo que pone un jugador sí se puede quitar después. */
    @Inject(method = "place", at = @At("RETURN"))
    private void axelismon$puesto(BlockPlaceContext ctx, CallbackInfoReturnable<InteractionResult> cir) {
        if (!ctx.getLevel().isClientSide && cir.getReturnValue().consumesAction()) {
            com.axelismon.serie.Proteccion.alPuesto(ctx.getLevel(), ctx.getClickedPos());
        }
    }
}
