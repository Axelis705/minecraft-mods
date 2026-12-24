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

    private static Method nombre;
    private static boolean sinNombre;
    private static long miradoAt;
    private static boolean quema;

    /**
     * Paquetes que pintan de blanco puro todo lo que tiene luz propia (MakeUp): ahí el haz de la linterna sale como una bola blanca y el
     * neón pierde su color, así que se dibujan de otra forma.
     */
    public static boolean quema() {
        long now = System.currentTimeMillis();
        if (now - miradoAt < 2000) {
            return quema;
        }
        miradoAt = now;
        quema = false;
        if (enUso() && !sinNombre) {
            try {
                if (nombre == null) {
                    nombre = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName");
                }
                quema = String.valueOf(nombre.invoke(null)).toLowerCase(java.util.Locale.ROOT).contains("makeup");
            } catch (Throwable e) {
                sinNombre = true;                  // otra versión de Oculus/Iris: se queda como los demás
                com.celular.Celular.LOGGER.info("Shaders: no se pudo saber el nombre del paquete ({})", e.toString());
            }
        }
        return quema;
    }

    /** Se está dibujando el mundo visto desde el sol, para las sombras (ahí no van ni la luz de la linterna ni las letras). */
    public static boolean sombra() {
        return pregunta(true);
    }
}
