package com.calendario.client;

import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Evento;
import com.calendario.Red;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/** (Cliente) Lo que el servidor mandó del calendario y las ventanas que se abren. */
public final class Cliente {
    public static List<Cumple> cumples = new ArrayList<>();
    public static List<Evento> eventos = new ArrayList<>();
    public static int miDia, miMes;

    private Cliente() {
    }

    //#if MC >= 26.1
    //$$ public static void init(BusGroup bus) {
    //#else
    public static void init(IEventBus bus) {
    //#endif
        Fotos.empezar();
    }

    public static void recibir(Red.Datos m) {
        cumples = new ArrayList<>(m.cumples());
        eventos = new ArrayList<>(m.eventos());
        miDia = m.miDia();
        miMes = m.miMes();
        if (m.pedir()) {
            abrir(new PantallaCumple(false));
        } else if (m.abrir()) {
            abrir(new PantallaCalendario());
        }
    }

    /** Abre una pantalla (en 26.2+ las pantallas viven en gui). */
    public static void abrir(Screen s) {
        //#if MC >= 26.2
        //$$ Minecraft.getInstance().gui.setScreen(s);
        //#else
        Minecraft.getInstance().setScreen(s);
        //#endif
    }

    /** La pantalla abierta ahora (o null). */
    public static Screen pantalla() {
        //#if MC >= 26.2
        //$$ return Minecraft.getInstance().gui.screen();
        //#else
        return Minecraft.getInstance().screen;
        //#endif
    }
}
