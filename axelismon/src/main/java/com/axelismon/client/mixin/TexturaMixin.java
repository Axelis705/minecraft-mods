package com.axelismon.client.mixin;

import com.axelismon.client.Temas;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Cambia la textura de una ventana por la del estilo elegido (para los mods que no dibujan con GuiGraphics; lo demás va en LetrasMixin). */
@Mixin(RenderSystem.class)
public abstract class TexturaMixin {
    @ModifyVariable(method = "setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation axelismon$estilo(ResourceLocation r) {
        return Temas.cambiar(r);
    }
}
