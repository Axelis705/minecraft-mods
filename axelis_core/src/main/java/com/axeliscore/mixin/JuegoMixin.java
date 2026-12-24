package com.axeliscore.mixin;

//#if MC >= 26.3
//$$ import com.axeliscore.shaders.client.Mundo26;
//$$ import net.minecraft.client.renderer.GameRenderer;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ /** (26.3) El acabado de los shaders propios, después de la mano y antes de la interfaz. */
//$$ @Mixin(value = GameRenderer.class, remap = false)
//$$ public abstract class JuegoMixin {
//$$     @Inject(method = "applyPostEffects", at = @At("HEAD"), remap = false, require = 0)
//$$     private void axelis$acabado(CallbackInfo r) {
//$$         Mundo26.acabado();
//$$     }
//$$
//$$     @Inject(method = "useImprovedTransparency", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
//$$     private void axelis$transparencia(CallbackInfoReturnable<Boolean> r) {
//$$         if (Mundo26.transparenciaSimple()) {
//$$             r.setReturnValue(false);
//$$         }
//$$     }
//$$ }
//#endif
