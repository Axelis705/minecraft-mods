package com.axeliscore.plat;

/**
 * El reloj de las cosas que se ven (títulos, destellos, rayos, poses, la cámara de cine...). En el juego normal es el reloj de la
 * computadora. Para grabar videos cuadro por cuadro, la grabadora lo puede <b>detener</b> y <b>avanzar</b> exactamente un cuadro
 * (1/60 de segundo) cada vez, así todo se ve a la velocidad de verdad aunque la computadora dibuje despacio.
 * <p>Solo sirve para medir cuánto tiempo pasó (restar dos lecturas); no es la hora del día.
 */
public final class Reloj {
    private static volatile boolean manual;
    private static volatile long falso;
    private static volatile long baseReal = System.nanoTime(), baseFalso = baseReal;

    private Reloj() {
    }

    /** Nanosegundos (para restar). */
    public static long nanos() {
        return manual ? falso : baseFalso + (System.nanoTime() - baseReal);
    }

    /** Milisegundos (para restar). */
    public static long ms() {
        return nanos() / 1_000_000L;
    }

    /** ¿Lo está manejando la grabadora? */
    public static boolean detenido() {
        return manual;
    }

    /** Lo detiene donde va (el tiempo ya no corre solo). */
    public static synchronized void detener() {
        if (!manual) {
            falso = nanos();
            manual = true;
        }
    }

    /** Lo adelanta (solo si está detenido). */
    public static synchronized void avanzar(long nanos) {
        if (manual) {
            falso += Math.max(0, nanos);
        }
    }

    /** Que siga desde esta lectura (para tomar el lugar de otro reloj sin saltos). */
    public static synchronized void continuarDesde(long nanos) {
        if (!manual) {
            baseFalso = nanos;
            baseReal = System.nanoTime();
        }
    }

    /** Vuelve a correr solo, desde donde se quedó (nunca va para atrás). */
    public static synchronized void soltar() {
        if (manual) {
            baseFalso = falso;
            baseReal = System.nanoTime();
            manual = false;
        }
    }
}
