package com.axeliscore.rendimiento.client;

import com.axeliscore.rendimiento.Rendimiento;
import net.minecraft.client.Minecraft;

/** (Cliente) Las mejoras de {@link Rendimiento} que van del lado del jugador. */
public final class RendimientoCliente {
    /** Cuadros por segundo con el juego en segundo plano. */
    private static final int EN_FONDO = 30;
    /** (Pruebas) Cuadros dibujados desde que se abrió el juego. */
    public static long cuadros;
    private static boolean bajado;

    private RendimientoCliente() {
    }

    /** (Core) Al arrancar el cliente. */
    public static void init() {
        Hojas.ligeras = Rendimiento.activa(Rendimiento.HOJAS);
    }

    /** (Core) Al empezar cada cuadro, cuando se coloca la cámara. */
    public static void cuadro() {
        cuadros++;
        Tapadas.cuadro();
    }

    /** (Core) Cada tick del cliente. */
    public static void tick() {
        Vigia.tick();
        //#if MC < 1.21.2
        Minecraft mc = Minecraft.getInstance();
        // solo minimizado: mirando otra pantalla el juego se sigue viendo, y Minecraft a veces cree que perdió la ventana y no es cierto
        boolean fondo = mc.level != null && !com.axeliscore.test.ClientTest.enabled() && Rendimiento.activa(Rendimiento.FONDO)
                && org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_ICONIFIED) == 1;
        int elegido = mc.options.framerateLimit().get();
        if (fondo) {
            mc.getWindow().setFramerateLimit(Math.min(elegido, EN_FONDO));
            bajado = true;
        } else if (bajado) {
            mc.getWindow().setFramerateLimit(elegido);
            bajado = false;
        }
        if (++vuelta % 40 == 0) {
            sincronizar(mc);
        }
        //#endif
    }

    //#if MC < 1.21.2
    private static int vuelta;
    private static boolean suave;

    /**
     * Con la sincronización vertical de siempre, si un cuadro llega un poquito tarde se espera a la siguiente vuelta del monitor: de 60 se
     * cae de golpe a 30. La "adaptable" muestra ese cuadro en cuanto está. Se repite cada tanto porque Minecraft la vuelve a poner al cambiar
     * de modo de pantalla.
     */
    private static void sincronizar(Minecraft mc) {
        boolean quiere = mc.options.enableVsync().get() && Rendimiento.activa(Rendimiento.VSYNC)
                && (org.lwjgl.glfw.GLFW.glfwExtensionSupported("WGL_EXT_swap_control_tear") || org.lwjgl.glfw.GLFW.glfwExtensionSupported("GLX_EXT_swap_control_tear"));
        if (quiere) {
            org.lwjgl.glfw.GLFW.glfwSwapInterval(-1);
        } else if (suave) {
            org.lwjgl.glfw.GLFW.glfwSwapInterval(mc.options.enableVsync().get() ? 1 : 0);
        }
        suave = quiere;
    }
    //#endif

    /** El jugador cambió un interruptor en los ajustes. */
    public static void cambio(String clave, boolean v) {
        Rendimiento.poner(clave, v);
        //#if MC < 1.21.2
        if (Rendimiento.HOJAS.equals(clave) && Hojas.ligeras != Rendimiento.activa(clave)) {
            Hojas.ligeras = Rendimiento.activa(clave);
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                mc.levelRenderer.allChanged();
            }
        }
        //#endif
    }

    public static int fps() {
        return Minecraft.getInstance().getFps();
    }
}
