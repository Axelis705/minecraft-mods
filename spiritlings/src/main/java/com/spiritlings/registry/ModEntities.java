package com.spiritlings.registry;

import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Espiritin;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Los atributos de la criatura. */
@Mod.EventBusSubscriber(modid = Spiritlings.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    private ModEntities() {
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.ESPIRITIN.get(), Espiritin.createAttributes().build());
    }
}
