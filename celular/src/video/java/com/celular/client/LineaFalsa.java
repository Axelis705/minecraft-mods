package com.celular.client;

import com.axeliscore.plat.Reloj;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.SourceDataLine;
import java.lang.reflect.Proxy;

/** Una salida de audio de mentira (la computadora que graba no tiene bocinas): la canción "avanza" con el reloj de la grabadora. */
public final class LineaFalsa {
    private long desde, antes, escritos;
    private boolean suena;

    public static SourceDataLine nueva(AudioFormat f) {
        LineaFalsa l = new LineaFalsa();
        return (SourceDataLine) Proxy.newProxyInstance(LineaFalsa.class.getClassLoader(), new Class<?>[]{SourceDataLine.class}, (o, m, a) -> l.hace(f, m.getName(), m.getReturnType(), a));
    }

    private synchronized long cuadro(float r) {
        return antes + (suena ? (long) ((Reloj.nanos() - desde) / 1e9 * r) : 0);
    }

    private Object hace(AudioFormat f, String m, Class<?> da, Object[] a) throws InterruptedException {
        float r = f.getSampleRate();
        int fb = f.getFrameSize();
        switch (m) {
            case "getLongFramePosition" -> {
                return Math.min(cuadro(r), escritos);
            }
            case "getFramePosition" -> {
                return (int) Math.min(cuadro(r), escritos);
            }
            case "write" -> {
                int n = (Integer) a[2];
                while (escritos - cuadro(r) > r * 0.25F) {
                    Thread.sleep(2);
                }
                synchronized (this) {
                    if (cuadro(r) > escritos) {
                        // se vació: sigue desde aquí
                        antes = escritos;
                        desde = Reloj.nanos();
                    }
                    escritos += n / fb;
                }
                return n;
            }
            case "start" -> {
                synchronized (this) {
                    if (!suena) {
                        desde = Reloj.nanos();
                        suena = true;
                    }
                }
            }
            case "stop" -> {
                synchronized (this) {
                    antes = Math.min(cuadro(r), escritos);
                    suena = false;
                }
            }
            case "flush" -> {
                synchronized (this) {
                    escritos = Math.min(escritos, cuadro(r));
                }
            }
            case "getFormat" -> {
                return f;
            }
            case "hashCode" -> {
                return System.identityHashCode(this);
            }
            case "equals" -> {
                return false;
            }
            default -> {
            }
        }
        return da == boolean.class ? (Object) (m.equals("isOpen") || m.equals("isRunning") && suena) : da == int.class ? (Object) (m.equals("getBufferSize") || m.equals("available") ? (int) (r / 4) * fb : 0)
                : da == long.class ? (Object) 0L : da == float.class ? (Object) 0F : null;
    }
}
