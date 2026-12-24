package com.axeliscore.mixin;

import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;

/** Las caras de hojas que quedan muy adentro del árbol no se dibujan (solo hasta 1.21.1: después el juego trae su propia opción). */
@Mixin(value = Block.class, remap = false)
public abstract class HojasMixin {
    //#if MC < 1.21.2
    @org.spongepowered.asm.mixin.injection.Inject(method = {"shouldRenderFace", "m_152444_"},
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void axelis$hojas(net.minecraft.world.level.block.state.BlockState yo, net.minecraft.world.level.BlockGetter mundo,
            net.minecraft.core.BlockPos aqui, net.minecraft.core.Direction lado, net.minecraft.core.BlockPos otro,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> r) {
        if (com.axeliscore.rendimiento.client.Hojas.sobra(yo, mundo, aqui, lado)) {
            r.setReturnValue(false);
        }
    }
    //#endif
}
