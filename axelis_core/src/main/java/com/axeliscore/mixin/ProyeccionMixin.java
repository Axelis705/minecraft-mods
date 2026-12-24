package com.axeliscore.mixin;

//#if MC >= 26.3
//$$ import com.axeliscore.shaders.client.Mundo26;
//$$ import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//$$ import net.minecraft.client.renderer.ProjectionMatrixBuffer;
//$$ import org.joml.Matrix4f;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ /** (26.3) La proyección del mundo, con el vaivén al caminar: Minecraft ya no la guarda en ningún lado que se pueda leer. */
//$$ @Mixin(value = ProjectionMatrixBuffer.class, remap = false)
//$$ public abstract class ProyeccionMixin {
//$$     @Inject(method = "getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;", at = @At("HEAD"), remap = false, require = 0)
//$$     private void axelis$proyeccion(Matrix4f m, CallbackInfoReturnable<GpuBufferSlice> r) {
//$$         Mundo26.proyeccion(m);
//$$     }
//$$ }
//#endif
