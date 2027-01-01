package com.campanero.client;

import com.campanero.CampaneroMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = CampaneroMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    /** Cuántas veces más grande que el modelo. */
    public static final float ESCALA = 1.45F;

    private ModClient() {
    }

    @SubscribeEvent
    public static void dibujantes(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(CampaneroMod.CAMPANERO.get(), CampaneroRenderer::new);
        e.registerEntityRenderer(CampaneroMod.SUCESO.get(), SucesoRenderer::new);
        e.registerEntityRenderer(CampaneroMod.ECO.get(), EcoRenderer::new);
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        Magia.registrar(e);
        Malla.registrar(e);
        Mundo.registrar(e);
    }

    @SubscribeEvent
    public static void alEmpezar(FMLClientSetupEvent e) {
        // los escenarios van primero: lo demás se dibuja encima
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Mundo::dibujar);
        MinecraftForge.EVENT_BUS.addListener(Mundo::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Cinta::oido);
        MinecraftForge.EVENT_BUS.addListener(Cinta::lente);
        MinecraftForge.EVENT_BUS.addListener(Cinta::clics);
        MinecraftForge.EVENT_BUS.addListener(Escombros::dibujar);
        MinecraftForge.EVENT_BUS.addListener(Magia::dibujar);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Magia::congelar);
        MinecraftForge.EVENT_BUS.addListener(Medidor::tick);
        MinecraftForge.EVENT_BUS.addListener(Medidor::cuadro);
        MinecraftForge.EVENT_BUS.addListener(Mundo::turbulencia);
        MinecraftForge.EVENT_BUS.addListener(Cinta::tick);
        com.axeliscore.fx.client.Hud.add(Barra::dibujar);
        com.axeliscore.fx.client.Hud.add(Cinta::franjas);
        Escenario.registrar();
    }
}
