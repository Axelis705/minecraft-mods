package com.axeliscore.shaders.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.client.Minecraft;

/**
 * Los shaders se ajustan solos para que el juego no se trabe. Si los cuadros por segundo caen, se aligera por pasos lo que menos se nota
 * (qué tan seguido y qué tan grande se dibujan las sombras, cuántas muestras llevan las nubes y el aire); si vuelve a sobrar, se recupera.
 * Si aligerar no ayuda, es que lo lento no son los shaders: se deja todo como estaba y se espera. Se apaga en F8.
 */
public final class Ajuste {
    static final int MAXIMO = 3;
    private static final float[] PASOS = {1F, 0.68F, 0.48F, 0.34F};
    private static final long[] CADA = {22_000_000L, 33_000_000L, 45_000_000L, 66_000_000L};
    private static final int[] RADIO_ULTRA = {112, 96, 80, 64}, RADIO_MEDIA = {88, 80, 68, 56};

    private static Boolean prendido;
    private static int nivel, malas, buenas;
    private static long antes, desde, esperar;
    private static int cuadros;
    /** Los que daba antes de aligerar, para saber si sirvió. */
    private static float fpsAntes;
    /** Hasta cuándo no se intenta recuperar (cada vez que recuperar sale mal, se espera más). */
    private static long noSubir;
    private static long castigo = 20_000_000_000L;
    /** (Pruebas) Los cuadros que hay que fingir; 0 = los de verdad. */
    public static float fingir;

    private Ajuste() {
    }

    public static boolean prendido() {
        if (prendido == null) {
            prendido = Config.of(AxelisCore.MODID).bool("shaders_auto", true, "Los shaders se aligeran solos si bajan los cuadros por segundo");
        }
        return prendido;
    }

    public static void prender(boolean v) {
        prendido = v;
        Config.of(AxelisCore.MODID).set("shaders_auto", v);
        reiniciar();
    }

    /** Cuánto se ha aligerado: 0 = nada, 3 = lo más que se puede. */
    public static int nivel() {
        return nivel;
    }

    static void reiniciar() {
        nivel = 0;
        malas = 0;
        buenas = 0;
        fpsAntes = 0;
        antes = 0;
        castigo = 20_000_000_000L;
        noSubir = 0;
        // los primeros segundos no cuentan: se están cargando el mundo y los programas
        esperar = System.nanoTime() + 6_000_000_000L;
    }

    static float pasos() {
        return PASOS[nivel];
    }

    static long cadaCuanto(boolean ultra) {
        return ultra ? CADA[nivel] : Math.max(33_000_000L, CADA[nivel]);
    }

    /** Cada cuánto, como mucho, se empieza a dibujar otra vez el terreno del mapa de sombras si cambió algo. */
    static long cadaTerreno() {
        return CADA[nivel] * 2;
    }

    /** Hasta dónde y cuántas criaturas hacen sombra. */
    static double criaturasLejos() {
        return 40 - nivel * 5;
    }

    static int criaturasCuantas() {
        return new int[]{40, 26, 16, 9}[nivel];
    }

    static int lado(boolean ultra) {
        return ultra && nivel < 2 ? 4096 : ultra || nivel < 3 ? 2048 : 1024;
    }

    static float radio(boolean ultra) {
        return (ultra ? RADIO_ULTRA : RADIO_MEDIA)[nivel];
    }

    /** Los rincones van a la mitad del tamaño. */
    static boolean rinconesChicos(boolean ultra) {
        return !ultra || nivel >= 2;
    }

    /** Cada cuadro. */
    static void cuadro() {
        if (!prendido() || ShadersCore.medir || ShadersCore.calidad() == ShadersCore.PATATA || fingir == 0 && !System.getProperty("axcore.autotest", "").isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        long n = System.nanoTime();
        if (fingir == 0 && (!mc.isWindowActive() || mc.isPaused())) {
            antes = 0;
            esperar = Math.max(esperar, n + 1_500_000_000L);
            return;
        }
        if (n < esperar) {
            antes = 0;
            return;
        }
        if (antes == 0 || fingir == 0 && n - antes > 1_000_000_000L) {
            // empieza la cuenta (un tirón de un segundo es carga del mundo, no los shaders)
            antes = n;
            desde = n;
            cuadros = 0;
            return;
        }
        antes = n;
        cuadros++;
        if (n - desde < 1_500_000_000L) {
            return;
        }
        float fps = fingir > 0 ? fingir : cuadros * 1e9F / (n - desde);
        desde = n;
        cuadros = 0;
        ver(fps, mc.options.framerateLimit().get(), n);
    }

    private static void ver(float fps, int limite, long n) {
        float bien = Math.min(50F, limite * 0.80F);
        if (fpsAntes > 0) {
            // recién se aligeró: ¿sirvió?
            float gano = fps / fpsAntes;
            fpsAntes = 0;
            if (gano < 1.05F && fps < bien) {
                cambiar(nivel - 1, fps, "aligerar no ayudó: lo lento es otra cosa");
                esperar = n + 60_000_000_000L;
                malas = 0;
                return;
            }
        }
        if (fps < bien) {
            buenas = 0;
            if (++malas >= 2 && nivel < MAXIMO) {
                malas = 0;
                if (noSubir > 0 && n < noSubir) {
                    castigo = Math.min(600_000_000_000L, castigo * 2);      // se había recuperado hace poco y no aguantó
                }
                fpsAntes = fps;
                cambiar(nivel + 1, fps, "van lentos");
                esperar = n + 700_000_000L;
            }
            return;
        }
        malas = 0;
        if (nivel > 0 && fps >= Math.min(80F, limite * 0.95F)) {
            if (++buenas >= 6 && n > noSubir) {
                buenas = 0;
                noSubir = n + castigo;
                cambiar(nivel - 1, fps, "sobran");
                esperar = n + 700_000_000L;
            }
        } else {
            buenas = 0;
        }
    }

    private static void cambiar(int a, float fps, String que) {
        nivel = Math.max(0, Math.min(MAXIMO, a));
        AxelisCore.LOGGER.info("AXCORE_SHADERS_AJUSTE nivel={} fps={} ({})", nivel, Math.round(fps), que);
    }
}
