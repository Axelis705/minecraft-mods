package com.celular.fab.mixin;

import com.celular.fab.AdvancementEvent;
import com.celular.xcraft.XcraftEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Consiguió un logro completo. */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
    @Shadow
    private ServerPlayer player;

    @Inject(method = "award", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/AdvancementRewards;grant(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private void celular$logro(AdvancementHolder a, String criterio, CallbackInfoReturnable<Boolean> ci) {
        XcraftEvents.onAdvancement(new AdvancementEvent.AdvancementEarnEvent(player, a));
    }
}
