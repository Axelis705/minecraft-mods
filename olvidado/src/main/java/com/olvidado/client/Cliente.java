package com.olvidado.client;

//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//$$ import net.minecraftforge.eventbus.api.SubscribeEvent;
//#else
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/**
 * (Cliente) El zoom, las explicaciones de los encantamientos, la vista de la caja de shulker y la prueba con fotos. En 26.x cada evento
 * va a su propio bus: ahí se suscriben con anotaciones (Forge elige el bus de cada uno).
 */
//#if MC >= 26.1
//$$ @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "olvidado", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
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
    //$$ public static void teclas(RegisterKeyMappingsEvent e) {
    //$$     Zoom.registrar(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void fov(ViewportEvent.ComputeFov e) {
    //$$     Zoom.fov(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static boolean rueda(InputEvent.MouseScrollingEvent e) {
    //$$     return Zoom.rueda(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void tooltip(ItemTooltipEvent e) {
    //$$     Descripciones.tooltip(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static void vistaRegistrar(net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent e) {
    //$$     VistaShulker.registrar(e);
    //$$ }
    //$$
    //$$ @SubscribeEvent
    //$$ public static boolean vistaJuntar(net.minecraftforge.client.event.RenderTooltipEvent.GatherComponents e) {
    //$$     VistaShulker.juntar(e);
    //$$     return false;
    //$$ }
    //#else
    public static void init(IEventBus bus) {
        bus.addListener(Zoom::registrar);
        bus.addListener(VistaShulker::registrar);
        MinecraftForge.EVENT_BUS.addListener(Zoom::fov);
        MinecraftForge.EVENT_BUS.addListener((InputEvent.MouseScrollingEvent e) -> {
            if (Zoom.rueda(e)) {
                e.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(Descripciones::tooltip);
        MinecraftForge.EVENT_BUS.addListener(VistaShulker::juntar);
        Fotos.empezar();
    }
    //#endif
}
