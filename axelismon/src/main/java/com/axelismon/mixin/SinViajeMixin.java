package com.axelismon.mixin;

import com.axelismon.serie.ManoIsla;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Los portales no llevan a ningún lado (ni mientras la mano llega). */
@Mixin({NetherPortalBlock.class, EndPortalBlock.class})
public abstract class SinViajeMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void axelismon$sinViaje(ServerLevel w, Entity e, BlockPos p, CallbackInfoReturnable<DimensionTransition> cir) {
        // desde el Nether o el End sí se puede volver
        if (ManoIsla.activa() && w.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            cir.setReturnValue(null);
        }
    }
}
