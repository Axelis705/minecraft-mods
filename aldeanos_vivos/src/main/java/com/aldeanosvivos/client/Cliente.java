package com.aldeanosvivos.client;

import com.aldeanosvivos.Registro;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) El asiento no se dibuja (es invisible) y la prueba con fotos del CI. */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "aldeanos_vivos", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
//#endif
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     Fotos.empezar();
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void dibujantes(EntityRenderersEvent.RegisterRenderers e) {
    //$$     e.registerEntityRenderer(Registro.ASIENTO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(Registro.ASIENTO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new));
        Fotos.empezar();
    }
    //#endif
}
