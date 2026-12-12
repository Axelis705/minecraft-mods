package com.diadeplaya;

import com.diadeplaya.bloque.Figura;

import java.util.ArrayList;
import java.util.List;

/**
 * Los dibujos de la libreta (lo que se puede hacer con la cubeta de arena). Cada uno son unas pocas líneas sencillas (de 0 a 1, x hacia la
 * derecha y y hacia abajo) que se repasan con el mouse; al terminar sale esa pieza de arena.
 */
public enum Boceto {
    TORRE(null), MURALLA(null), PORTON(null), ESTRELLA(Figura.Forma.ESTRELLA), CONCHA(Figura.Forma.CONCHA), TORTUGA(Figura.Forma.TORTUGA),
    PEZ(Figura.Forma.PEZ), CORAZON(Figura.Forma.CORAZON), BANDERITA(null);

    /** La figura de arena que sale (null para las piezas del castillo y la banderita). */
    public final Figura.Forma forma;
    private List<float[]> trazos;

    Boceto(Figura.Forma forma) {
        this.forma = forma;
    }

    public static Boceto de(int i) {
        Boceto[] v = values();
        return i >= 0 && i < v.length ? v[i] : null;
    }

    /** Las líneas del dibujo: cada arreglo es una línea quebrada (x0, y0, x1, y1, ...). */
    public synchronized List<float[]> trazos() {
        if (trazos == null) {
            trazos = crear(this);
        }
        return trazos;
    }

    /** Los puntos a repasar, uno cada {@code paso} (en la escala de 0 a 1). */
    public List<float[]> puntos(float paso) {
        List<float[]> out = new ArrayList<>();
        for (float[] t : trazos()) {
            for (int k = 0; k + 3 < t.length; k += 2) {
                float x0 = t[k], y0 = t[k + 1], x1 = t[k + 2], y1 = t[k + 3];
                float largo = (float) Math.hypot(x1 - x0, y1 - y0);
                int n = Math.max(1, (int) Math.ceil(largo / paso));
                for (int i = 0; i < n; i++) {
                    float f = i / (float) n;
                    out.add(new float[]{x0 + (x1 - x0) * f, y0 + (y1 - y0) * f});
                }
            }
            out.add(new float[]{t[t.length - 2], t[t.length - 1]});
        }
        return out;
    }

    private static float[] linea(float... p) {
        return p;
    }

    /** Un óvalo (o un arco, de {@code a0} a {@code a1} en radianes; 0 = derecha, hacia abajo es positivo). */
    private static float[] ovalo(float cx, float cy, float rx, float ry, double a0, double a1, int n) {
        float[] p = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double a = a0 + (a1 - a0) * i / n;
            p[i * 2] = (float) (cx + Math.cos(a) * rx);
            p[i * 2 + 1] = (float) (cy + Math.sin(a) * ry);
        }
        return p;
    }

    private static List<float[]> crear(Boceto b) {
        List<float[]> l = new ArrayList<>();
        double pi = Math.PI;
        switch (b) {
            // una torre con dos almenas
            case TORRE -> l.add(linea(0.32F, 0.92F, 0.68F, 0.92F, 0.68F, 0.2F, 0.58F, 0.2F, 0.58F, 0.3F, 0.42F, 0.3F, 0.42F, 0.2F, 0.32F, 0.2F,
                    0.32F, 0.92F));
            // una muralla bajita con tres almenas
            case MURALLA -> l.add(linea(0.08F, 0.78F, 0.92F, 0.78F, 0.92F, 0.4F, 0.78F, 0.4F, 0.78F, 0.5F, 0.64F, 0.5F, 0.64F, 0.4F, 0.36F, 0.4F,
                    0.36F, 0.5F, 0.22F, 0.5F, 0.22F, 0.4F, 0.08F, 0.4F, 0.08F, 0.78F));
            // el portón: una muralla con su arco
            case PORTON -> {
                l.add(linea(0.38F, 0.86F, 0.12F, 0.86F, 0.12F, 0.28F, 0.88F, 0.28F, 0.88F, 0.86F, 0.62F, 0.86F, 0.62F, 0.62F));
                l.add(ovalo(0.5F, 0.62F, 0.12F, 0.14F, 0, -pi, 10));
                l.add(linea(0.38F, 0.62F, 0.38F, 0.86F));
            }
            case ESTRELLA -> {
                float[] p = new float[22];
                for (int i = 0; i <= 10; i++) {
                    double a = -pi / 2 + i * pi / 5;
                    double r = i % 2 == 0 ? 0.42 : 0.18;
                    p[i * 2] = (float) (0.5 + Math.cos(a) * r);
                    p[i * 2 + 1] = (float) (0.54 + Math.sin(a) * r);
                }
                l.add(p);
            }
            // la concha: el abanico y dos rayitas
            case CONCHA -> {
                l.add(ovalo(0.5F, 0.6F, 0.36F, 0.38F, -pi, 0, 14));
                l.add(linea(0.86F, 0.6F, 0.6F, 0.84F, 0.4F, 0.84F, 0.14F, 0.6F));
                l.add(linea(0.44F, 0.8F, 0.34F, 0.3F));
                l.add(linea(0.56F, 0.8F, 0.66F, 0.3F));
            }
            // la tortuga: el caparazón y la cabeza
            case TORTUGA -> {
                l.add(ovalo(0.5F, 0.58F, 0.3F, 0.26F, 0, 2 * pi, 18));
                l.add(ovalo(0.5F, 0.22F, 0.09F, 0.09F, 0, 2 * pi, 10));
            }
            // el pez: el cuerpo y la cola
            case PEZ -> {
                l.add(ovalo(0.42F, 0.5F, 0.28F, 0.2F, 0, 2 * pi, 18));
                l.add(linea(0.7F, 0.5F, 0.9F, 0.32F, 0.9F, 0.68F, 0.7F, 0.5F));
            }
            case CORAZON -> {
                float[] p = new float[42];
                for (int i = 0; i <= 20; i++) {
                    double t = i / 20.0 * 2 * pi;
                    double x = 16 * Math.pow(Math.sin(t), 3);
                    double y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t));
                    p[i * 2] = (float) (0.5 + x / 16 * 0.4);
                    p[i * 2 + 1] = (float) (0.5 + y / 16 * 0.4);
                }
                l.add(p);
            }
            // la banderita: el palito y la tela
            case BANDERITA -> {
                l.add(linea(0.36F, 0.9F, 0.36F, 0.12F));
                l.add(linea(0.36F, 0.14F, 0.78F, 0.27F, 0.36F, 0.4F));
            }
        }
        return l;
    }
}
