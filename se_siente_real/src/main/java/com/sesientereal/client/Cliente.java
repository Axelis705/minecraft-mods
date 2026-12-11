package com.sesientereal.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ViewportEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//$$ import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//#else
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) Conecta el vértigo, la nieve encima, el aliento y la prueba con fotos (1.20.1 y 26.x se registran distinto). */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "se_siente_real", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
//#endif
public final class Cliente {
    private Cliente() {
    }

    static void tick() {
        Vertigo.tick();
        Nieve.tick();
        Aliento.tick();
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     ViewportEvent.ComputeCameraAngles.BUS.addListener(Vertigo::camara);
    //$$     ViewportEvent.ComputeFov.BUS.addListener(Vertigo::fov);
    //$$     net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> tick());
    //$$     Fotos.empezar();
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void gui(AddGuiOverlayLayersEvent e) {
    //$$     e.getLayeredDraw().add(com.sesientereal.plat.Ids.rl("se_siente_real", "efectos"),
    //$$             (gg, delta) -> Pantalla.render(new G(gg), gg.guiWidth(), gg.guiHeight()));
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void capas(EntityRenderersEvent.AddLayers e) {
    //$$     for (net.minecraft.world.entity.player.PlayerModelType t : e.getModelTypes()) {
    //$$         net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> r = e.getPlayerRenderer(t);
    //$$         if (r != null) {
    //$$             r.addLayer(new CapaNieve(r));
    //$$         }
    //$$     }
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        bus.addListener((RegisterGuiOverlaysEvent e) -> e.registerBelowAll("efectos", (gui, gg, pt, w, h) -> Pantalla.render(new G(gg), w, h)));
        bus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (String t : e.getSkins()) {
                net.minecraft.client.renderer.entity.player.PlayerRenderer r = e.getSkin(t);
                if (r != null) {
                    r.addLayer(new CapaNieve(r));
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener(Vertigo::camara);
        MinecraftForge.EVENT_BUS.addListener(Vertigo::fov);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick();
            }
        });
        Fotos.empezar();
    }
    //#endif
}
