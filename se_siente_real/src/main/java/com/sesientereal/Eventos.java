package com.sesientereal;

import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
//#if MC < 26.1
import net.minecraftforge.common.MinecraftForge;
//#endif

/** Conecta las tareas y las pruebas con los eventos de Forge (1.20.1 y 26.x se registran distinto). */
public final class Eventos {
    private Eventos() {
    }

    static void init() {
        //#if MC >= 26.1
        //$$ TickEvent.ServerTickEvent.Post.BUS.addListener(e -> Tareas.tick(e.server()));
        //$$ RegisterCommandsEvent.BUS.addListener(e -> Pruebas.registrar(e.getDispatcher()));
        //#else
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                Tareas.tick(e.getServer());
            }
        });
        bus.addListener((RegisterCommandsEvent e) -> Pruebas.registrar(e.getDispatcher()));
        //#endif
    }
}
