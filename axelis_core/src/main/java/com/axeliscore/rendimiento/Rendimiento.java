package com.axeliscore.rendimiento;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraftforge.fml.ModList;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rendimiento (Core 2.1.0, API 26): mejoras para que el juego vaya más fluido y use menos memoria. Cada una se prende o apaga en los
 * ajustes (F8, pestaña Rendimiento) y se guarda en {@code config/axelis_core.json}. Ninguna cambia cómo se juega.
 * <ul>
 * <li><b>tapadas</b>: no se dibujan las criaturas ni los cofres, letreros, camas... que están detrás de paredes.</li>
 * <li><b>orbes</b>: los orbes de experiencia que caen juntos se unen en uno (vale lo mismo).</li>
 * <li><b>fondo</b>: con el juego minimizado, baja sus cuadros por segundo para no gastar la computadora.</li>
 * <li><b>memoria</b>: guarda una sola vez datos de los bloques y sus modelos que el juego repite miles de veces.</li>
 * <li><b>hojas</b>: no se dibujan las caras de las hojas que quedan muy adentro del árbol (las que se ven por los agujeros sí: el árbol se ve igual de tupido).</li>
 * <li><b>vsync</b>: con la sincronización vertical, un cuadro que llega tarde se muestra enseguida en vez de esperar (no cae de 60 a 30).</li>
 * </ul>
 * Si está instalado un mod que ya hace una de estas cosas (EntityCulling, Clumps, FerriteCore, Dynamic FPS, CullLeaves...), esa parte del
 * Core se hace a un lado sola.
 */
public final class Rendimiento {
    public static final String TAPADAS = "tapadas", ORBES = "orbes", FONDO = "fondo", MEMORIA = "memoria", HOJAS = "hojas", VSYNC = "vsync";

    /** Una mejora: si viene prendida, para qué sirve (en el archivo de opciones) y los mods que ya la hacen. */
    private record Mejora(boolean fabrica, String ayuda, String... otros) {
    }

    private static final Map<String, Mejora> TODAS = new LinkedHashMap<>();
    private static final Map<String, Boolean> PRENDIDAS = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        TODAS.put(TAPADAS, new Mejora(true, "No dibujar criaturas, cofres, letreros... que están detrás de paredes", "entityculling"));
        TODAS.put(ORBES, new Mejora(true, "Unir los orbes de experiencia que caen juntos (valen lo mismo)", "clumps"));
        //#if MC < 1.21.2
        TODAS.put(FONDO, new Mejora(true, "Bajar los cuadros por segundo con el juego minimizado", "dynamic_fps", "dynamicfps"));
        TODAS.put(MEMORIA, new Mejora(true, "Usar menos memoria para los bloques y sus modelos (al volver a abrir el juego)", "ferritecore"));
        TODAS.put(HOJAS, new Mejora(true, "No dibujar las caras de las hojas que quedan muy adentro del árbol", "cullleaves", "moreculling", "cull_less_leaves"));
        TODAS.put(VSYNC, new Mejora(true, "Con la sincronización vertical, no caer de golpe a la mitad de cuadros cuando uno llega tarde"));
        //#endif
    }

    private Rendimiento() {
    }

    /** (Core) Al arrancar. */
    public static void init() {
        Orbes.init();
    }

    /** Las mejoras que hay en esta versión del juego, en orden. */
    public static java.util.Set<String> claves() {
        return java.util.Collections.unmodifiableSet(TODAS.keySet());
    }

    /** ¿Hay otro mod instalado que ya hace esta mejora? Devuelve su nombre, o null. */
    public static String yaLoHace(String clave) {
        Mejora m = TODAS.get(clave);
        if (m != null) {
            for (String o : m.otros) {
                //#if MC >= 26.1
                //$$ if (ModList.isLoaded(o)) {
                //$$     return o;
                //$$ }
                //#else
                if (ModList.get() != null && ModList.get().isLoaded(o)) {
                    return ModList.get().getModContainerById(o).map(c -> c.getModInfo().getDisplayName()).orElse(o);
                }
                //#endif
            }
        }
        return null;
    }

    /** ¿Está prendida (y no la hace ya otro mod)? */
    public static boolean activa(String clave) {
        Boolean b = PRENDIDAS.get(clave);
        if (b == null) {
            Mejora m = TODAS.get(clave);
            b = m != null && Config.of(AxelisCore.MODID).bool("rend_" + clave, m.fabrica, m.ayuda) && yaLoHace(clave) == null;
            PRENDIDAS.put(clave, b);
        }
        return b;
    }

    /** (Pruebas) Memoria en uso de verdad, en KB, después de limpiar (0 en un juego normal: limpiar a mano lo traba un momento). */
    public static long usada() {
        if (System.getProperty("axcore.autotest", "").isEmpty()) {
            return 0;
        }
        for (int i = 0; i < 3; i++) {
            System.gc();
        }
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / 1024;
    }

    /** Lo que eligió el jugador en los ajustes (se guarda). */
    public static void poner(String clave, boolean v) {
        if (TODAS.containsKey(clave)) {
            Config.of(AxelisCore.MODID).set("rend_" + clave, v);
            PRENDIDAS.remove(clave);
        }
    }
}
