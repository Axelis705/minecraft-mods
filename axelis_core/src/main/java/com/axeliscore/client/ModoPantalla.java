package com.axeliscore.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.client.Minecraft;

/**
 * (Cliente) El modo de pantalla. Hasta 1.21 Minecraft solo trae dos: pantalla completa y ventana; el Core añade el tercero,
 * <b>pantalla completa en ventana</b> (una ventana sin bordes del tamaño del monitor: se ve como pantalla completa pero se cambia a
 * otro programa al instante), y solo lo pone si el jugador lo escoge (de fábrica no toca nada, desde el 2.1.1). Se cambia en los ajustes del Core (F8) y se guarda en
 * la configuración del Core ({@code modo_pantalla}: 1 completa en ventana, 2 ventana, 3 pantalla completa, 0 = el Core no toca
 * nada). F11 sigue siendo de Minecraft.
 *
 * <p>Desde 26.1 Minecraft cambió de sistema de ventanas y su pantalla completa <b>ya es</b> "en ventana" (sin bordes) salvo que se
 * pida la exclusiva en sus opciones (y eso pide reiniciar). Ahí el Core solo enciende o apaga esa pantalla completa: 1 = encendida
 * (sin bordes), 2 = apagada (ventana), 3 = encendida y exclusiva (se nota al volver a abrir el juego).
 */
public final class ModoPantalla {
    public static final int NO_TOCAR = 0, SIN_BORDES = 1, VENTANA = 2, COMPLETA = 3;
    private static boolean hecho, prueba;

    private ModoPantalla() {
    }

    /** El modo guardado en la configuración. */
    public static int modo() {
        Config c = Config.of(AxelisCore.MODID);
        int m = c.num("modo_pantalla", NO_TOCAR, 0, 3,
                "Modo de pantalla al abrir el juego: 0 = no tocar, 1 = completa en ventana (sin bordes), 2 = ventana, 3 = pantalla completa");
        // hasta el Core 2.1.0 el 1 se escribía solo: únicamente vale si el jugador lo escogió en F8
        return m == SIN_BORDES && !c.bool("pantalla_elegida", false, "El jugador escogió el modo de pantalla en F8") ? NO_TOCAR : m;
    }

    /** Cada tick del cliente: la primera vez pone el modo guardado; después termina de poner el que se haya pedido. En las pruebas automáticas no toca la ventana. */
    static void tick() {
        if (hecho) {
            //#if MC < 26.1
            VentanaGlfw.tick(!prueba);
            //#endif
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getWindow() == null) {
            return;
        }
        hecho = true;
        if (!System.getProperty("axcore.autotest", "").isEmpty() || !System.getProperty("axcore.grabar", "").isEmpty()) {
            prueba = true;
            return;
        }
        int m = modo();
        if (m != NO_TOCAR) {
            aplicar(m);
        }
    }

    /** Guarda el modo y lo pone en el momento. */
    public static void poner(int modo) {
        Config.of(AxelisCore.MODID).set("pantalla_elegida", modo != NO_TOCAR);
        Config.of(AxelisCore.MODID).set("modo_pantalla", modo);
        if (modo != NO_TOCAR) {
            aplicar(modo);
        }
    }

    /** Pone un modo (sin guardarlo). Devuelve si se pudo. */
    public static boolean aplicar(int modo) {
        try {
            //#if MC >= 26.1
            //$$ boolean ok = opcion("fullscreen", modo != VENTANA);
            //$$ opcion("exclusiveFullscreen", modo == COMPLETA);
            //$$ Minecraft.getInstance().options.save();
            //#else
            boolean ok = VentanaGlfw.aplicar(modo);
            //#endif
            AxelisCore.LOGGER.info("AXCORE_PANTALLA modo {} {}", modo, ok ? "puesto" : "no se pudo");
            return ok;
        } catch (RuntimeException | LinkageError e) {
            AxelisCore.LOGGER.warn("No se pudo cambiar el modo de pantalla", e);
            return false;
        }
    }

    /** ¿En esta versión el Core puede cambiar el tamaño de la ventana a mano (y por tanto probarlo)? Desde 26.1 lo hace Minecraft. */
    public static boolean aMano() {
        //#if MC >= 26.1
        //$$ return false;
        //#else
        return true;
        //#endif
    }

    /** (Desde 26.1) ¿Se encuentra la opción de pantalla completa de Minecraft? (Para las pruebas: sin cambiarla.) */
    public static boolean hayOpcion() {
        //#if MC >= 26.1
        //$$ return buscar("fullscreen") != null;
        //#else
        return true;
        //#endif
    }

    /** ¿La ventana está ahora sin bordes y del tamaño de su monitor? (Para las pruebas; solo antes de 26.1.) */
    public static boolean estaSinBordes() {
        //#if MC >= 26.1
        //$$ return false;
        //#else
        return VentanaGlfw.estaSinBordes();
        //#endif
    }

    /** El tamaño de la ventana ahora ({ancho, alto}); y para ponerle uno (las pruebas la dejan como estaba; solo antes de 26.1). */
    public static int[] tamano() {
        //#if MC >= 26.1
        //$$ return new int[] {0, 0};
        //#else
        return VentanaGlfw.tamano();
        //#endif
    }

    public static void tamano(int ancho, int alto) {
        //#if MC < 26.1
        VentanaGlfw.tamano(ancho, alto);
        //#endif
    }

    //#if MC >= 26.1
    //$$ /** Una opción de Minecraft por el nombre de su método en Options (null si no existe en esta versión). */
    //$$ private static Object buscar(String nombre) {
    //$$     try {
    //$$         Object o = Minecraft.getInstance().options;
    //$$         return o.getClass().getMethod(nombre).invoke(o);
    //$$     } catch (ReflectiveOperationException | RuntimeException e) {
    //$$         return null;
    //$$     }
    //$$ }
    //$$
    //$$ /** Le pone un valor a una opción de sí/no (Minecraft la aplica al cambiarla). Devuelve si existía. */
    //$$ private static boolean opcion(String nombre, boolean valor) {
    //$$     Object op = buscar(nombre);
    //$$     if (op == null) {
    //$$         return false;
    //$$     }
    //$$     try {
    //$$         Object tiene = op.getClass().getMethod("get").invoke(op);
    //$$         if (!Boolean.valueOf(valor).equals(tiene)) {
    //$$             op.getClass().getMethod("set", Object.class).invoke(op, valor);
    //$$         }
    //$$         return true;
    //$$     } catch (ReflectiveOperationException | RuntimeException e) {
    //$$         AxelisCore.LOGGER.warn("AXCORE_PANTALLA no se pudo cambiar la opción {}", nombre, e);
    //$$         return false;
    //$$     }
    //$$ }
    //#endif
}
