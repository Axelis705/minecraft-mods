package com.axelismon.mixin;

import com.axelismon.serie.ManoIsla;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderEyeItem.class)
public abstract class OjoEnderMixin {
    @Inject(method = "useOn", at = @At("RETURN"))
    private void axelismon$mano(UseOnContext c, CallbackInfoReturnable<InteractionResult> cir) {
        if (c.getLevel() instanceof ServerLevel w && cir.getReturnValue() != InteractionResult.PASS && ManoIsla.activa()) {
            ManoIsla.end(w, c.getClickedPos());
        }
    }
}
