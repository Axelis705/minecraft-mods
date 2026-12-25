package com.axeliscore.rendimiento.client;

import com.axeliscore.AxelisCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * (Cliente) ¿Qué mod gasta más? Durante unos segundos mira muchas veces por segundo qué está haciendo el hilo que dibuja, y a cada vistazo
 * le apunta un punto al mod que estaba trabajando. Al final reparte el tiempo de cada cuadro entre los mods, Minecraft y lo que se pasó
 * esperando (a la tarjeta de video o al límite de cuadros). Vale para cualquier mod, no solo los de Axelis. Se abre en F8, Rendimiento; el
 * resultado queda también en el registro del juego (renglones AXCORE_MEDIDOR).
 */
public final class Medidor {
    /** Un renglón del resultado: de quién es, cuántos milisegundos de cada cuadro se lleva y qué parte del total. */
    public record Parte(String nombre, double ms, double parte, String donde) {
    }

    public static final String MINECRAFT = "*minecraft", ESPERA = "*espera";
    private static final int CADA_MS = 3;
    /** El último resultado, del que más gasta al que menos (null si no se ha medido). */
    public static volatile List<Parte> resultado;
    public static volatile double fps;
    private static volatile boolean midiendo;
    private static int archivo;
    private static Map<String, String> clases;

    private Medidor() {
    }

    public static boolean midiendo() {
        return midiendo;
    }

    /** De qué mod es cada clase (nombre de la clase, id del mod). Se arma la primera vez. */
    private static Map<String, String> clases() {
        if (clases == null) {
            Map<String, String> m = new HashMap<>();
            //#if MC >= 26.1
            //$$ List<IModFileInfo> archivos = ModList.getModFiles();
            //#else
            List<IModFileInfo> archivos = ModList.get().getModFiles();
            //#endif
            for (IModFileInfo f : archivos) {
                if (f.getMods().isEmpty()) {
                    continue;
                }
                String id = f.getMods().get(0).getModId();
                if (id.equals("minecraft") || id.equals("forge")) {
                    continue;
                }
                f.getFile().getScanResult().getClasses().forEach(c -> m.put(c.clazz().getClassName(), id));
            }
            clases = m;
        }
        return clases;
    }

    /** Mide durante esos segundos sin trabar el juego; al terminar llama a "listo" en el hilo del juego. */
    public static void medir(int segundos, Runnable listo) {
        if (midiendo) {
            return;
        }
        midiendo = true;
        Map<String, String> de = clases();
        Thread dibujo = Thread.currentThread();         // (los ajustes y las pruebas corren en el hilo que dibuja)
        Thread t = new Thread(() -> {
            Map<String, Integer> puntos = new HashMap<>();
            Map<String, Map<String, Integer>> donde = new HashMap<>();
            int total = 0;
            Map<String, Integer> pilas = com.axeliscore.test.ClientTest.enabled() ? new HashMap<>() : null;
            long cuadros0 = RendimientoCliente.cuadros, t0 = System.nanoTime(), fin = t0 + segundos * 1_000_000_000L;
            try {
                while (System.nanoTime() < fin) {
                    StackTraceElement[] pila = dibujo.getStackTrace();
                    total++;
                    if (pilas != null) {
                        StringBuilder s = new StringBuilder();
                        for (int i = pila.length - 1; i >= 0; i--) {
                            s.append(pila[i].getClassName()).append('.').append(pila[i].getMethodName()).append(';');
                        }
                        pilas.merge(s.toString(), 1, Integer::sum);
                    }
                    String quien = MINECRAFT, sitio = null;
                    for (int i = 0; i < pila.length; i++) {
                        String c = pila[i].getClassName(), n = pila[i].getMethodName();
                        if (i < 6 && espera(n)) {
                            quien = ESPERA;
                            break;
                        }
                        String mod = de.get(c);
                        if (mod == null) {
                            int corte = c.indexOf('$');
                            mod = corte > 0 ? de.get(c.substring(0, corte)) : null;
                        }
                        if (mod != null && !(mod.equals(AxelisCore.MODID) && (c.endsWith("Medidor") || c.endsWith("Medidor$1")))) {
                            quien = mod;
                            sitio = c.substring(c.lastIndexOf('.') + 1) + "." + n;
                            break;
                        }
                    }
                    if (sitio == null && pila.length > 0) {
                        // lo del juego: lo último que se estaba haciendo y qué parte de Minecraft lo pidió
                        sitio = pila[0].getMethodName();
                        int vistos = 0;
                        for (int i = 0; i < pila.length && vistos < 3; i++) {
                            String c = pila[i].getClassName();
                            if (c.startsWith("net.minecraft.") || c.startsWith("com.mojang.")) {
                                sitio += "<" + c.substring(c.lastIndexOf('.') + 1) + "." + pila[i].getMethodName();
                                vistos++;
                            }
                        }
                    }
                    puntos.merge(quien, 1, Integer::sum);
                    if (sitio != null) {
                        donde.computeIfAbsent(quien, k -> new HashMap<>()).merge(sitio, 1, Integer::sum);
                    }
                    Thread.sleep(CADA_MS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            double seg = (System.nanoTime() - t0) / 1e9;
            long cuadros = Math.max(1, RendimientoCliente.cuadros - cuadros0);
            double porCuadro = seg * 1000 / cuadros;
            int todos = Math.max(1, total);
            List<Parte> r = new ArrayList<>();
            puntos.forEach((k, v) -> {
                StringBuilder s = new StringBuilder();
                donde.getOrDefault(k, Map.of()).entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(6)
                        .forEach(x -> s.append(s.isEmpty() ? "" : ", ").append(x.getKey()).append(' ')
                                .append(String.format(Locale.ROOT, "%.2f", porCuadro * x.getValue() / todos)));
                r.add(new Parte(k, porCuadro * v / todos, (double) v / todos, s.toString()));
            });
            r.sort((a, b) -> Double.compare(b.ms, a.ms));
            fps = cuadros / seg;
            AxelisCore.LOGGER.info("AXCORE_MEDIDOR {} FPS, {} ms por cuadro, {} vistazos", String.format(Locale.ROOT, "%.1f", fps),
                    String.format(Locale.ROOT, "%.2f", porCuadro), total);
            for (Parte p : r) {
                AxelisCore.LOGGER.info("AXCORE_MEDIDOR {} ms={} parte={}% {}", p.nombre, String.format(Locale.ROOT, "%.3f", p.ms),
                        String.format(Locale.ROOT, "%.1f", p.parte * 100), p.donde);
            }
            if (pilas != null) {
                // (pruebas) las pilas completas, para ver en qué se va el tiempo dentro de Minecraft
                StringBuilder s = new StringBuilder("#ms por cuadro " + porCuadro + " vistazos " + total + "\n");
                pilas.forEach((k, v) -> s.append(v).append(' ').append(k).append('\n'));
                try {
                    java.nio.file.Files.writeString(java.nio.file.Path.of("logs", "medidor-" + ++archivo + ".txt"), s);
                } catch (java.io.IOException e) {
                    AxelisCore.LOGGER.warn("AXCORE_MEDIDOR no se pudo guardar", e);
                }
            }
            resultado = r;
            midiendo = false;
            Minecraft.getInstance().execute(listo);
        }, "Axelis: medidor");
        t.setDaemon(true);
        t.start();
    }

    /** Métodos donde el juego solo está esperando: a que la tarjeta de video acabe, a la pantalla o al límite de cuadros. */
    private static boolean espera(String metodo) {
        return metodo.contains("SwapBuffers") || metodo.contains("WaitEvents") || metodo.equals("limitDisplayFPS") || metodo.contains("ClientWaitSync")
                || metodo.equals("nglFinish") || metodo.contains("QueuePresent") || metodo.contains("AcquireNextImage") || metodo.contains("WaitForFences")
                || metodo.contains("SwapWindow") || metodo.contains("WaitSemaphores");
    }

    /** El nombre para mostrar. */
    public static String nombre(String id) {
        if (id.startsWith("*")) {
            return net.minecraft.network.chat.Component.translatable("axelis_core.medidor." + id.substring(1)).getString();
        }
        //#if MC >= 26.1
        //$$ return ModList.getModContainerById(id).map(c -> c.getModInfo().getDisplayName()).orElse(id);
        //#else
        return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getDisplayName()).orElse(id);
        //#endif
    }
}
