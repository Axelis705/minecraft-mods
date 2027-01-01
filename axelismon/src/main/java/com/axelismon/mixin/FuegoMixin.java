package com.axelismon.mixin;

import com.axelismon.serie.Proteccion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El fuego (un rayo, lava) no quema las casas de la isla. */
@Mixin(FireBlock.class)
public abstract class FuegoMixin {
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void axelismon$noQuema(Level w, BlockPos p, int fuerza, RandomSource azar, int edad, CallbackInfo ci) {
        if (Proteccion.aguanta(w, p)) {
            ci.cancel();
        }
    }
}
