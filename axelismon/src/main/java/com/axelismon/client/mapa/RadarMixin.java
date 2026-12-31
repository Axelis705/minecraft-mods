package com.axelismon.client.mapa;

import com.axelismon.client.IconoRadar;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Xaero dibuja una sola vez el ícono de cada criatura; para los Pokémon ponemos su cara, como la dibuja Cobblemon en la lista de tu equipo. */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.radar.icon.creator.render.form.item.RadarIconItemFormPrerenderer", remap = false)
public abstract class RadarMixin {
    @Inject(method = "prerender", at = @At("HEAD"), cancellable = true, remap = false)
    private void axelismon$pokemon(GuiGraphics g, EntityRenderer<?> r, EntityModel<?> m, Entity e, List<?> l, @Coerce Object p, CallbackInfoReturnable<Boolean> cir) {
        if (IconoRadar.es(e)) {
            cir.setReturnValue(IconoRadar.pintar(g, e));
        }
    }
}
