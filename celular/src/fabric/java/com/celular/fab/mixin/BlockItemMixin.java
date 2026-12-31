package com.celular.fab.mixin;

import com.celular.fab.BlockEvent;
import com.celular.mascota.MascotaEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Un jugador puso un bloque (para contar lo que siembra). */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void celular$puso(BlockPlaceContext c, CallbackInfoReturnable<InteractionResult> ci) {
        if (ci.getReturnValue().consumesAction() && c.getPlayer() instanceof ServerPlayer p) {
            MascotaEvents.onPlace(new BlockEvent.EntityPlaceEvent(p, c.getLevel().getBlockState(c.getClickedPos())));
        }
    }
}
