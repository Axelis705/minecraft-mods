package com.axeliscore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Lo mismo que {@link HojasMixin} con Embeddium, que decide las caras por su cuenta (si no está instalado, no se pone nada). */
@Pseudo
@Mixin(targets = {"me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache",
        "org.embeddedt.embeddium.impl.render.chunk.compile.pipeline.BlockOcclusionCache"}, remap = false)
public abstract class HojasEmbeddiumMixin {
    //#if MC < 1.21.2
    @org.spongepowered.asm.mixin.injection.Inject(method = "shouldDrawSide", at = @org.spongepowered.asm.mixin.injection.At("HEAD"),
            cancellable = true, remap = false, require = 0)
    private void axelis$hojas(net.minecraft.world.level.block.state.BlockState yo, net.minecraft.world.level.BlockGetter mundo,
            net.minecraft.core.BlockPos aqui, net.minecraft.core.Direction lado,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> r) {
        if (com.axeliscore.rendimiento.client.Hojas.sobra(yo, mundo, aqui, lado)) {
            r.setReturnValue(false);
        }
    }
    //#endif
}
