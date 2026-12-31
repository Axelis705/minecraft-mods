package com.celular.fab;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public final class LivingDeathEvent {
    private final LivingEntity e;
    private final DamageSource s;

    public LivingDeathEvent(LivingEntity e, DamageSource s) {
        this.e = e;
        this.s = s;
    }

    public LivingEntity getEntity() {
        return e;
    }

    public DamageSource getSource() {
        return s;
    }
}
