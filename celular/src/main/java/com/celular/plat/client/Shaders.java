package com.celular.plat.client;

import java.lang.reflect.Method;

/**
 * ¿Hay un paquete de shaders puesto? Se le pregunta a Oculus/Iris por su puerta pública (IrisApi v0) sin necesitarlo para compilar: si no
 * está instalado, todo responde que no.
 */
public final class Shaders {
    private static boolean buscado;
    private static Object api;
    private static Method enUso, sombra;

    private Shaders() {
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
                    com.celular.Celular.LOGGER.info("Shaders: se encontró {}", n);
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

    /** Hay shaders encendidos ahora. */
    public static boolean enUso() {
        return pregunta(false);
    }

    /** Se está dibujando el mundo visto desde el sol, para las sombras (ahí no van ni la luz de la linterna ni las letras). */
    public static boolean sombra() {
        return pregunta(true);
    }
}
