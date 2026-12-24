package com.axeliscore.mixin;

//#if MC >= 26.3
//$$ import com.axeliscore.shaders.client.Mundo26;
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//$$ import com.mojang.renderpearl.api.commands.RenderPass;
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.ModifyVariable;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ /** (26.3) Mientras se dibuja el mundo con los shaders propios, los programas de Minecraft se cambian por los del Core. */
//$$ @Mixin(value = RenderSystem.class, remap = false)
//$$ public abstract class SistemaMixin {
//$$     @ModifyVariable(method = "getCompiledPipeline", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
//$$     private static RenderPipeline axelis$programa(RenderPipeline p) {
//$$         return Mundo26.cambiar(p);
//$$     }
//$$
//$$     @Inject(method = "bindDefaultUniforms", at = @At("RETURN"), remap = false, require = 0)
//$$     private static void axelis$datos(RenderPass p, CallbackInfo r) {
//$$         Mundo26.uniformes(p);
//$$     }
//$$ }
//#endif
