package com.harvestcrops.registry;

import com.harvestcrops.HarvestCrops;
import com.harvestcrops.enemigo.Cuervo;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Atributos de los enemigos (vida base, velocidad de vuelo...). */
@Mod.EventBusSubscriber(modid = HarvestCrops.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    private ModEntities() {
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.CUERVO.get(), Cuervo.atributos().build());
        e.put(ModRegistry.CUERVO_LADRON.get(), Cuervo.atributos().build());
        e.put(ModRegistry.CUERVO_BLINDADO.get(), Cuervo.atributos().build());
        e.put(ModRegistry.CUERVITO.get(), Cuervo.atributos().build());
        e.put(ModRegistry.REY_CUERVO.get(), com.harvestcrops.enemigo.ReyCuervo.atributos().build());
        e.put(ModRegistry.ESPANTAJO.get(), com.harvestcrops.enemigo.Espantajo.atributos().build());
        e.put(ModRegistry.SENUELO.get(), com.harvestcrops.enemigo.Senuelo.atributos().build());
        e.put(ModRegistry.ODELIN.get(), com.harvestcrops.odelin.Odelin.createAttributes().build());
        e.put(ModRegistry.CAMIONETA.get(), com.harvestcrops.tienda.Camioneta.atributos().build());
        e.put(ModRegistry.VENDEDOR.get(), com.harvestcrops.tienda.Vendedor.createAttributes().build());
    }
}
