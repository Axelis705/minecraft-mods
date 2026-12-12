package com.aldeanosvivos.client;

import com.aldeanosvivos.Registro;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) El asiento no se dibuja (es invisible), las poses de sentarse y de cargar niños, y la prueba con fotos del CI. */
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
    //$$
    //$$ @SubscribeEvent
    //$$ @SuppressWarnings({"unchecked", "rawtypes"})
    //$$ public static void capas(EntityRenderersEvent.AddLayers e) {
    //$$     Poses.registrar(e.getEntityRenderer((net.minecraft.world.entity.EntityType) com.aldeanosvivos.plat.Tipos.VILLAGER),
    //$$             e.getEntityRenderer((net.minecraft.world.entity.EntityType) com.aldeanosvivos.plat.Tipos.IRON_GOLEM));
    //$$ }
    //#else
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(Registro.ASIENTO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new));
        // los modelos que se sientan y cargan niños (se cambian cuando ya están hechos los dibujantes)
        bus.addListener((EntityRenderersEvent.AddLayers e) -> Poses.registrar(
                e.getRenderer((net.minecraft.world.entity.EntityType) com.aldeanosvivos.plat.Tipos.VILLAGER),
                e.getRenderer((net.minecraft.world.entity.EntityType) com.aldeanosvivos.plat.Tipos.IRON_GOLEM)));
        Fotos.empezar();
    }
    //#endif
}
