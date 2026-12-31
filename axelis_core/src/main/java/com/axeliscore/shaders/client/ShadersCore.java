package com.axeliscore.shaders.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.rendimiento.client.ShadersAjenos;

/**
 * (Cliente) Los shaders propios del Core (API 26): luz del sol con sombras, agua con reflejos, resplandor, rayos de luz, rincones con
 * sombra y color. Vienen apagados; se prenden en los ajustes (F8, pestaña Shaders), con tres calidades, cada una mejor que la anterior:
 * <ul>
 * <li><b>patata</b>: luz y color, viento en las plantas, agua con el cielo reflejado y resplandor. Sin mapa de sombras: para cualquier PC.</li>
 * <li><b>media</b>: sombras del sol, reflejos de lo que hay alrededor, rayos de sol y rincones con sombra.</li>
 * <li><b>ultra</b>: shaders completos, para tarjetas de video fuertes: cielo y nubes con volumen, bloques con relieve, sombras que se
 * suavizan, reflejos en charcos y bloques pulidos, lava que corre, y un Nether y un End con su propio cielo y su propia luz.</li>
 * </ul>
 * <p>
 * Se apagan solos si hay un paquete de shaders de Oculus/Iris puesto. Con Embeddium (que dibuja el terreno a su manera) quedan los efectos de
 * pantalla: resplandor, rayos, rincones, neblina y color, sin las sombras del sol ni el agua. Si algo falla en una tarjeta de video, se
 * apagan y el juego sigue como siempre.
 */
public final class ShadersCore {
    private static Boolean prendidos;
    private static int calidad = -1;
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

    private static long mapaFue;

    /** ¿Ya toca dibujar otra vez el mapa de sombras? En ultra unas 45 veces por segundo y en media 30: con más no se nota y sí pesa. */
    static boolean tocaMapa() {
        long n = System.nanoTime();
        if (com.axeliscore.plat.Reloj.detenido()) {
            return true;
        }
        if (n - mapaFue < Ajuste.cadaCuanto(calidad() == ULTRA)) {
            return false;
        }
        mapaFue = n;
        return true;
    }

    private static int cuadrosVistos, sondas;
    private static long sondaDesde;

    /**
     * Cada cuadro. A ratos mide unos pocos cuadros por partes y lo deja en el registro del juego (latest.log): así, si a alguien le va lento,
     * se sabe qué parte es sin pedirle nada más.
     */
    static void sonda(int pedazos) {
        Ajuste.cuadro();
        if (medir && sondaDesde == 0) {
            return;                 // la prueba está midiendo por su cuenta
        }
        cuadrosVistos++;
        if (sondaDesde == 0 && sondas < 6 && cuadrosVistos > 400) {
            sondaDesde = System.nanoTime();
            cuadrosVistos = 0;
            medir = true;
            TIEMPOS.clear();
        } else if (sondaDesde != 0 && cuadrosVistos >= 12) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            medir = false;
            sondas++;
            AxelisCore.LOGGER.info("AXCORE_SHADERS_TIEMPOS calidad={} aligerado={} {}x{} distancia={} fps={} pedazos_en_mapa={} ms: {}", calidad(), Ajuste.nivel(), mc.getWindow().getWidth(),
                    mc.getWindow().getHeight(), mc.options.renderDistance().get(), mc.getFps(), pedazos, tiempos());
            sondaDesde = 0;
            cuadrosVistos = sondas * -1200;
        }
    }

    // ---- (pruebas) cuánto tarda cada parte
    /** (Pruebas) Con esto prendido se espera a que la tarjeta de video acabe cada parte, para medirla sola. */
    public static boolean medir;
    private static final java.util.Map<String, long[]> TIEMPOS = new java.util.LinkedHashMap<>();
    private static long reloj;

    static void reloj(String parte) {
        if (!medir) {
            return;
        }
        try {
            org.lwjgl.opengl.GL.getCapabilities();
            org.lwjgl.opengl.GL11.glFinish();
        } catch (IllegalStateException e) {
            // 26.x puede ir con Vulkan: ahí solo se mide lo que tarda el procesador
        }
        long n = System.nanoTime();
        if (parte != null) {
            long[] t = TIEMPOS.computeIfAbsent(parte, k -> new long[2]);
            t[0] += n - reloj;
            t[1]++;
        }
        reloj = n;
    }

    /** (Pruebas) Milisegundos por cuadro de cada parte, y empieza de nuevo. */
    public static String tiempos() {
        StringBuilder b = new StringBuilder();
        TIEMPOS.forEach((k, t) -> b.append(k).append('=').append(String.format(java.util.Locale.ROOT, "%.1f ", t[0] / 1e6 / Math.max(1, t[1]))));
        TIEMPOS.clear();
        return b.toString();
    }

    /** ¿Se están dibujando ahora? */
    public static boolean activos() {
        return elegidos() && !rotos && !ShadersAjenos.enUso();
    }

    public static void prender(boolean v) {
        prendidos = v;
        rotos = false;
        Ajuste.reiniciar();
        Config.of(AxelisCore.MODID).set("shaders", v);
        //#if MC < 1.21.2
        if (!v) {
            Sombreado.apagar();
        }
        //#elif MC >= 26.3
        //$$ Mundo26.apagar();
        //#endif
    }

    /** Las calidades, de la más ligera a la mejor. */
    public static final int PATATA = 0, MEDIA = 1, ULTRA = 2;
    /** Sus nombres para los textos y las pruebas. */
    public static final String[] CALIDADES = {"patata", "media", "ultra"};

    /** La calidad elegida: {@link #PATATA}, {@link #MEDIA} o {@link #ULTRA}. */
    public static int calidad() {
        if (calidad < 0) {
            calidad = Config.of(AxelisCore.MODID).num("shaders_calidad", 1, 0, 2, "Calidad de los shaders: 0 patata, 1 media, 2 ultra");
        }
        return calidad;
    }

    public static void calidad(int c) {
        calidad = Math.max(0, Math.min(2, c));
        sondas = 0;
        cuadrosVistos = 0;
        Ajuste.reiniciar();
        Config.of(AxelisCore.MODID).set("shaders_calidad", calidad);
        //#if MC < 1.21.2
        Sombreado.apagar();
        //#elif MC >= 26.3
        //$$ Mundo26.apagar();
        //#endif
    }

    /** Lo que hay que decirle al jugador si están prendidos y no se ven del todo: "ajeno", "rotos", "embeddium", "mitad", o null si todo va bien. */
    public static String aviso() {
        if (!elegidos()) {
            return null;
        }
        //#if MC < 1.21.2
        return ShadersAjenos.enUso() ? "ajeno" : rotos ? "rotos" : Sombreado.TERRENO_AJENO ? "embeddium" : null;
        //#elif MC >= 26.3
        //$$ return Mundo26.roto ? "mitad" : null;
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
