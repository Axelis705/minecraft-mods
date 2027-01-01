package com.axelismon.mixin;

import com.axelismon.serie.Proteccion;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Los retoños que trae la isla son de adorno (hay muchos pegados a las casas): no crecen solos. Los que planta un jugador, sí. */
@Mixin(SaplingBlock.class)
public abstract class RetonoMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void axelismon$adorno(BlockState b, ServerLevel w, BlockPos p, RandomSource azar, CallbackInfo ci) {
        if (Proteccion.activa(w) && !Proteccion.puesto(w, p)) {
            ci.cancel();
        }
    }
}
