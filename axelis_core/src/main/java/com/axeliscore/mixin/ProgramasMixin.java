package com.axeliscore.mixin;

import org.spongepowered.asm.mixin.Mixin;

/** Cuando un programa de la tarjeta de video se arma o se borra, lo que se recordaba de él ya no vale (ver {@link UniformesMixin}). */
//#if MC < 1.21.2
@Mixin(value = com.mojang.blaze3d.platform.GlStateManager.class, remap = false)
//#else
//$$ @Mixin(value = net.minecraft.client.Minecraft.class, remap = false)
//#endif
public abstract class ProgramasMixin {
    //#if MC < 1.21.2
    @org.spongepowered.asm.mixin.injection.Inject(method = {"glLinkProgram", "glDeleteProgram"}, at = @org.spongepowered.asm.mixin.injection.At("HEAD"), remap = false, require = 0)
    private static void axelis$cambio(int programa, org.spongepowered.asm.mixin.injection.callback.CallbackInfo r) {
        com.axeliscore.rendimiento.client.Lugares.olvidar(programa);
    }
    //#endif
}
