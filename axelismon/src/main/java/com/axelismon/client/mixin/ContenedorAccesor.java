package com.axelismon.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContenedorAccesor {
    @Accessor("leftPos")
    int axelismon$izquierda();

    @Accessor("topPos")
    int axelismon$arriba();
}
