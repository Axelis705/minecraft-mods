package com.axeliscocktails.client;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.client.render.AlambiqueRenderer;
import com.axeliscocktails.client.render.EstacionRenderer;
import com.axeliscocktails.client.render.EstanteRenderer;
import com.axeliscocktails.client.render.PuestoRenderer;
import com.axeliscocktails.client.render.TinaRenderer;
import com.axeliscocktails.item.RecetarioItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.ui.ScreenRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Lo del cliente: los dibujos de los bloques, el recetario, los minijuegos, el show de flair y el escenario de la prueba con fotos. */
@Mod.EventBusSubscriber(modid = Cocktails.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private ModClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModRegistry.PUESTO_BE.get(), PuestoRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.ESTANTE_BE.get(), EstanteRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.ESTACION_BE.get(), EstacionRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.TINA_BE.get(), TinaRenderer::new);
        e.registerBlockEntityRenderer(ModRegistry.ALAMBIQUE_BE.get(), AlambiqueRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        ScreenRegistry.register(RecetarioItem.PANTALLA, RecetarioScreen::new);
        MinijuegosCliente.init();
        FlairCliente.init();
        PruebaCliente.registrar();
    }
}
