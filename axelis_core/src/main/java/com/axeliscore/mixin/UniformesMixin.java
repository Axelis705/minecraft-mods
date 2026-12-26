package com.axeliscore.mixin;

import org.spongepowered.asm.mixin.Mixin;

/**
 * Cada vez que Minecraft usa un shader le pregunta a la tarjeta de video en qué lugar está cada una de sus texturas, aunque nunca cambia. Con
 * las de NVIDIA esa pregunta obliga a esperar a que terminen todas las órdenes pendientes, cientos de veces por cuadro. Aquí se recuerda la
 * respuesta ({@link com.axeliscore.rendimiento.client.Lugares}).
 */
//#if MC < 1.21.2
@Mixin(value = com.mojang.blaze3d.shaders.Uniform.class, remap = false)
//#else
//$$ @Mixin(value = net.minecraft.client.Minecraft.class, remap = false)
//#endif
public abstract class UniformesMixin {
    //#if MC < 1.21.2
    @org.spongepowered.asm.mixin.injection.Inject(method = {"glGetUniformLocation", "m_85624_"}, at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true,
            remap = false, require = 0)
    private static void axelis$lugar(int programa, CharSequence nombre, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> r) {
        r.setReturnValue(com.axeliscore.rendimiento.client.Lugares.de(programa, nombre));
    }
    //#endif
}
