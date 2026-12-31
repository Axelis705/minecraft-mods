package com.axelismon.client;

import com.axelismon.CajaPayload;
import com.axelismon.Cosas;
import com.axelismon.RespuestaPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Lo que puede salir de una caja, con su porcentaje a la vista, y el botón para abrirla si traes su llave. */
public final class PantallaCaja extends Screen {
    private static final int FILA = 22;
    private static final int COLUMNAS = 2;

    private final CajaPayload p;
    private final List<IconoPremio> premios;
    private final long nace = Util.getMillis();
    private float corre;
    private float va;
    private int encima = -1;
    private int[] abrir = new int[4];
    private int[] cerrar = new int[4];

    PantallaCaja(CajaPayload p) {
        super(Component.literal(p.nombre()));
        this.p = p;
        this.premios = p.premios().stream().map(IconoPremio::leer).toList();
        Sonidos.tocar("abre", 1f, 0.5f);
    }

    private int filas() {
        return (premios.size() + COLUMNAS - 1) / COLUMNAS;
    }

    private int alto() {
        return Math.min(filas() * FILA, height - 110);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fillGradient(0, 0, width, height, 0x5507070B, 0x8807070B);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        renderBackground(g, mx, my, dt);
        float a = Mth.clamp((Util.getMillis() - nace) / 220f, 0, 1);
        a = 1 - (1 - a) * (1 - a);
        int w = Math.min(340, width - 20);
        int h = alto() + 74;
        int x = (width - w) / 2;
        int y = (height - h) / 2 + Math.round((1 - a) * 14);
        int color = 0xFF000000 | p.color();
        Pincel.panel(g, x, y, w, h, a);
        for (int i = 0; i < 40; i++) {
            g.fill(x + 1, y + 1 + i, x + w - 1, y + 2 + i, Pincel.alfa(color, 0.16f * a * (1 - i / 40f)));
        }
        // encabezado: la llave, el nombre y cuántas tienes
        ItemStack k = new ItemStack(Cosas.LLAVE.get(p.tipo()));
        g.renderItem(k, x + 12, y + 10);
        g.drawString(font, Pincel.negra(p.nombre()), x + 34, y + 10, Pincel.alfa(color, a), false);
        g.drawString(font, Pincel.fina(p.llaves() == 0 ? "Necesitas su llave" : p.llaves() == 1 ? "Tienes 1 llave" : "Tienes " + p.llaves() + " llaves"), x + 34, y + 21,
                Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);
        if (p.seguro() > 0) {
            Component s = Pincel.fina(p.seguro() == 1 ? "¡La siguiente trae épico!" : "Épico seguro en " + p.seguro());
            g.drawString(font, s, x + w - 12 - font.width(s), y + 14, Pincel.alfa(0xFFB05CFF, a), false);
        }
        int ty = y + 38;
        int tope = Math.max(0, filas() * FILA - alto());
        corre = Mth.clamp(corre, 0, tope);
        va += (corre - va) * 0.35f;
        g.enableScissor(x + 1, ty, x + w - 1, ty + alto());
        int cw = (w - 24 - (COLUMNAS - 1) * 6) / COLUMNAS;
        for (int i = 0; i < premios.size(); i++) {
            IconoPremio q = premios.get(i);
            int px = x + 12 + i % COLUMNAS * (cw + 6);
            int py = ty + i / COLUMNAS * FILA - Math.round(va);
            float b = a * Mth.clamp((Util.getMillis() - nace - 60 - i * 22) / 160f, 0, 1);
            if (b <= 0 || py > ty + alto() || py + FILA < ty) {
                continue;
            }
            g.fill(px, py, px + cw, py + FILA - 3, Pincel.alfa(Pincel.BLANCO, 0.06f * b));
            g.fill(px, py, px + 2, py + FILA - 3, Pincel.alfa(q.color(), b));
            for (int j = 0; j < 24; j++) {
                g.fill(px + 2 + j, py, px + 3 + j, py + FILA - 3, Pincel.alfa(q.color(), 0.18f * b * (1 - j / 24f)));
            }
            if (q.moneda()) {
                Logo.chica(g, px + 12 - Logo.CHICA / 2, py + (FILA - 3) / 2 - Logo.CHICA / 2);
            } else {
                g.renderItem(q.cosa(), px + 4, py + 1);
            }
            Component pc = Pincel.fina(q.porcentaje() + "%");
            int wp = font.width(pc);
            g.drawString(font, pc, px + cw - 5 - wp, py + 6, Pincel.alfa(q.color(), b), false);
            String n = q.completo();
            while (n.length() > 4 && font.width(Pincel.fina(n)) > cw - 34 - wp) {
                n = n.substring(0, n.length() - 2).stripTrailing() + "…";
                if (font.width(Pincel.fina(n)) <= cw - 34 - wp) {
                    break;
                }
                n = n.substring(0, n.length() - 1);
            }
            g.drawString(font, Pincel.fina(n), px + 25, py + 6, Pincel.alfa(Pincel.BLANCO, b), false);
        }
        g.disableScissor();
        if (tope > 0) {
            int bh = Math.max(12, alto() * alto() / (filas() * FILA));
            int by = ty + Math.round((alto() - bh) * va / tope);
            g.fill(x + w - 6, by, x + w - 4, by + bh, Pincel.alfa(color, 0.8f * a));
        }
        int antes = encima;
        encima = -1;
        int by = y + h - 25;
        int bw = 86;
        boolean puede = p.llaves() > 0;
        cerrar = new int[]{x + w - 12 - bw, by, bw, 17};
        abrir = puede ? new int[]{x + w - 18 - 2 * bw, by, bw, 17} : new int[4];
        boton(g, cerrar, "Cerrar", 0, mx, my, puede ? 0xFF3A3F4A : color, a);
        if (puede) {
            boton(g, abrir, "Abrir", 1, mx, my, color, a);
        }
        if (encima >= 0 && encima != antes) {
            Sonidos.tocar("encima", 1f, 0.25f);
        }
    }

    private void boton(GuiGraphics g, int[] r, String t, int n, int mx, int my, int color, float a) {
        boolean si = dentro(r, mx, my);
        if (si) {
            encima = n;
        }
        Pincel.panel(g, r[0], r[1], r[2], r[3], a);
        if (si || n == 1) {
            g.fill(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + r[3] - 1, Pincel.alfa(color, (si ? 0.95f : 0.45f) * a));
        }
        Component c = Pincel.fina(t);
        boolean oscuro = si && (n == 1 || p.llaves() == 0);
        g.drawString(font, c, r[0] + (r[2] - font.width(c)) / 2, r[1] + 4, Pincel.alfa(oscuro ? Pincel.TINTA : Pincel.BLANCO, a), false);
    }

    private static boolean dentro(int[] r, double x, double y) {
        return r[2] > 0 && x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
    }

    private void abrirla() {
        Sonidos.tocar("jugar", 1f, 0.5f);
        onClose();
        ClientPlayNetworking.send(new RespuestaPayload("caja:" + p.pos().asLong(), "abrir"));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (dentro(abrir, mx, my)) {
            abrirla();
        } else if (dentro(cerrar, mx, my)) {
            Sonidos.tocar("cierra", 1f, 0.5f);
            onClose();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        corre -= (float) dy * FILA;
        return true;
    }

    @Override
    public boolean keyPressed(int k, int s, int m) {
        if ((k == 257 || k == 335) && p.llaves() > 0) {
            abrirla();
            return true;
        }
        return super.keyPressed(k, s, m);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
