package com.axelismon.client.mixin;

import com.axelismon.client.Temas;
import net.minecraft.client.gui.GuiSpriteManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** La flecha y la llama del horno, sin el recuadro gris que traen de fábrica. */
@Mixin(GuiSpriteManager.class)
public abstract class SpriteMixin {
    @ModifyVariable(method = "getSprite", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation axelismon$sprite(ResourceLocation r) {
        return Temas.sprite(r);
    }
}
