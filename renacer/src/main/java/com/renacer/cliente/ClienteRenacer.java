package com.renacer.cliente;

import com.renacer.Registros;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderTypeLookup;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** (Cliente) Registra cómo se dibuja todo y escucha los eventos del juego. */
public final class ClienteRenacer {
    private ClienteRenacer() {
    }

    public static void init(IEventBus bus) {
        bus.addListener(ClienteRenacer::setup);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, Fantasmas::antes);
        MinecraftForge.EVENT_BUS.addListener(Pantalla::hud);
        MinecraftForge.EVENT_BUS.addListener(Pantalla::camara);
        MinecraftForge.EVENT_BUS.addListener(Pantalla::tick);
        MinecraftForge.EVENT_BUS.addListener(CamaraRitual::tick);
        MinecraftForge.EVENT_BUS.addListener(Pantalla::muerteInit);
        MinecraftForge.EVENT_BUS.addListener(Pantalla::muerteDibujo);
        PruebaCliente.init();
    }

    private static void setup(FMLClientSetupEvent e) {
        RenderingRegistry.registerEntityRenderingHandler(Registros.CUERPO.get(), CuerpoRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registros.ALTAR_TILE.get(), AltarRenderer::new);
        e.enqueueWork(() -> RenderTypeLookup.setRenderLayer(Registros.ALTAR.get(), RenderType.cutout()));
    }
}
