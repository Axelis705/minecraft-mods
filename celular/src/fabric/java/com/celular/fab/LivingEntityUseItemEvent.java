package com.celular.fab;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class LivingEntityUseItemEvent {
    public static final class Finish {
        private final LivingEntity e;
        private final ItemStack s;

        public Finish(LivingEntity e, ItemStack s) {
            this.e = e;
            this.s = s;
        }

        public LivingEntity getEntity() {
            return e;
        }

        public ItemStack getItem() {
            return s;
        }
    }

    private LivingEntityUseItemEvent() {
    }
}
