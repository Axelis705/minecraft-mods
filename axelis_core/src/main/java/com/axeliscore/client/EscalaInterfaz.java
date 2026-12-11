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
            aplicar(quiere);
            AxelisCore.LOGGER.info("AXCORE_ESCALA interfaz de {} a {}", tiene, mc.options.guiScale().get());
        } catch (RuntimeException e) {
            AxelisCore.LOGGER.warn("No se pudo poner el tamaño de la interfaz", e);
        }
    }

    /** Pone el tamaño de la interfaz, lo guarda en las opciones y lo aplica en el momento. */
    public static void aplicar(int escala) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.guiScale().set(escala);
        mc.options.save();
        //#if MC >= 26.1
        //$$ redimensionar(mc);
        //#else
        mc.resizeDisplay();
        //#endif
    }

    /**
     * (26.x) El método que vuelve a acomodar la interfaz cambió de nombre: se busca entre los de Minecraft. Si no aparece, el tamaño
     * nuevo ya quedó guardado y se aplica al cambiar el tamaño de la ventana o al abrir el juego otra vez.
     */
    static void redimensionar(Minecraft mc) {
        for (String nombre : new String[] {"resizeDisplay", "resizeGui", "resize"}) {
            try {
                java.lang.reflect.Method m = Minecraft.class.getDeclaredMethod(nombre);
                m.setAccessible(true);
                m.invoke(mc);
                return;
            } catch (ReflectiveOperationException | RuntimeException e) {
                // probar el siguiente nombre
            }
        }
        StringBuilder sb = new StringBuilder();
        for (java.lang.reflect.Method m : Minecraft.class.getDeclaredMethods()) {
            if (m.getParameterCount() == 0 && m.getName().toLowerCase(java.util.Locale.ROOT).contains("resiz")) {
                sb.append(m.getName()).append(' ');
            }
        }
        AxelisCore.LOGGER.warn("AXCORE_ESCALA no se encontró cómo aplicar el tamaño al momento (candidatos: {})", sb);
    }
}
