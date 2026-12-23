package com.celular.dibujo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Un pedazo de dibujo: una línea por varios puntos, un relleno, borrar todo o deshacer. El lienzo mide {@link #W} × {@link #H}. Un trazo
 * largo se manda en pedazos: el primero lleva {@code empieza}, y deshacer quita hasta el último que empezó.
 */
public final class Trazo {
    public static final int W = 480, H = 300;
    public static final int LINEA = 0, RELLENO = 1, BORRAR = 2, DESHACER = 3;
    public static final int COLORES = 16, GRUESOS = 4, MAX_PUNTOS = 200;

    public final int tipo, color, grueso;
    public final boolean empieza;
    /** x, y, x, y... */
    public final short[] p;

    public Trazo(int tipo, int color, int grueso, boolean empieza, short[] p) {
        this.tipo = tipo;
        this.color = color;
        this.grueso = grueso;
        this.empieza = empieza;
        this.p = p;
    }

    public static byte[] escribir(List<Trazo> l) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(b);
            for (Trazo t : l) {
                o.writeByte(t.tipo | (t.empieza ? 16 : 0));
                o.writeByte(t.color << 3 | t.grueso);
                o.writeByte(t.p.length / 2);
                for (short v : t.p) {
                    o.writeShort(v);
                }
            }
            return b.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Lee y revisa (lo que venga mal, se ignora desde ahí). */
    public static List<Trazo> leer(byte[] d) {
        List<Trazo> l = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(d))) {
            while (in.available() >= 3) {
                int a = in.readByte(), c = in.readByte() & 255, n = in.readByte() & 255;
                int tipo = a & 15, color = c >> 3, g = c & 7;
                if (tipo > DESHACER || color >= COLORES || g >= GRUESOS || n > MAX_PUNTOS) {
                    break;
                }
                short[] p = new short[n * 2];
                for (int i = 0; i < p.length; i++) {
                    int v = in.readShort();
                    p[i] = (short) Math.max(-20, Math.min((i % 2 == 0 ? W : H) + 20, v));
                }
                if ((tipo == LINEA || tipo == RELLENO) && n == 0) {
                    break;
                }
                l.add(new Trazo(tipo, color, g, (a & 16) != 0, p));
            }
        } catch (IOException ignored) {
        }
        return l;
    }

    /** Agrega un trazo a la historia del dibujo (deshacer quita el último entero; borrar la vacía). */
    public static void aplicar(List<Trazo> historia, Trazo t) {
        switch (t.tipo) {
            case BORRAR -> historia.clear();
            case DESHACER -> {
                while (!historia.isEmpty()) {
                    if (historia.remove(historia.size() - 1).empieza) {
                        break;
                    }
                }
            }
            default -> historia.add(t);
        }
    }
}
