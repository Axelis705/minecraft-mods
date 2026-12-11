package com.animalesvivos.client;

//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) Todo pasa en el servidor; aquí solo arranca la prueba con fotos del CI. */
public final class Cliente {
    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //#else
    public static void init(IEventBus bus) {
    //#endif
        Fotos.empezar();
    }
}
