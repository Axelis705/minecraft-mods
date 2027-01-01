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

    private final CajaPayload p;
    private final List<IconoPremio> todos;
    private List<IconoPremio> premios;
    /** Si está viendo uno por uno los de un grupo. */
    private IconoPremio dentro;
    private int columnas = 2;
    private IconoPremio sobre;
    private long nace = Util.getMillis();
    private float corre;
    private float va;
    private int encima = -1;
    private int[] abrir = new int[4];
    private int[] cerrar = new int[4];

    PantallaCaja(CajaPayload p) {
        super(Component.literal(p.nombre()));
        this.p = p;
        this.todos = p.premios().stream().map(IconoPremio::leer).toList();
        // si la caja es de un solo grupo (la legendaria), se ve la lista de una vez
        this.premios = todos.size() == 1 && !todos.get(0).grupo().isEmpty() ? todos.get(0).grupo() : todos;
        this.columnas = premios.size() > 20 ? 3 : 2;
        Sonidos.tocar("abre", 1f, 0.5f);
    }

    private int filas() {
        return (premios.size() + columnas - 1) / columnas;
    }

    private void entrar(IconoPremio g) {
        Sonidos.tocar(g == null ? "cierra" : "abre", 1.2f, 0.4f);
        dentro = g;
        premios = g == null ? todos : g.grupo();
        // los Pokémon tienen nombres cortos: caben de a tres
        columnas = g != null && premios.size() > 20 ? 3 : 2;
        corre = 0;
        va = 0;
        nace = Util.getMillis() - 200;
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
        int w = Math.min(372, width - 20);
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
        g.drawString(font, Pincel.negra(dentro == null ? p.nombre() : dentro.nombre()), x + 34, y + 8, Pincel.alfa(color, a), false);
        g.drawString(font, Pincel.fina(dentro != null ? "Te toca uno de estos " + premios.size() : p.llaves() == 0 ? "Necesitas su llave" : p.llaves() == 1 ? "Tienes 1 llave" : "Tienes " + p.llaves() + " llaves"), x + 34, y + 23,
                Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);
        if (p.seguro() > 0 && dentro == null) {
            Component s = Pincel.fina(p.seguro() == 1 ? "¡La siguiente trae épico!" : "Épico seguro en " + p.seguro());
            g.drawString(font, s, x + w - 48 - font.width(s), y + 14, Pincel.alfa(0xFFB05CFF, a), false);
        }
        // el logo, girando como moneda, a un costado
        g.pose().pushPose();
        g.pose().translate(x + w - 26, y + 20, 0);
        float vuelta = Mth.cos((Util.getMillis() % 1000000L) / 1100f);
        float k2 = 0.62f * a;
        g.pose().scale(k2 * (Math.abs(vuelta) < 0.06f ? 0.06f : Math.abs(vuelta)), k2, 1);
        Logo.grande(g);
        g.pose().popPose();
        int ty = y + 38;
        int tope = Math.max(0, filas() * FILA - alto());
        corre = Mth.clamp(corre, 0, tope);
        va += (corre - va) * 0.35f;
        g.enableScissor(x + 1, ty, x + w - 1, ty + alto());
        int cw = (w - 24 - (columnas - 1) * 6) / columnas;
        sobre = null;
        for (int i = 0; i < premios.size(); i++) {
            IconoPremio q = premios.get(i);
            int px = x + 12 + i % columnas * (cw + 6);
            int py = ty + i / columnas * FILA - Math.round(va);
            float b = a * Mth.clamp((Util.getMillis() - nace - 60 - i * 22) / 160f, 0, 1);
            if (b <= 0 || py > ty + alto() || py + FILA < ty) {
                continue;
            }
            boolean si = my >= ty && my < ty + alto() && mx >= px && mx < px + cw && my >= py && my < py + FILA - 3;
            if (si) {
                sobre = q;
            }
            g.fill(px, py, px + cw, py + FILA - 3, Pincel.alfa(Pincel.BLANCO, (si ? 0.16f : 0.06f) * b));
            g.fill(px, py, px + 2, py + FILA - 3, Pincel.alfa(q.color(), b));
            for (int j = 0; j < 24; j++) {
                g.fill(px + 2 + j, py, px + 3 + j, py + FILA - 3, Pincel.alfa(q.color(), 0.18f * b * (1 - j / 24f)));
            }
            if (q.moneda()) {
                Logo.chica(g, px + 12 - Logo.CHICA / 2, py + (FILA - 3) / 2 - Logo.CHICA / 2);
            } else {
                g.renderItem(q.ahora().cosa(), px + 4, py + 1);
            }
            Component pc = Pincel.fina(q.porcentaje().isEmpty() ? "" : q.porcentaje() + "%");
            int wp = font.width(pc);
            g.drawString(font, pc, px + cw - 5 - wp, py + 6, Pincel.alfa(q.color(), b), false);
            // en la lista de los brillantes no hace falta repetirlo en cada uno: lo dice el título
            String n = dentro == null ? q.completo() : q.completo().replace(" brillante", "");
            if (font.width(Pincel.fina(n)) > cw - 34 - wp) {
                while (n.length() > 3 && font.width(Pincel.fina(n + "...")) > cw - 34 - wp) {
                    n = n.substring(0, n.length() - 1);
                }
                n = n.stripTrailing() + "...";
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
        boolean puede = p.llaves() > 0 && dentro == null;
        cerrar = new int[]{x + w - 12 - bw, by, bw, 17};
        abrir = puede ? new int[]{x + w - 18 - 2 * bw, by, bw, 17} : new int[4];
        boton(g, cerrar, dentro == null ? "Cerrar" : "Volver", 0, mx, my, puede ? 0xFF3A3F4A : color, a);
        if (puede) {
            boton(g, abrir, "Abrir", 1, mx, my, color, a);
        }
        if (encima >= 0 && encima != antes) {
            Sonidos.tocar("encima", 1f, 0.25f);
        }
        if (sobre != null) {
            explicar(g, sobre, mx, my);
        }
    }

    /** Para qué sirve el que está bajo el ratón, con la explicación que trae el propio objeto. */
    private void explicar(GuiGraphics g, IconoPremio q, int mx, int my) {
        List<net.minecraft.util.FormattedCharSequence> l = new java.util.ArrayList<>();
        if (!q.grupo().isEmpty()) {
            l.addAll(font.split(Pincel.fina("Te toca uno de " + q.grupo().size() + ", al azar. Haz clic para verlos."), 190));
        } else if (!q.cosa().isEmpty()) {
            List<Component> t = getTooltipFromItem(minecraft, q.cosa());
            for (int i = 1; i < t.size(); i++) {
                l.addAll(font.split(Pincel.fina(t.get(i).getString()), 190));
            }
        }
        Component n = Pincel.fina(q.completo());
        int w = l.stream().mapToInt(font::width).max().orElse(0);
        w = Math.max(w, font.width(n)) + 14;
        int h = 19 + l.size() * 11 + (l.isEmpty() ? 0 : 3);
        int x = mx + 12 + w > width ? Math.max(2, mx - 8 - w) : mx + 12;
        int y = Mth.clamp(my - 8, 2, Math.max(2, height - h - 2));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + w, y + h, 0xF00B0C12);
        Pincel.panel(g, x, y, w, h, 1);
        g.fill(x, y + 1, x + 2, y + h - 1, q.color());
        g.drawString(font, n, x + 8, y + 6, q.color(), false);
        for (int i = 0; i < l.size(); i++) {
            g.drawString(font, l.get(i), x + 8, y + 20 + i * 11, Pincel.alfa(Pincel.BLANCO, 0.85f), false);
        }
        g.pose().popPose();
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
            if (dentro != null) {
                entrar(null);
                return true;
            }
            Sonidos.tocar("cierra", 1f, 0.5f);
            onClose();
        } else if (sobre != null && !sobre.grupo().isEmpty()) {
            entrar(sobre);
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
        if (k == 256 && dentro != null) {
            entrar(null);
            return true;
        }
        if ((k == 257 || k == 335) && p.llaves() > 0 && dentro == null) {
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
