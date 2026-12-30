package com.axelismon.client.mixin;

import com.axelismon.client.Temas;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** En los estilos oscuros, los letreros de las ventanas ("Inventario", "Horno") van claros. */
@Mixin(GuiGraphics.class)
public abstract class LetrasMixin {
    @ModifyVariable(method = {
            "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
            "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I"
    }, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int axelismon$letra(int color) {
        return Temas.letra(color);
    }

    /** Las texturas de las ventanas, según el estilo elegido. */
    @ModifyVariable(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation axelismon$textura(ResourceLocation r) {
        return Temas.cambiar(r);
    }
}
