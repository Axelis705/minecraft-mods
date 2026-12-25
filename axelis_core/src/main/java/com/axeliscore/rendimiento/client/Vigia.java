package com.axeliscore.rendimiento.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.client.Minecraft;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * (Cliente) Si el juego va lento un buen rato, anota solo en su registro (latest.log) qué lo está frenando: qué mod se lleva el tiempo de
 * cada cuadro (con {@link Medidor}) y cómo está la computadora (procesador, memoria, tarjeta de video, los hilos que más trabajan). Así se
 * sabe la causa sin que el jugador tenga que hacer nada. También anota una vez cuando va bien, para poder comparar. No manda nada a ningún
 * lado. Se apaga con "vigia" en {@code config/axelis_core.json}.
 */
public final class Vigia {
    private static final int LENTO = 45, SEGUNDOS = 8;
    private static int vuelta, lentos, dentro, lentas, buenas;
    private static long espera;
    private static Boolean prendido;

    private Vigia() {
    }

    /** Cada tick del cliente. */
    static void tick() {
        if (++vuelta % 20 != 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            dentro = 0;
            lentos = 0;
            return;
        }
        if (prendido == null) {
            prendido = !com.axeliscore.test.ClientTest.enabled() && Config.of(AxelisCore.MODID).bool("vigia", true,
                    "Si el juego va lento, anotar en el registro (latest.log) qué lo frena. No manda nada a ningún lado");
        }
        if (!prendido || mc.isPaused() || !mc.isWindowActive()) {
            lentos = 0;
            return;
        }
        dentro++;
        int tope = mc.options.framerateLimit().get();
        lentos = mc.getFps() < Math.min(LENTO, tope * 0.7F) ? lentos + 1 : 0;
        if (dentro < 20 || Medidor.midiendo() || System.nanoTime() < espera) {
            return;
        }
        if (lentos >= 6 && lentas < 4) {
            lentas++;
            medir("va lento");
        } else if (lentos == 0 && dentro > 60 && buenas < 2) {
            buenas++;
            medir("va bien");
        }
    }

    /** Mide unos segundos y lo deja en el registro. */
    public static void medir(String que) {
        espera = System.nanoTime() + 60_000_000_000L;
        Minecraft mc = Minecraft.getInstance();
        AxelisCore.LOGGER.info("AXCORE_VIGIA {}: fps={} entro_hace={}s shaders={}", que, mc.getFps(), dentro,
                com.axeliscore.shaders.client.ShadersCore.activos() ? com.axeliscore.shaders.client.ShadersCore.calidad() + "/" + com.axeliscore.shaders.client.Ajuste.nivel() : "no");
        Map<Long, Long> antes = hilos();
        long gc = basura(), t0 = System.nanoTime();
        procesador();                       // (la primera lectura solo marca desde dónde se cuenta)
        Medidor.medir(SEGUNDOS, () -> {
            double seg = (System.nanoTime() - t0) / 1e9;
            AxelisCore.LOGGER.info("AXCORE_VIGIA pc: {} memoria={} limpieza={}ms {} {}", procesador(), memoria(), basura() - gc, video(), mundo(mc));
            AxelisCore.LOGGER.info("AXCORE_VIGIA hilos: {}", losQueMas(antes, seg));
        });
    }

    private static String procesador() {
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean o) {
                double todo = o.getCpuLoad() * 100, juego = o.getProcessCpuLoad() * 100;
                return String.format(Locale.ROOT, "procesador=%.0f%% (juego %.0f%%, otros programas %.0f%%, %d hilos) ram_libre=%dMB de %dMB", todo, juego, Math.max(0, todo - juego),
                        o.getAvailableProcessors(), o.getFreeMemorySize() >> 20, o.getTotalMemorySize() >> 20);
            }
        } catch (Throwable e) {
            // esta máquina de Java no lo dice
        }
        return "procesador=?";
    }

    private static String memoria() {
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory() >> 20) + "/" + (r.maxMemory() >> 20) + "MB";
    }

    /** Milisegundos que Java lleva limpiando memoria. */
    private static long basura() {
        long n = 0;
        for (var g : ManagementFactory.getGarbageCollectorMXBeans()) {
            n += Math.max(0, g.getCollectionTime());
        }
        return n;
    }

    private static Map<Long, Long> hilos() {
        Map<Long, Long> m = new HashMap<>();
        try {
            var b = ManagementFactory.getThreadMXBean();
            for (long id : b.getAllThreadIds()) {
                m.put(id, b.getThreadCpuTime(id));
            }
        } catch (RuntimeException e) {
            // no lo dice
        }
        return m;
    }

    private static String losQueMas(Map<Long, Long> antes, double seg) {
        Map<String, double[]> por = new HashMap<>();
        var b = ManagementFactory.getThreadMXBean();
        hilos().forEach((id, t) -> {
            var info = b.getThreadInfo(id);
            double k = (t - antes.getOrDefault(id, 0L)) / 1e7 / seg;
            if (info != null && k > 0) {
                // los trabajadores van juntos: "Worker-Main-3" y "Worker-Main-8" son lo mismo
                double[] a = por.computeIfAbsent(info.getThreadName().replaceAll("[-#\\s]*\\d+$", ""), x -> new double[2]);
                a[0] += k;
                a[1]++;
            }
        });
        List<Map.Entry<String, double[]>> l = new ArrayList<>(por.entrySet());
        l.sort((x, y) -> Double.compare(y.getValue()[0], x.getValue()[0]));
        StringBuilder s = new StringBuilder();
        for (var e : l.subList(0, Math.min(8, l.size()))) {
            s.append(s.isEmpty() ? "" : ", ").append(e.getKey()).append(e.getValue()[1] > 1 ? " x" + (int) e.getValue()[1] : "")
                    .append(String.format(Locale.ROOT, "=%.0f%%", e.getValue()[0]));
        }
        return s.toString();
    }

    private static String video() {
        try {
            var c = org.lwjgl.opengl.GL.getCapabilities();
            String s = "video=" + org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER);
            if (c.GL_NVX_gpu_memory_info) {
                s += " vram_libre=" + (org.lwjgl.opengl.GL11.glGetInteger(0x9049) >> 10) + "MB de " + (org.lwjgl.opengl.GL11.glGetInteger(0x9048) >> 10) + "MB";
            }
            return s;
        } catch (Throwable e) {
            return "video=?";               // 26.x puede ir con Vulkan
        }
    }

    private static String mundo(Minecraft mc) {
        if (mc.level == null) {
            return "";
        }
        String s = mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + " criaturas=" + mc.level.getEntityCount();
        //#if MC >= 26.1
        //#elif MC >= 1.20.2
        //$$ s += " " + mc.levelRenderer.getSectionStatistics();
        //#else
        s += " " + mc.levelRenderer.getChunkStatistics();
        //#endif
        var srv = mc.getSingleplayerServer();
        if (srv != null) {
            //#if MC >= 1.20.3
            //$$ s += String.format(Locale.ROOT, " tick=%.1fms", srv.getAverageTickTimeNanos() / 1e6);
            //#else
            s += String.format(Locale.ROOT, " tick=%.1fms", srv.getAverageTickTime());
            //#endif
        }
        return s;
    }
}
