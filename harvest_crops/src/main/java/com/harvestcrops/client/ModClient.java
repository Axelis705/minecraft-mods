package com.harvestcrops.client;

import com.axeliscore.ui.ScreenRegistry;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.enemigo.Cuervo;
import com.harvestcrops.granja.CampanaBlock;
import com.harvestcrops.registry.ModRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Lo del cliente: los cuervos, la campana que se mece, su pantalla, el panel de la granja y el escenario de la prueba con fotos. */
@Mod.EventBusSubscriber(modid = HarvestCrops.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private ModClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.CUERVO.get(), c -> new CuervoRenderer(c, Cuervo.Tipo.COMUN));
        e.registerEntityRenderer(ModRegistry.CUERVO_LADRON.get(), c -> new CuervoRenderer(c, Cuervo.Tipo.LADRON));
        e.registerEntityRenderer(ModRegistry.CUERVO_BLINDADO.get(), c -> new CuervoRenderer(c, Cuervo.Tipo.BLINDADO));
        e.registerEntityRenderer(ModRegistry.CUERVITO.get(), c -> new CuervoRenderer(c, Cuervo.Tipo.CUERVITO));
        e.registerEntityRenderer(ModRegistry.VENDEDOR.get(), com.axeliscore.client.PersonaRenderer.with(com.harvestcrops.tienda.Tiendas.PIEL));
        e.registerEntityRenderer(ModRegistry.CAMIONETA.get(), CamionetaRenderer::new);
        e.registerEntityRenderer(ModRegistry.ODELIN.get(), com.axeliscore.client.PersonaRenderer.with(com.harvestcrops.odelin.Historia.PIEL));
        e.registerEntityRenderer(ModRegistry.REY_CUERVO.get(), c -> new com.axeliscore.combat.client.JefeRenderer<>(c, HarvestCrops.MODID, "rey_cuervo",
                1.4F, 2.4F, 3));
        e.registerEntityRenderer(ModRegistry.ESPANTAJO.get(), c -> new com.axeliscore.combat.client.JefeRenderer<>(c, HarvestCrops.MODID, "espantajo",
                1.0F, 1.0F, 3));
        e.registerEntityRenderer(ModRegistry.SENUELO.get(), SenueloRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.CAMPANA_BE.get(), CampanaRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.DEFENSA_BE.get(), DefensaRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        ScreenRegistry.register(CampanaBlock.PANTALLA, CampanaScreen::new);
        HudGranja.init();
        Gritos.init();
        PruebaCliente.registrar();
    }
}
