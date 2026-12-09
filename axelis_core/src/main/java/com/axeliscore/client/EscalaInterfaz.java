package com.axeliscore.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.client.Minecraft;

/**
 * (Cliente) Al abrir el juego, el Core pone el tamaño de la interfaz en 3 (Minecraft empieza en "Auto", que es el más grande que
 * quepa, y las interfaces de los mods de Axelis están hechas para el 3). Se hace una vez por cada vez que se abre el juego: si el
 * jugador lo cambia en Opciones, se queda así hasta que cierre. Se ajusta en la configuración del Core ({@code escala_interfaz}:
 * otro número, o 0 para que el Core no lo toque). Si la ventana es muy chica para el 3, Minecraft usa el mayor que quepa.
 */
public final class EscalaInterfaz {
    private static boolean hecho;

    private EscalaInterfaz() {
    }

    /** Cada tick del cliente (solo hace algo la primera vez). */
    static void tick() {
        if (hecho) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getWindow() == null) {
            return;
        }
        hecho = true;
        try {
            int quiere = Config.of(AxelisCore.MODID).num("escala_interfaz", 3, 0, 8,
                    "Tamaño de la interfaz que el Core pone al abrir el juego (3 = el de los mods de Axelis; 0 = no tocar el del jugador)");
            int tiene = mc.options.guiScale().get();
            if (quiere <= 0 || tiene == quiere) {
                return;
            }
            mc.options.guiScale().set(quiere);
            mc.options.save();
            mc.resizeDisplay();
            AxelisCore.LOGGER.info("AXCORE_ESCALA interfaz de {} a {}", tiene, mc.options.guiScale().get());
        } catch (RuntimeException e) {
            AxelisCore.LOGGER.warn("No se pudo poner el tamaño de la interfaz", e);
        }
    }
}
