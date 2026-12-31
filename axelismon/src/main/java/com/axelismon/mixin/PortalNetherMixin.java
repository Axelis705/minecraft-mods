package com.axelismon.mixin;

import com.axelismon.serie.ManoIsla;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.portal.PortalShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Un portal del Nether se acaba de prender (con mechero, fuego, rayo o dispensador): le avisa a la mano. */
@Mixin(PortalShape.class)
public abstract class PortalNetherMixin {
    @Shadow
    @Final
    private LevelAccessor level;
    @Shadow
    @Final
    private Direction rightDir;
    @Shadow
    private BlockPos bottomLeft;
    @Shadow
    private int height;
    @Shadow
    @Final
    private int width;

    @Inject(method = "createPortalBlocks", at = @At("TAIL"))
    private void axelismon$mano(CallbackInfo ci) {
        if (level instanceof ServerLevel w && bottomLeft != null && ManoIsla.activa()) {
            ManoIsla.nether(w, bottomLeft, rightDir, width, height);
        }
    }
}
