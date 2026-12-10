package com.axeliscore.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * (Cliente) El modo de pantalla. Minecraft solo trae dos: pantalla completa y ventana. El Core añade el tercero, <b>pantalla
 * completa en ventana</b> (una ventana sin bordes del tamaño del monitor: se ve como pantalla completa pero se cambia a otro
 * programa al instante), y lo pone <b>de fábrica</b> al abrir el juego. Se cambia en los ajustes del Core (F8) y se guarda en la
 * configuración del Core ({@code modo_pantalla}: 1 completa en ventana, 2 ventana, 3 pantalla completa, 0 = el Core no toca nada).
 * F11 sigue siendo de Minecraft: entra y sale de la pantalla completa de siempre.
 */
public final class ModoPantalla {
    public static final int NO_TOCAR = 0, SIN_BORDES = 1, VENTANA = 2, COMPLETA = 3;
    private static boolean hecho;
    /** Dónde y de qué tamaño estaba la ventana antes de quitarle los bordes (para devolverla ahí). */
    private static int[] antes;

    private ModoPantalla() {
    }

    /** El modo guardado en la configuración. */
    public static int modo() {
        return Config.of(AxelisCore.MODID).num("modo_pantalla", SIN_BORDES, 0, 3,
                "Modo de pantalla al abrir el juego: 1 = completa en ventana (sin bordes), 2 = ventana, 3 = pantalla completa, 0 = no tocar");
    }

    /** Cada tick del cliente (solo hace algo la primera vez): pone el modo guardado. En las pruebas automáticas no toca la ventana. */
    static void tick() {
        if (hecho) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getWindow() == null) {
            return;
        }
        hecho = true;
        if (!System.getProperty("axcore.autotest", "").isEmpty() || !System.getProperty("axcore.grabar", "").isEmpty()) {
            return;
        }
        int m = modo();
        if (m != NO_TOCAR) {
            aplicar(m);
        }
    }

    /** Guarda el modo y lo pone en el momento. */
    public static void poner(int modo) {
        Config.of(AxelisCore.MODID).set("modo_pantalla", modo);
        aplicar(modo);
    }

    /** Pone un modo (sin guardarlo). Devuelve si se pudo. */
    public static boolean aplicar(int modo) {
        Minecraft mc = Minecraft.getInstance();
        try {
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
            AxelisCore.LOGGER.info("AXCORE_PANTALLA modo {}", modo);
            return true;
        } catch (RuntimeException | LinkageError e) {
            AxelisCore.LOGGER.warn("No se pudo cambiar el modo de pantalla", e);
            return false;
        }
    }

    /** ¿La ventana está ahora sin bordes y del tamaño de su monitor? (Para las pruebas.) */
    public static boolean estaSinBordes() {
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
    public static int[] tamano() {
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(ventana(), w, h);
        return new int[] {w[0], h[0]};
    }

    public static void tamano(int ancho, int alto) {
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
        //#if MC >= 26.1
        //$$ Object w = Minecraft.getInstance().getWindow();
        //$$ for (String nombre : new String[] {"handle", "getWindow", "getHandle"}) {
        //$$     try {
        //$$         java.lang.reflect.Method m = w.getClass().getMethod(nombre);
        //$$         if (m.getReturnType() == long.class) {
        //$$             return (long) m.invoke(w);
        //$$         }
        //$$     } catch (ReflectiveOperationException | RuntimeException e) {
        //$$         // probar el siguiente nombre
        //$$     }
        //$$ }
        //$$ return GLFW.glfwGetCurrentContext();
        //#else
        return Minecraft.getInstance().getWindow().getWindow();
        //#endif
    }
}
