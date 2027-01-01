package com.axelismon.client.mixin;

import com.axelismon.client.ManoCliente;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El suelo tiembla un poco cuando sale la mano y cuando pega. */
@Mixin(Camera.class)
public abstract class CamaraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    private Entity entity;

    /** En el viaje rápido se ve desde más lejos, para que salga completo el Pokémon. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
    private float axelismon$lejos(float d) {
        return entity != null && entity.getVehicle() instanceof com.axelismon.Vuelo ? d * 2.3f : d;
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void axelismon$tiembla(BlockGetter w, Entity e, boolean lejos, boolean espejo, float pt, CallbackInfo ci) {
        float f = ManoCliente.temblor(e, pt);
        if (f > 0.01f) {
            float t = (e.tickCount + pt) * 2.1f;
            setRotation(yRot + f * (float) Math.sin(t * 1.7f), xRot + f * (float) Math.cos(t * 2.3f));
        }
    }
}
