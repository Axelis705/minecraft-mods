package com.axeliscore.rendimiento.client;

import com.axeliscore.AxelisCore;

import java.lang.reflect.Method;

/**
 * ¿Hay un paquete de shaders de otro mod (Oculus/Iris) puesto? Se le pregunta por su puerta pública (IrisApi v0), sin necesitarlo para
 * compilar: si no está instalado, todo responde que no.
 */
public final class ShadersAjenos {
    private static boolean buscado;
    private static Object api;
    private static Method enUso, sombra;

    private ShadersAjenos() {
    }

    private static boolean pregunta(boolean deSombra) {
        if (!buscado) {
            buscado = true;
            for (String n : new String[]{"net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi"}) {
                try {
                    Class<?> c = Class.forName(n);
                    Object a = c.getMethod("getInstance").invoke(null);
                    enUso = c.getMethod("isShaderPackInUse");
                    sombra = c.getMethod("isRenderingShadowPass");
                    api = a;
                    AxelisCore.LOGGER.info("Shaders de otro mod: se encontró {}", n);
                    break;
                } catch (Throwable e) {
                    // no está instalado (o es otro nombre)
                }
            }
        }
        if (api == null) {
            return false;
        }
        try {
            return (Boolean) (deSombra ? sombra : enUso).invoke(api);
        } catch (Throwable e) {
            api = null;
            return false;
        }
    }

    /** Hay shaders de otro mod encendidos ahora. */
    public static boolean enUso() {
        return pregunta(false);
    }

    /** Se está dibujando el mundo visto desde el sol, para las sombras. */
    public static boolean sombra() {
        return pregunta(true);
    }
}
