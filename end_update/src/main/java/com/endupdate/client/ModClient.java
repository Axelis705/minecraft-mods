package com.endupdate.client;

import com.endupdate.EndUpdate;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = EndUpdate.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModClient {
    private ModClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(EndUpdate.GUARDIAN.get(), GuardianRenderer::new);
        e.registerEntityRenderer(EndUpdate.EFECTO.get(), EfectoRenderer::new);
        e.registerEntityRenderer(com.endupdate.faro.Faros.LUZ.get(), LuzRenderer::new);
        e.registerEntityRenderer(EndUpdate.CAMPANA.get(), c -> new ArdeRenderer<>(c, "campana", 0F, 1F, x -> x.luz()));
        // la cadena la dibuja el dragón (sale de su collar)
        //#if MC >= 26.1
        //$$ e.registerEntityRenderer(EndUpdate.CADENA.get(), c -> new EntityRenderer<Cadena, net.minecraft.client.renderer.entity.state.EntityRenderState>(c) {
        //$$     @Override
        //$$     public net.minecraft.client.renderer.entity.state.EntityRenderState createRenderState() {
        //$$         return new net.minecraft.client.renderer.entity.state.EntityRenderState();
        //$$     }
        //$$ });
        //#else
        e.registerEntityRenderer(EndUpdate.CADENA.get(), c -> new EntityRenderer<Cadena>(c) {
            @Override
            public ResourceLocation getTextureLocation(Cadena x) {
                return null;
            }
        });
        //#endif
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent e) {
        CamaraEntrada.init();
        BarraDragon.init();
        AvisosPelea.init();
        AlasCliente.init();
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.ViewportEvent.RenderFog.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.client.event.ViewportEvent.RenderFog>) Pantalla::niebla);
        //#else
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ViewportEvent.RenderFog x) -> {
            if (x.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN && Pantalla.niebla(x)) {
                x.setCanceled(true);
            }
        });
        //#endif
        Escenario.registrar();
    }
}
