package com.axeliscore.rendimiento.client;

import java.util.HashMap;
import java.util.Map;

/** En qué lugar tiene cada programa de la tarjeta de video sus variables: se le pregunta una sola vez (ver UniformesMixin). */
public final class Lugares {
    private static final Map<Integer, Map<String, Integer>> DE = new HashMap<>();
    /** (Pruebas) Cuántas veces se ahorró la pregunta, y para comparar. */
    public static long ahorradas;
    public static boolean apagado;

    private Lugares() {
    }

    public static int de(int programa, CharSequence nombre) {
        if (apagado) {
            return preguntar(programa, nombre);
        }
        Map<String, Integer> m = DE.computeIfAbsent(programa, k -> new HashMap<>());
        String s = nombre.toString();
        Integer n = m.get(s);
        if (n == null) {
            n = preguntar(programa, s);
            m.put(s, n);
        } else {
            ahorradas++;
        }
        return n;
    }

    public static void olvidar(int programa) {
        DE.remove(programa);
    }

    private static int preguntar(int programa, CharSequence nombre) {
        //#if MC < 26.1
        return org.lwjgl.opengl.GL20.glGetUniformLocation(programa, nombre);
        //#else
        //$$ return -1;
        //#endif
    }
}
