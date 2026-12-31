package com.celular.fab;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Collection;

/** Las listas de objetos, bloques, sonidos y criaturas del juego. */
public final class ForgeRegistries {
    public record Lista<T>(Registry<T> reg) {
        public ResourceLocation getKey(T t) {
            return reg.getKey(t);
        }

        public T getValue(ResourceLocation id) {
            return reg.get(id);
        }

        public boolean containsKey(ResourceLocation id) {
            return reg.containsKey(id);
        }

        public Collection<T> getValues() {
            return reg.stream().toList();
        }
    }

    public static final Lista<Item> ITEMS = new Lista<>(BuiltInRegistries.ITEM);
    public static final Lista<Block> BLOCKS = new Lista<>(BuiltInRegistries.BLOCK);
    public static final Lista<SoundEvent> SOUND_EVENTS = new Lista<>(BuiltInRegistries.SOUND_EVENT);
    public static final Lista<EntityType<?>> ENTITY_TYPES = new Lista<>(BuiltInRegistries.ENTITY_TYPE);

    private ForgeRegistries() {
    }
}
