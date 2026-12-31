package com.celular.fab.mixin.client;

import com.celular.fab.Luz;
import net.minecraft.client.renderer.block.model.BlockElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockElement.class)
public abstract class BlockElementMixin implements Luz {
    @Unique
    private int celular$luz;

    @Override
    public int celular$luz() {
        return celular$luz;
    }

    @Override
    public void celular$luz(int v) {
        celular$luz = v;
    }
}
