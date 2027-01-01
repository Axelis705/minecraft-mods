package com.campanero.client;

import com.axeliscore.shaders.client.ShadersCore;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;

import java.util.Locale;

/**
 * Mide qué tan pesada es la pelea en esa computadora y lo deja en el registro ({@code CAMPANERO_FPS}), fase por fase: los FPS, lo que tarda el
 * procesador en preparar un cuadro y lo que tarda la tarjeta de video en pintarlo (con sus propios cronómetros), y de eso, cuánto es nuestro.
 */
final class Medidor {
    /** Lo que se mide por separado en la tarjeta de video. */
    static final int CUADRO = 0, CIELO = 1, EDIFICIOS = 2, JEFE = 3, MAGIA = 4, CONGELADO = 5;
    private static final String[] PARTES = {"todo", "cielo", "edificios", "jefe", "magia", "congelado"};
    /** Dormido, las tres fases, las doce y las cinemáticas. */
    private static final String[] MOMENTOS = {"dormido", "fase1", "fase2", "fase3", "doce", "cine"};
    private static final int N = PARTES.length, VUELTAS = 6;

    private static final class Cuenta {
        int segundos, fps, peor = 9999, cuadros, cuadrosGpu;
        double cpu;
        final double[] gpu = new double[N];
    }

    private static Cuenta[] cuentas = nuevas();
    private static final int[][] RELOJES = new int[VUELTAS][];
    private static final boolean[][] PUESTO = new boolean[VUELTAS][N * 2];
    private static int t, momento = -1, vuelta, puede = -1, cerca;
    private static long inicio;
    private static double promedio = -1;
    private static boolean mide;

    private Medidor() {
    }

    private static Cuenta[] nuevas() {
        Cuenta[] c = new Cuenta[MOMENTOS.length];
        for (int i = 0; i < c.length; i++) {
            c[i] = new Cuenta();
        }
        return c;
    }

    /** Milisegundos que la tarjeta de video tarda por cuadro (promedio de los últimos), o -1 si no se puede saber. */
    static double gpu() {
        return promedio;
    }

    // ------------------------------------------------------------------ los cronómetros

    private static void marcar(int cual) {
        if (!mide || PUESTO[vuelta][cual]) {
            return;
        }
        PUESTO[vuelta][cual] = true;
        ARBTimerQuery.glQueryCounter(RELOJES[vuelta][cual], ARBTimerQuery.GL_TIMESTAMP);
    }

    static void empieza(int parte) {
        marcar(parte * 2);
    }

    static void acaba(int parte) {
        marcar(parte * 2 + 1);
    }

    static void cuadro(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            mide = false;
            if (momento < 0) {
                promedio = -1;
                return;
            }
            if (puede < 0) {
                puede = GL.getCapabilities().GL_ARB_timer_query ? 1 : 0;
            }
            inicio = System.nanoTime();
            if (puede == 0) {
                return;
            }
            vuelta = (vuelta + 1) % VUELTAS;
            if (RELOJES[vuelta] == null) {
                RELOJES[vuelta] = new int[N * 2];
                GL15.glGenQueries(RELOJES[vuelta]);
            } else {
                leer();
            }
            java.util.Arrays.fill(PUESTO[vuelta], false);
            mide = true;
            empieza(CUADRO);
            return;
        }
        if (momento >= 0 && inicio != 0) {
            Cuenta c = cuentas[momento];
            c.cuadros++;
            c.cpu += (System.nanoTime() - inicio) / 1.0E6;
        }
        acaba(CUADRO);
        mide = false;
    }

    /** Lo de hace seis cuadros, que ya terminó: preguntar por algo más nuevo haría esperar al juego. */
    private static void leer() {
        int[] q = RELOJES[vuelta];
        boolean[] p = PUESTO[vuelta];
        if (!p[0] || !p[1] || GL15.glGetQueryObjecti(q[1], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) {
            return;
        }
        Cuenta c = cuentas[momento];
        for (int i = 0; i < N; i++) {
            if (p[i * 2] && p[i * 2 + 1]) {
                double ms = (ARBTimerQuery.glGetQueryObjectui64(q[i * 2 + 1], GL15.GL_QUERY_RESULT) - ARBTimerQuery.glGetQueryObjectui64(q[i * 2], GL15.GL_QUERY_RESULT)) / 1.0E6;
                if (ms < 0 || ms > 2000) {
                    return;
                }
                c.gpu[i] += ms;
                if (i == CUADRO) {
                    promedio = promedio < 0 ? ms : promedio + (ms - promedio) * 0.03;
                }
            }
        }
        c.cuadrosGpu++;
    }

    // ------------------------------------------------------------------ cada segundo

    static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Campanero j = null;
        if (mc.level != null && mc.player != null) {
            for (Entity x : mc.level.entitiesForRendering()) {
                if (x instanceof Campanero c && c.distanceTo(mc.player) < 64) {
                    j = c;
                }
            }
        }
        momento = j == null || mc.isPaused() ? -1 : Cinta.activa() ? 5 : j.dormido() ? 0 : j.detenido() ? 4 : 1 + Math.max(0, Math.min(2, j.fase()));
        if (++t % 20 != 0) {
            return;
        }
        if (momento >= 0) {
            Cuenta c = cuentas[momento];
            int f = mc.getFps();
            c.segundos++;
            c.fps += f;
            c.peor = Math.min(c.peor, f);
            cerca = 0;
        } else if (mc.level == null || ++cerca > 2 && !mc.isPaused()) {
            anotar(mc);
        }
    }

    private static void anotar(Minecraft mc) {
        int pelea = 0;
        for (int i = 1; i < cuentas.length; i++) {
            pelea += cuentas[i].segundos;
        }
        if (pelea > 5) {
            CampaneroMod.LOGGER.info("CAMPANERO_FPS segundos={} pantalla={}x{} completa={} vsync={} limite={} graficos={} shaders={} distancia={} ligero={}", pelea, mc.getWindow().getWidth(),
                    mc.getWindow().getHeight(), mc.options.fullscreen().get(), mc.options.enableVsync().get(), mc.options.framerateLimit().get(), mc.options.graphicsMode().get(),
                    ShadersCore.activos() ? ShadersCore.CALIDADES[ShadersCore.calidad()] : "no", mc.options.renderDistance().get(), Mundo.ligero());
            for (int i = 0; i < cuentas.length; i++) {
                Cuenta c = cuentas[i];
                if (c.segundos == 0) {
                    continue;
                }
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < N && c.cuadrosGpu > 0; k++) {
                    b.append(String.format(Locale.ROOT, " %s=%.2f", PARTES[k], c.gpu[k] / c.cuadrosGpu));
                }
                CampaneroMod.LOGGER.info("CAMPANERO_FPS {} segundos={} promedio={} peor={} procesador={}ms tarjeta(ms):{}", MOMENTOS[i], c.segundos, c.fps / c.segundos, c.peor,
                        String.format(Locale.ROOT, "%.2f", c.cpu / Math.max(1, c.cuadros)), b.length() == 0 ? " no se puede medir" : b);
            }
        }
        if (pelea > 0 || cuentas[0].segundos > 0) {
            cuentas = nuevas();
        }
    }
}
