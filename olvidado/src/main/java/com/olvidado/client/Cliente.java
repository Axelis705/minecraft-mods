package com.olvidado.client;

//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/** (Cliente) El zoom, las explicaciones de los encantamientos, la vista de la caja de shulker y la prueba con fotos. */
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //$$     RegisterKeyMappingsEvent.getBus(bus).addListener(Zoom::registrar);
    //$$     ViewportEvent.ComputeFov.BUS.addListener(Zoom::fov);
    //$$     InputEvent.MouseScrollingEvent.BUS.addListener((java.util.function.Predicate<InputEvent.MouseScrollingEvent>) Zoom::rueda);
    //$$     ItemTooltipEvent.BUS.addListener(Descripciones::tooltip);
    //$$     Fotos.empezar();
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
