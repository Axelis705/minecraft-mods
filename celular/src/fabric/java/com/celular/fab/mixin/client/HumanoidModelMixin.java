package com.celular.fab.mixin.client;

import com.celular.fab.Pose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Los brazos de quien usa el celular. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "poseRightArm", at = @At("HEAD"), cancellable = true)
    private void celular$derecho(LivingEntity e, CallbackInfo ci) {
        if (Pose.poner((HumanoidModel<?>) (Object) this, e, HumanoidArm.RIGHT)) {
            ci.cancel();
        }
    }

    @Inject(method = "poseLeftArm", at = @At("HEAD"), cancellable = true)
    private void celular$izquierdo(LivingEntity e, CallbackInfo ci) {
        if (Pose.poner((HumanoidModel<?>) (Object) this, e, HumanoidArm.LEFT)) {
            ci.cancel();
        }
    }
}
