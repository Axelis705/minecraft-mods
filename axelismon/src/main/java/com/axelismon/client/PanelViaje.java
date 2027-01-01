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

/** La lista de paradas a la derecha del mapa, cuando se abre desde una: a dónde ir, cuánto cuesta y el permiso para volar en los propios. */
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

    PanelViaje(int aqui) {
        this.aqui = aqui;
    }

    private static String dinero(long n) {
        SaldoPayload s = AxelismonClient.saldo();
        return s == null ? Config.formatear(n) : Config.formatear(n, s.nombre(), s.simbolo(), s.formato(), s.miles());
    }

    private static boolean alcanza(long n) {
        return AxelismonClient.saldo() == null || AxelismonClient.saldo().saldo() >= n;
    }

    boolean puede(int z) {
        return z != aqui && VueloCliente.tiene(z) && !MapaCliente.FALTA.containsKey("z" + z);
    }

    void dibujar(GuiGraphics g, Font f, int w, int h, int mx, int my) {
        var d = VueloCliente.dato;
        if (d == null) {
            return;
        }
        ancho = 168;
        int alto = 24 + 9 * FILA + 4 + 22 + 30;
        x = w - ancho - 8;
        y = Math.max(8, (h - alto) / 2);
        Pincel.panel(g, x, y, ancho, alto, 1);
        g.fill(x + 2, y + 2, x + ancho - 2, y + alto - 2, 0x66080910);
        g.drawString(f, Pincel.negra("Viaje rápido"), x + 10, y + 7, 0xFFF2C14E, false);
        int fy = y + 24;
        for (int i = 1; i <= 9; i++) {
            boolean tiene = VueloCliente.tiene(i);
            boolean si = puede(i);
            boolean encima = mx >= x + 4 && mx < x + ancho - 4 && my >= fy && my < fy + FILA;
            if (i == elegida) {
                g.fill(x + 4, fy, x + ancho - 4, fy + FILA - 1, 0x99000000 | CajaCliente.ZONAS[i]);
            } else if (encima && si) {
                g.fill(x + 4, fy, x + ancho - 4, fy + FILA - 1, 0x33FFFFFF);
            }
            g.fill(x + 8, fy + 4, x + 14, fy + 10, (tiene ? 0xFF000000 : 0x55000000) | CajaCliente.ZONAS[i]);
            boolean conocida = tiene || MapaCliente.DESCUBIERTAS.contains(i);
            g.drawString(f, Pincel.fina(conocida ? MapaIsla.NOMBRE[i] : "???"), x + 20, fy + 3, Pincel.alfa(Pincel.BLANCO, si ? 1 : 0.45f), false);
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

    boolean encima(double mx, double my) {
        return mx >= x && mx < x + ancho && my >= y && my < y + 24 + 9 * FILA + 56;
    }

    void elegir(int z) {
        if (puede(z)) {
            elegida = z;
            seguro = false;
            Sonidos.tocar("clic", 1.1f, 0.5f);
        } else {
            Sonidos.tocar("aviso_no", 1f, 0.35f);
        }
    }

    /** Devuelve true si ya se va (hay que cerrar la pantalla). */
    boolean clic(double mx, double my) {
        var d = VueloCliente.dato;
        int fila = (int) Math.floor((my - y - 24) / FILA) + 1;
        if (mx >= x + 4 && mx < x + ancho - 4 && fila >= 1 && fila <= 9 && my >= y + 24) {
            elegir(fila);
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

    static Paradas.Parada parada(int z) {
        return Paradas.de(z);
    }
}
