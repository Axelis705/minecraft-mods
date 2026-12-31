package com.axelismon.client.mapa;

import com.axelismon.client.IconoRadar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Xaero pregunta qué objeto representa a cada criatura: para un Pokémon, su propio modelo en chiquito (el que ya trae Cobblemon). */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.radar.icon.creator.render.form.item.RadarIconItemFormPrerenderer", remap = false)
public abstract class RadarMixin {
    @Inject(method = "getSelfItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void axelismon$pokemon(Entity e, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack s = IconoRadar.objeto(e);
        if (!s.isEmpty()) {
            cir.setReturnValue(s);
        }
    }
}
