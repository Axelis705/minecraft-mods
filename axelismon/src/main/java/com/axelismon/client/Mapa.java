package com.axelismon.client;

import com.axelismon.Axelismon;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;

/** Dónde quedó el minimapa de Xaero, para poner el dinero justo debajo. */
final class Mapa {
    private Mapa() {
    }

    private static boolean listo;
    private static Object modulo;
    private static Method sesion;
    private static Method activa;
    private static Method x;
    private static Method y;
    private static Method alto;
    private static int queda;
    private static long cuando;

    /** El primer renglón libre debajo del mapa (con sus coordenadas), o 0 si no está arriba a la derecha. */
    static int debajo() {
        long t = net.minecraft.Util.getMillis();
        if (t - cuando > 250) {
            cuando = t;
            queda = medir();
        }
        return queda;
    }

    private static int medir() {
        if (!listo) {
            listo = true;
            if (FabricLoader.getInstance().isModLoaded("xaerominimap") || FabricLoader.getInstance().isModLoaded("xaerobetterpvp")) {
                try {
                    modulo = Class.forName("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null);
                    Class<?> s = Class.forName("xaero.hud.module.ModuleSession");
                    sesion = modulo.getClass().getMethod("getCurrentSession");
                    activa = s.getMethod("isActive");
                    x = s.getMethod("getEffectiveX", int.class, double.class);
                    y = s.getMethod("getEffectiveY", int.class, double.class);
                    alto = s.getMethod("getHeight", double.class);
                } catch (ReflectiveOperationException | LinkageError e) {
                    modulo = null;
                    Axelismon.LOG.warn("[Axelismon] No se encontró el minimapa: {}", e.toString());
                }
            }
        }
        if (modulo == null) {
            return 0;
        }
        try {
            Object s = sesion.invoke(modulo);
            if (s == null || !(boolean) activa.invoke(s)) {
                return 0;
            }
            var v = Minecraft.getInstance().getWindow();
            double k = v.getGuiScale();
            int px = (int) x.invoke(s, v.getGuiScaledWidth(), k);
            int py = (int) y.invoke(s, v.getGuiScaledHeight(), k);
            int h = (int) alto.invoke(s, k);
            return px < v.getGuiScaledWidth() / 2 || py > v.getGuiScaledHeight() / 3 ? 0 : py + h + 14;
        } catch (ReflectiveOperationException | RuntimeException e) {
            modulo = null;
            Axelismon.LOG.warn("[Axelismon] No se pudo medir el minimapa: {}", e.toString());
            return 0;
        }
    }
}
