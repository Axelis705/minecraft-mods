package com.animalesvivos.client;

import net.minecraft.world.entity.EntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//#else
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) El goteo de los animales mojados, la sonrisa de las mascotas y la prueba con fotos del CI. */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "animales_vivos", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
//#endif
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> Goteo.tick());
    //$$     Fotos.empezar();
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ @SuppressWarnings({"unchecked", "rawtypes"})
    //$$ public static void capas(EntityRenderersEvent.AddLayers e) {
    //$$     capa(e.getEntityRenderer((net.minecraft.world.entity.EntityType) com.animalesvivos.plat.Tipos.WOLF), CapaSonrisa.LOBO);
    //$$     capa(e.getEntityRenderer((net.minecraft.world.entity.EntityType) com.animalesvivos.plat.Tipos.CAT), CapaSonrisa.GATO);
    //$$ }
    //$$
    //$$ @SuppressWarnings({"unchecked", "rawtypes"})
    //$$ private static void capa(Object r, net.minecraft.resources.ResourceLocation tex) {
    //$$     if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer lr) {
    //$$         lr.addLayer(new CapaSonrisa(lr, tex));
    //$$     }
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.AddLayers e) -> {
            capa(e.getRenderer(EntityType.WOLF), CapaSonrisa.LOBO);
            capa(e.getRenderer(EntityType.CAT), CapaSonrisa.GATO);
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                Goteo.tick();
            }
        });
        Fotos.empezar();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void capa(LivingEntityRenderer r, net.minecraft.resources.ResourceLocation tex) {
        if (r != null) {
            r.addLayer(new CapaSonrisa(r, tex));
        }
    }
    //#endif
}
