//#if MC < 26.1
package com.axeliscore.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * (Cliente; hasta 1.21: desde 26.1 Minecraft ya no usa GLFW y trae su propia pantalla completa sin bordes) La ventana del juego
 * manejada a mano para {@link ModoPantalla}: quitarle los bordes y ponerla del tamaño del monitor, o devolverla a ventana normal.
 */
final class VentanaGlfw {
    /** Dónde y de qué tamaño estaba la ventana antes de quitarle los bordes (para devolverla ahí). */
    private static int[] antes;

    private VentanaGlfw() {
    }

    static boolean aplicar(int modo) {
        Minecraft mc = Minecraft.getInstance();
        final int SIN_BORDES = ModoPantalla.SIN_BORDES, VENTANA = ModoPantalla.VENTANA, COMPLETA = ModoPantalla.COMPLETA;
        long v = ventana();
        if (v == 0L) {
            return false;
        }
        boolean completa = mc.getWindow().isFullscreen();
        if (modo == COMPLETA) {
            GLFW.glfwSetWindowAttrib(v, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            if (!completa) {
                mc.getWindow().toggleFullScreen();
            }
            mc.options.fullscreen().set(true);
            mc.options.save();
        } else {
            if (completa) {
                mc.getWindow().toggleFullScreen();
            }
            if (mc.options.fullscreen().get()) {
                mc.options.fullscreen().set(false);
                mc.options.save();
            }
            if (modo == SIN_BORDES) {
                sinBordes(v);
            } else if (modo == VENTANA) {
                conBordes(v);
            }
        }
        return true;
    }

    /** ¿La ventana está ahora sin bordes y del tamaño de su monitor? */
    static boolean estaSinBordes() {
        long v = ventana();
        long mon = monitorDe(v);
        GLFWVidMode modo = mon == 0L ? null : GLFW.glfwGetVideoMode(mon);
        if (v == 0L || modo == null) {
            return false;
        }
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(v, w, h);
        return GLFW.glfwGetWindowAttrib(v, GLFW.GLFW_DECORATED) == GLFW.GLFW_FALSE && w[0] == modo.width() && h[0] == modo.height();
    }

    /** El tamaño de la ventana ahora ({ancho, alto}); y para ponerle uno (las pruebas la dejan como estaba). */
    static int[] tamano() {
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(ventana(), w, h);
        return new int[] {w[0], h[0]};
    }

    static void tamano(int ancho, int alto) {
        GLFW.glfwSetWindowSize(ventana(), ancho, alto);
    }

    private static void sinBordes(long v) {
        long mon = monitorDe(v);
        GLFWVidMode modo = mon == 0L ? null : GLFW.glfwGetVideoMode(mon);
        if (modo == null) {
            return;
        }
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1], mx = new int[1], my = new int[1];
        GLFW.glfwGetWindowPos(v, x, y);
        GLFW.glfwGetWindowSize(v, w, h);
        GLFW.glfwGetMonitorPos(mon, mx, my);
        if (GLFW.glfwGetWindowAttrib(v, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE) {
            antes = new int[] {x[0], y[0], w[0], h[0]};
        }
        // si estaba maximizada, primero se suelta: una ventana maximizada no se deja mover ni cambiar de tamaño
        if (GLFW.glfwGetWindowAttrib(v, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE) {
            GLFW.glfwRestoreWindow(v);
        }
        GLFW.glfwSetWindowAttrib(v, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowPos(v, mx[0], my[0]);
        GLFW.glfwSetWindowSize(v, modo.width(), modo.height());
    }

    private static void conBordes(long v) {
        if (GLFW.glfwGetWindowAttrib(v, GLFW.GLFW_DECORATED) == GLFW.GLFW_TRUE) {
            return; // ya es una ventana normal: se queda como la tenga el jugador
        }
        long mon = monitorDe(v);
        GLFWVidMode modo = mon == 0L ? null : GLFW.glfwGetVideoMode(mon);
        GLFW.glfwSetWindowAttrib(v, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        if (antes != null && modo != null && antes[2] < modo.width() && antes[3] < modo.height()) {
            GLFW.glfwSetWindowSize(v, antes[2], antes[3]);
            GLFW.glfwSetWindowPos(v, antes[0], antes[1]);
        } else if (modo != null) {
            // no se sabe cómo estaba: una ventana de tres cuartos del monitor, centrada
            int[] mx = new int[1], my = new int[1];
            GLFW.glfwGetMonitorPos(mon, mx, my);
            int w = modo.width() * 3 / 4, h = modo.height() * 3 / 4;
            GLFW.glfwSetWindowSize(v, w, h);
            GLFW.glfwSetWindowPos(v, mx[0] + (modo.width() - w) / 2, my[0] + (modo.height() - h) / 2);
        }
    }

    /** El monitor donde está el centro de la ventana (el principal si no se encuentra). */
    private static long monitorDe(long v) {
        if (v == 0L) {
            return 0L;
        }
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1], mx = new int[1], my = new int[1];
        GLFW.glfwGetWindowPos(v, x, y);
        GLFW.glfwGetWindowSize(v, w, h);
        int cx = x[0] + w[0] / 2, cy = y[0] + h[0] / 2;
        org.lwjgl.PointerBuffer todos = GLFW.glfwGetMonitors();
        if (todos != null) {
            for (int i = 0; i < todos.limit(); i++) {
                long mon = todos.get(i);
                GLFWVidMode modo = GLFW.glfwGetVideoMode(mon);
                GLFW.glfwGetMonitorPos(mon, mx, my);
                if (modo != null && cx >= mx[0] && cx < mx[0] + modo.width() && cy >= my[0] && cy < my[0] + modo.height()) {
                    return mon;
                }
            }
        }
        return GLFW.glfwGetPrimaryMonitor();
    }

    /** La ventana del juego para GLFW. */
    private static long ventana() {
        return Minecraft.getInstance().getWindow().getWindow();
    }
}
//#endif
