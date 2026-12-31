package com.celular.fab;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public final class EntityRenderersEvent {
    public static final class RegisterRenderers {
        public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> t, EntityRendererProvider<T> r) {
            EntityRendererRegistry.register(t, r);
        }
    }
}
