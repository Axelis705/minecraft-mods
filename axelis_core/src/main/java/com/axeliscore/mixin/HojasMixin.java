package com.axeliscore.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;

/** Las hojas que tocan otras hojas no dibujan la cara que comparten (solo hasta 1.21.1: después el juego trae su propia opción). */
@Mixin(LeavesBlock.class)
public abstract class HojasMixin extends Block {
    private HojasMixin(Properties p) {
        super(p);
    }

    //#if MC < 1.21.2
    @Override
    public boolean skipRendering(net.minecraft.world.level.block.state.BlockState yo, net.minecraft.world.level.block.state.BlockState otro,
            net.minecraft.core.Direction lado) {
        return com.axeliscore.rendimiento.client.RendimientoCliente.hojas && otro.getBlock() instanceof LeavesBlock || super.skipRendering(yo, otro, lado);
    }
    //#endif
}
