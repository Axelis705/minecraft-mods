package com.axeliscore.rendimiento.client;

import com.axeliscore.rendimiento.Rendimiento;
import net.minecraft.client.Minecraft;

/** (Cliente) Las mejoras de {@link Rendimiento} que van del lado del jugador. */
public final class RendimientoCliente {
    /** Cuadros por segundo con el juego en segundo plano. */
    private static final int EN_FONDO = 30;
    /** Las hojas que tocan hojas no se dibujan (lo lee {@code HojasMixin} al armar cada pedazo del mundo). */
    public static volatile boolean hojas;
    /** (Pruebas) Cuadros dibujados desde que se abrió el juego. */
    public static long cuadros;
    private static boolean bajado;

    private RendimientoCliente() {
    }

    /** (Core) Al arrancar el cliente. */
    public static void init() {
        hojas = Rendimiento.activa(Rendimiento.HOJAS);
    }

    /** (Core) Al empezar cada cuadro, cuando se coloca la cámara. */
    public static void cuadro() {
        cuadros++;
        Tapadas.cuadro();
    }

    /** (Core) Cada tick del cliente. */
    public static void tick() {
        //#if MC < 1.21.2
        Minecraft mc = Minecraft.getInstance();
        boolean fondo = mc.level != null && !mc.isWindowActive() && !com.axeliscore.test.ClientTest.enabled() && Rendimiento.activa(Rendimiento.FONDO);
        int elegido = mc.options.framerateLimit().get();
        if (fondo) {
            mc.getWindow().setFramerateLimit(Math.min(elegido, EN_FONDO));
            bajado = true;
        } else if (bajado) {
            mc.getWindow().setFramerateLimit(elegido);
            bajado = false;
        }
        //#endif
    }

    /** El jugador cambió un interruptor en los ajustes. */
    public static void cambio(String clave, boolean v) {
        Rendimiento.poner(clave, v);
        if (Rendimiento.HOJAS.equals(clave) && hojas != Rendimiento.activa(clave)) {
            hojas = Rendimiento.activa(clave);
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                mc.levelRenderer.allChanged();
            }
        }
    }

    public static int fps() {
        return Minecraft.getInstance().getFps();
    }
}
