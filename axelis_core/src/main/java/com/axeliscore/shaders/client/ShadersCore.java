package com.axeliscore.shaders.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.rendimiento.client.ShadersAjenos;

/**
 * (Cliente) Los shaders propios del Core (API 26): luz del sol con sombras, agua con reflejos, resplandor, rayos de luz, rincones con
 * sombra y tres estilos de color. Vienen apagados; se prenden en los ajustes (F8, pestaña Shaders).
 * <p>
 * Se apagan solos si hay un paquete de shaders de Oculus/Iris puesto. Con Embeddium (que dibuja el terreno a su manera) quedan los efectos de
 * pantalla: resplandor, rayos, rincones, neblina y color, sin las sombras del sol ni el agua. Si algo falla en una tarjeta de video, se
 * apagan y el juego sigue como siempre.
 */
public final class ShadersCore {
    private static Boolean prendidos;
    private static int estilo = -1, calidad = -1;
    /** Algo falló al cargarlos o al dibujar: se quedan apagados hasta recargar los recursos (F3 + T). */
    static boolean rotos;

    private ShadersCore() {
    }

    /** ¿Esta versión del juego los tiene? */
    public static boolean hay() {
        //#if MC >= 1.21.2 && MC < 26.1
        //$$ return false;
        //#else
        return true;
        //#endif
    }

    /** ¿El jugador los quiere prendidos? (Aunque ahora mismo no se vean por un paquete de otro mod.) */
    public static boolean elegidos() {
        if (prendidos == null) {
            prendidos = Config.of(AxelisCore.MODID).bool("shaders", false, "Shaders propios del Core: sol con sombras, agua, resplandor y color");
        }
        return hay() && prendidos;
    }

    /** ¿Se están dibujando ahora? */
    public static boolean activos() {
        return elegidos() && !rotos && !ShadersAjenos.enUso();
    }

    public static void prender(boolean v) {
        prendidos = v;
        rotos = false;
        Config.of(AxelisCore.MODID).set("shaders", v);
        //#if MC < 1.21.2
        if (!v) {
            Sombreado.apagar();
        }
        //#endif
    }

    public static Estilo estilo() {
        if (estilo < 0) {
            estilo = Config.of(AxelisCore.MODID).num("shaders_estilo", 0, 0, Estilo.values().length - 1, "Estilo: 0 cálido, 1 fantasía, 2 natural");
        }
        return Estilo.values()[estilo];
    }

    public static void estilo(Estilo e) {
        estilo = e.ordinal();
        Config.of(AxelisCore.MODID).set("shaders_estilo", estilo);
    }

    /** 0 ligera, 1 media, 2 alta. */
    public static int calidad() {
        if (calidad < 0) {
            calidad = Config.of(AxelisCore.MODID).num("shaders_calidad", 1, 0, 2, "Calidad: 0 ligera, 1 media, 2 alta");
        }
        return calidad;
    }

    public static void calidad(int c) {
        calidad = Math.max(0, Math.min(2, c));
        Config.of(AxelisCore.MODID).set("shaders_calidad", calidad);
        //#if MC < 1.21.2
        Sombreado.apagar();
        //#endif
    }

    /** Lo que hay que decirle al jugador si están prendidos y no se ven del todo: "ajeno", "rotos", "embeddium", "mitad", o null si todo va bien. */
    public static String aviso() {
        if (!elegidos()) {
            return null;
        }
        //#if MC < 1.21.2
        return ShadersAjenos.enUso() ? "ajeno" : rotos ? "rotos" : Sombreado.TERRENO_AJENO ? "embeddium" : null;
        //#else
        //$$ return "mitad";
        //#endif
    }

    static void fallo(String que, Throwable e) {
        rotos = true;
        AxelisCore.LOGGER.warn("Shaders del Core: falló {}; se apagan y el juego sigue como siempre", que, e);
        //#if MC < 1.21.2
        Sombreado.apagar();
        //#endif
    }
}
