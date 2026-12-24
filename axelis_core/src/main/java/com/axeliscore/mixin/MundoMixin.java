package com.axeliscore.mixin;

//#if MC >= 26.3
//$$ import com.axeliscore.shaders.client.Mundo26;
//$$ import com.mojang.renderpearl.api.commands.RenderPass;
//$$ import net.minecraft.client.renderer.LevelRenderer;
//$$ import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
//$$ import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ /** (26.3) Los momentos del dibujo del mundo que necesitan los shaders propios. */
//$$ @Mixin(value = LevelRenderer.class, remap = false)
//$$ public abstract class MundoMixin {
//$$     @Shadow(remap = false)
//$$     private void executeClassicTransparency(ChunkSectionsToRender t, FeatureRenderDispatcher.PreparedFrame c, RenderPass r) {
//$$     }
//$$
//$$     @Inject(method = "addMainPass", at = @At("HEAD"), remap = false, require = 0)
//$$     private void axelis$empezar(com.mojang.blaze3d.framegraph.FrameGraphBuilder f, FeatureRenderDispatcher.PreparedFrame c, com.mojang.renderpearl.api.buffers.GpuBufferSlice n,
//$$             ChunkSectionsToRender t, boolean d, CallbackInfo r) {
//$$         Mundo26.empezar(c, t);
//$$     }
//$$
//$$     @Inject(method = "prepareTranslucents", at = @At("RETURN"), remap = false, require = 0)
//$$     private void axelis$cielo(CallbackInfo r) {
//$$         Mundo26.despuesDelCielo();
//$$     }
//$$
//$$     @Inject(method = "executeClassicTransparency", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
//$$     private void axelis$agua(ChunkSectionsToRender t, FeatureRenderDispatcher.PreparedFrame c, RenderPass p, CallbackInfo r) {
//$$         if (Mundo26.antesDelAgua(p, n -> this.executeClassicTransparency(t, c, n))) {
//$$             r.cancel();
//$$         }
//$$     }
//$$
//$$     @Inject(method = "render", at = @At("RETURN"), remap = false, require = 0)
//$$     private void axelis$terminar(CallbackInfo r) {
//$$         Mundo26.terminar();
//$$     }
//$$ }
//#endif
