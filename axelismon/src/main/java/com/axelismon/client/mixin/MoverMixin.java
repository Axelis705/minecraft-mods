package com.axelismon.client.mixin;

import com.axelismon.client.Muros;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class MoverMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 axelismon$muros(Vec3 paso) {
        return Muros.frenar((Entity) (Object) this, paso);
    }
}
