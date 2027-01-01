package com.axelismon.client;

import com.axelismon.Config;
import com.axelismon.MapaIsla;
import com.axelismon.Paradas;
import com.axelismon.RespuestaPayload;
import com.axelismon.SaldoPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** La lista de paradas a la derecha del mapa, cuando se abre desde una: las de las ciudades y las de otros lugares, a dónde ir, cuánto cuesta y el permiso para volar en los propios. */
final class PanelViaje {
    final int aqui;
    /** La elegida (0 = ninguna). */
    int elegida;
    private boolean seguro;
    private int[] ir = new int[4];
    private int[] permiso = new int[4];
    private int x;
    private int y;
    private int ancho;
    private static final int FILA = 16;
    private static final int FILAS = 9;
    /** Dónde empiezan las filas: abajo del título y las dos pestañas. */
    private static final int ARRIBA = 42;
    /** 0 = ciudades (paradas 1 a 9), 1 = lugares (10 en adelante). */
    private int hoja;

    PanelViaje(int aqui) {
        this.aqui = aqui;
        // se abre en la hoja que tenga a dónde ir
        hoja = alguna(0) || !alguna(1) ? 0 : 1;
    }

    private static String dinero(long n) {
        SaldoPayload s = AxelismonClient.saldo();
        return s == null ? Config.formatear(n) : Config.formatear(n, s.nombre(), s.simbolo(), s.formato(), s.miles());
    }

    private static boolean alcanza(long n) {
        return AxelismonClient.saldo() == null || AxelismonClient.saldo().saldo() >= n;
    }

    boolean puede(int n) {
        Paradas.Parada q = Paradas.de(n);
        return q != null && n != aqui && VueloCliente.tiene(n) && !(q.zona > 0 && MapaCliente.FALTA.containsKey("z" + q.zona));
    }

    private boolean alguna(int h) {
        for (int i = 1; i <= FILAS; i++) {
            if (puede(h * FILAS + i)) {
                return true;
            }
        }
        return false;
    }

    private static int reclamadas(int h) {
        int n = 0;
        for (int i = 1; i <= FILAS; i++) {
            n += VueloCliente.tiene(h * FILAS + i) ? 1 : 0;
        }
        return n;
    }

    void dibujar(GuiGraphics g, Font f, int w, int h, int mx, int my) {
        var d = VueloCliente.dato;
        if (d == null) {
            return;
        }
        ancho = 180;
        int alto = alto();
        x = w - ancho - 8;
        y = Math.max(4, (h - alto) / 2);
        Pincel.panel(g, x, y, ancho, alto, 1);
        g.fill(x + 2, y + 2, x + ancho - 2, y + alto - 2, 0x66080910);
        g.drawString(f, Pincel.negra("Viaje rápido"), x + 10, y + 7, 0xFFF2C14E, false);
        for (int j = 0; j < 2; j++) {
            int[] r = pestana(j);
            boolean sobre = dentro(r, mx, my);
            g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], j == hoja ? 0x44F2C14E : sobre ? 0x33FFFFFF : 0x18FFFFFF);
            g.fill(r[0], r[1] + r[3] - 1, r[0] + r[2], r[1] + r[3], j == hoja ? 0xFFF2C14E : 0x33FFFFFF);
            Component c = Pincel.fina((j == 0 ? "Ciudades " : "Lugares ") + reclamadas(j) + "/" + FILAS);
            g.drawString(f, c, r[0] + (r[2] - f.width(c)) / 2, r[1] + 3, Pincel.alfa(Pincel.BLANCO, j == hoja ? 1 : 0.6f), false);
        }
        int fy = y + ARRIBA;
        for (int k = 1; k <= FILAS; k++) {
            int i = hoja * FILAS + k;
            Paradas.Parada q = Paradas.de(i);
            if (q == null) {
                continue;
            }
            int color = CajaCliente.ZONAS[q.color];
            boolean tiene = VueloCliente.tiene(i);
            boolean si = puede(i);
            boolean encima = mx >= x + 4 && mx < x + ancho - 4 && my >= fy && my < fy + FILA;
            if (i == elegida) {
                g.fill(x + 4, fy, x + ancho - 4, fy + FILA - 1, 0x99000000 | color);
            } else if (encima && si) {
                g.fill(x + 4, fy, x + ancho - 4, fy + FILA - 1, 0x33FFFFFF);
            }
            g.fill(x + 8, fy + 4, x + 14, fy + 10, (tiene ? 0xFF000000 : 0x55000000) | color);
            boolean conocida = tiene || MapaCliente.DESCUBIERTAS.contains(MapaIsla.zona(q.x, q.z));
            g.drawString(f, Pincel.fina(conocida ? q.nombre() : "???"), x + 20, fy + 3, Pincel.alfa(Pincel.BLANCO, si ? 1 : 0.45f), false);
            String s = i == aqui ? "Estás aquí" : !tiene ? "Sin reclamar" : si ? "" : "Cerrada";
            Component c = Pincel.fina(s);
            g.drawString(f, c, x + ancho - 8 - f.width(c), fy + 3, Pincel.alfa(i == aqui ? 0xFFF2C14E : Pincel.BLANCO, i == aqui ? 1 : 0.4f), false);
            fy += FILA;
        }
        fy += 4;
        boolean paga = alcanza(d.precio());
        ir = new int[]{x + 8, fy, ancho - 16, 17};
        boton(g, f, ir, elegida == 0 ? "Elige a dónde volar" : paga ? "Volar  ·  " + dinero(d.precio()) : "Te faltan monedas", elegida > 0 && paga, 0xFF7BD66A, mx, my);
        fy += 24;
        if (d.permiso() || !d.pidePermiso()) {
            permiso = new int[4];
            g.drawString(f, Pincel.fina("Puedes volar en tus Pokémon"), x + 10, fy + 4, 0xFF7BD66A, false);
        } else {
            permiso = new int[]{x + 8, fy, ancho - 16, 17};
            boolean p = alcanza(d.precioPermiso());
            boton(g, f, permiso, seguro ? "¿Comprarlo? Clic otra vez" : "Permiso de vuelo  ·  " + dinero(d.precioPermiso()), p, 0xFFF2C14E, mx, my);
        }
    }

    /** Lo que dice el ratón encima del botón del permiso. */
    String ayuda(double mx, double my) {
        return dentro(permiso, mx, my) ? "Con el permiso puedes montarte en tus Pokémon que vuelan y despegar" : null;
    }

    private static void boton(GuiGraphics g, Font f, int[] r, String t, boolean activo, int color, int mx, int my) {
        boolean si = activo && dentro(r, mx, my);
        Pincel.panel(g, r[0], r[1], r[2], r[3], activo ? 1 : 0.5f);
        if (activo) {
            g.fill(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + r[3] - 1, Pincel.alfa(color, si ? 0.95f : 0.4f));
        }
        Component c = Pincel.fina(t);
        g.drawString(f, c, r[0] + (r[2] - f.width(c)) / 2, r[1] + 4, si ? Pincel.TINTA : Pincel.alfa(Pincel.BLANCO, activo ? 1 : 0.5f), false);
    }

    private static boolean dentro(int[] r, double mx, double my) {
        return r[2] > 0 && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    private static int alto() {
        return ARRIBA + FILAS * FILA + 4 + 22 + 30;
    }

    private int[] pestana(int j) {
        return new int[]{x + 8 + j * (ancho - 14) / 2, y + 22, (ancho - 18) / 2, 14};
    }

    boolean encima(double mx, double my) {
        return mx >= x && mx < x + ancho && my >= y && my < y + alto();
    }

    void elegir(int z) {
        if (puede(z)) {
            elegida = z;
            hoja = (z - 1) / FILAS;
            seguro = false;
            Sonidos.tocar("clic", 1.1f, 0.5f);
        } else {
            Sonidos.tocar("aviso_no", 1f, 0.35f);
        }
    }

    /** Devuelve true si ya se va (hay que cerrar la pantalla). */
    boolean clic(double mx, double my) {
        var d = VueloCliente.dato;
        for (int j = 0; j < 2; j++) {
            if (dentro(pestana(j), mx, my) && hoja != j) {
                hoja = j;
                Sonidos.tocar("clic", 1.2f, 0.4f);
                return false;
            }
        }
        int fila = (int) Math.floor((my - y - ARRIBA) / FILA) + 1;
        if (mx >= x + 4 && mx < x + ancho - 4 && fila >= 1 && fila <= FILAS && my >= y + ARRIBA) {
            elegir(hoja * FILAS + fila);
        } else if (dentro(ir, mx, my) && elegida > 0 && alcanza(d.precio())) {
            VueloCliente.ir(elegida);
            return true;
        } else if (dentro(permiso, mx, my) && alcanza(d.precioPermiso())) {
            if (seguro) {
                ClientPlayNetworking.send(new RespuestaPayload("vuelo", "permiso"));
            }
            Sonidos.tocar("clic", 1f, 0.5f);
            seguro = !seguro;
        }
        return false;
    }
}
