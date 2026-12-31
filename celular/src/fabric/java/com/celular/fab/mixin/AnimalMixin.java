package com.celular.fab.mixin;

import com.celular.fab.BabyEntitySpawnEvent;
import com.celular.mascota.MascotaEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nació una cría porque un jugador les dio de comer. */
@Mixin(Animal.class)
public abstract class AnimalMixin {
    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
    private void celular$cria(ServerLevel level, Animal otro, AgeableMob cria, CallbackInfo ci) {
        ServerPlayer p = ((Animal) (Object) this).getLoveCause();
        if (p == null) {
            p = otro.getLoveCause();
        }
        if (p != null) {
            MascotaEvents.onBaby(new BabyEntitySpawnEvent(p));
        }
    }
}
