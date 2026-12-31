package com.celular.fab;

import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.world.level.ItemLike;

public final class RegisterColorHandlersEvent {
    public static final class Item {
        public void register(ItemColor c, ItemLike... items) {
            ColorProviderRegistry.ITEM.register(c, items);
        }
    }
}
