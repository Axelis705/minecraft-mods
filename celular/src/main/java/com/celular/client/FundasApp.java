package com.celular.client;

import com.celular.Fundas;
import com.celular.PhoneItem;
import com.celular.net.AppNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Fundas: elegir una de Navidad, un diseño, o hacer la tuya (dibujo y dos colores). Al tocarla se le pone al celular y todos la ven. */
final class FundasApp extends App {
    static final int[] COLORES = {0xFFF7F5F2, 0xFF2A2829, 0xFFD8343F, 0xFFFF9DB8, 0xFFF59A4C, 0xFFF6CF5B, 0xFF4FA46B, 0xFF7FC4EE, 0xFF3565C8, 0xFF8F6BD6};
    private static final String[] TABS = {"xmas", "designs", "custom"};

    /** Lo último que se eligió aquí (mientras el servidor lo confirma, o si no hay celular en el inventario). */
    private static int elegida = -1, base = Fundas.COLOR_BASE, dibujo = Fundas.COLOR_DIBUJO;
    private static long elegidaAt;

    private int tab;
    private long cambio;
    private final Scroll scroll = new Scroll();

    FundasApp(PhoneScreen s) {
        super(s, D.APP_FUNDAS, "cases");
    }

    // ------------------------------------------------------------------ la funda de ahora

    private static ItemStack celular() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return null;
        }
        if (mc.player.getMainHandItem().getItem() instanceof PhoneItem) {
            return mc.player.getMainHandItem();
        }
        if (mc.player.getOffhandItem().getItem() instanceof PhoneItem) {
            return mc.player.getOffhandItem();
        }
        if (!com.celular.Bolsillo.mio.isEmpty()) {
            return com.celular.Bolsillo.mio;
        }
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getItem(i);
            if (st.getItem() instanceof PhoneItem) {
                return st;
            }
        }
        return null;
    }

    /** {funda, color de la funda, color del dibujo} del celular que traigo. */
    static int[] actual() {
        ItemStack st = celular();
        if (st == null || elegida >= 0 && System.currentTimeMillis() - elegidaAt < 1500) {
            return new int[]{Math.max(0, elegida), base, dibujo};
        }
        int[] c = Fundas.colores(st);
        return new int[]{Fundas.get(st), c[0], c[1]};
    }

    static void poner(int funda, int b, int d) {
        elegida = funda;
        base = b;
        dibujo = d;
        elegidaAt = System.currentTimeMillis();
        Net.toServer(new AppNet.Req(AppNet.Req.FUNDA, null, funda, b + "," + d));
    }

    // ------------------------------------------------------------------ dibujos

    static ResourceLocation tex(int f) {
        return Ids.mod("textures/gui/fundas/" + Fundas.CLAVES[f] + ".png");
    }

    static int borde(int f, int b) {
        return Fundas.propia(f) ? b : Fundas.BORDE[f];
    }

    /** La espalda del celular con su funda (0 = sin funda), de ancho w; el alto es casi el doble. */
    static void espalda(G g, int f, int b, int d, int carcasa, float x, float y, float w, boolean sombra) {
        float h = w * 584 / 304, r = w * 0.17F;
        int[] c = PhoneScreen.CASE[carcasa];
        if (sombra) {
            D.shadow(g, x + w * 0.02F, y + w * 0.06F, x + w * 1.0F, y + h + w * 0.05F, r, w * 0.12F, 0x60302018);
        }
        if (f == 0) {
            D.rr(g, x, y, x + w, y + h, r, c[1]);
            D.rr(g, x + w * 0.015F, y + w * 0.015F, x + w * 0.985F, y + h - w * 0.015F, r * 0.95F, c[0]);
        } else if (Fundas.propia(f)) {
            D.rr(g, x, y, x + w, y + h, r, b);
            if (f != Fundas.PROPIAS) {
                Nitido.imagen(g, tex(f), 0, 0, 304, 584, x, y, w, h, r, d);
            }
        } else {
            Nitido.imagen(g, tex(f), 0, 0, 304, 584, x, y, w, h, r, 0xFFFFFFFF);
        }
        D.rrLine(g, x, y, x + w, y + h, r, w * 0.012F, 0x40FFFFFF);
        // la cámara asomada
        float cx = x + w * 0.09F, cy = y + w * 0.09F, k = w * 0.37F;
        D.rr(g, cx - w * 0.015F, cy - w * 0.015F, cx + k + w * 0.015F, cy + k + w * 0.015F, k * 0.32F, 0x38000000);
        D.rr(g, cx, cy, cx + k, cy + k, k * 0.3F, c[1]);
        D.rr(g, cx + w * 0.01F, cy + w * 0.01F, cx + k - w * 0.01F, cy + k - w * 0.01F, k * 0.28F, D.mix(c[0], 0xFF000000, 0.12F));
        float[][] l = {{0.29F, 0.29F}, {0.29F, 0.71F}, {0.71F, 0.5F}};
        for (float[] q : l) {
            float lx = cx + k * q[0], ly = cy + k * q[1], lr = k * 0.185F;
            D.circle(g, lx, ly, lr, 0xFF54525A);
            D.circle(g, lx, ly, lr * 0.86F, 0xFF121217);
            D.circle(g, lx, ly, lr * 0.45F, 0xFF26304A);
            D.circle(g, lx - lr * 0.22F, ly - lr * 0.25F, lr * 0.17F, 0xC0C8DCFF);
        }
        D.circle(g, cx + k * 0.74F, cy + k * 0.19F, k * 0.065F, 0xFFFFF3CF);
    }

    /** El frente en chiquito: el aro de la funda y el fondo de pantalla. */
    private void frente(G g, int f, int b, float x, float y, float w) {
        float h = w * 584 / 304, r = w * 0.17F, m = w * 0.05F;
        D.shadow(g, x, y + w * 0.05F, x + w, y + h + w * 0.05F, r, w * 0.12F, 0x50302018);
        D.rr(g, x, y, x + w, y + h, r, f == 0 ? PhoneScreen.CASE[s.color][1] : borde(f, b));
        D.rr(g, x + m, y + m, x + w - m, y + h - m, r - m * 0.6F, 0xFF0A0A0A);
        int wi = Prefs.wallpaper < 0 ? D.WALL_CALIDO : Prefs.wallpaper % D.WALL_COUNT;
        D.wallMini(g, wi, x + m * 1.7F, y + m * 1.7F, w - m * 3.4F, h - m * 3.4F, r - m * 1.4F);
        D.rr(g, x + w * 0.37F, y + m * 2.4F, x + w * 0.63F, y + m * 3.8F, m, 0xFF0A0A0A);
        java.time.LocalDateTime t = java.time.LocalDateTime.now();
        D.fit(g, font(), String.format(java.util.Locale.ROOT, "%d:%02d", t.getHour(), t.getMinute()), x + w / 2, y + h * 0.17F, w / 42F, 0.3F, (int) w, 0xFFFFFFFF,
                true, true);
    }

    // ------------------------------------------------------------------ pantalla

    @Override
    void enter() {
        int f = actual()[0];
        tab = Fundas.propia(f) ? 2 : f > Fundas.NAVIDAD ? 1 : 0;
        scroll.reset();
    }

    private void usar(int f, int b, int d) {
        poner(f, b, d);
        s.medidas();
        cambio = System.currentTimeMillis();
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        Font f = font();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, s.bg());
        int top = header(g, "celular.app.cases", false, mx, my);
        int[] a = actual();
        int x0 = s.dx0 + 7, x1 = s.dx1 - 7, w = x1 - x0;
        if (a[0] != 0) {
            String q = Component.translatable("celular.cases.remove").getString();
            int qw = Math.round(f.width(q) * 0.7F) + 10;
            boolean h = s.in(mx, my, x1 - qw, s.cy0 + 3, x1, s.cy0 + 15);
            D.rr(g, x1 - qw, s.cy0 + 3, x1, s.cy0 + 15, 6, h ? D.mix(s.card(), s.fg(), 0.12F) : s.card());
            D.fit(g, f, q, x1 - qw / 2F, s.cy0 + 6.3F, 0.7F, 0.5F, qw - 6, s.fg(), false, true);
            hit(x1 - qw, s.cy0 + 2, x1, s.cy0 + 16, () -> usar(0, a[1], a[2]));
        }
        // vista previa: el frente atrás y la espalda adelante
        int ph = Math.max(72, Math.min(112, Math.round((s.cy1 - top) * 0.36F)));
        int tono = a[0] == 0 ? PhoneScreen.CASE[s.color][0] : borde(a[0], a[1]);
        D.rr(g, x0, top + 1, x1, top + 1 + ph, 12, D.mix(s.card(), tono, Prefs.dark ? 0.22F : 0.16F));
        float pw = (ph - 14) * 304F / 584F, cx = (x0 + x1) / 2F, py = top + 1 + (ph - pw * 584 / 304) / 2F;
        float t = Math.min(1, (System.currentTimeMillis() - cambio) / 320F), k = cambio == 0 ? 1 : 0.86F + 0.14F * D.easeBack(t);
        frente(g, a[0], a[1], cx + pw * 0.10F, py + 2, pw * 0.93F);
        g.push();
        g.translate(cx - pw * 0.42F, py + pw * 292 / 304, 0);
        g.scale(k, k, 1);
        espalda(g, a[0], a[1], a[2], s.color, -pw / 2, -pw * 292 / 304, pw, true);
        g.pop();
        int y = top + ph + 5;
        D.fit(g, f, Component.translatable("celular.cases." + (a[0] == 0 ? "none" : Fundas.CLAVES[a[0]])).withStyle(ChatFormatting.BOLD).getString(), cx, y, 0.85F, 0.6F, w,
                s.fg(), false, true);
        y += 11;
        // pestañas
        D.rr(g, x0, y, x1, y + 14, 7, D.mix(s.bg(), s.fg(), 0.08F));
        float tw = w / 3F, tx = x0 + Anim.ease("fundas:tab", tab, 14F) * tw;
        D.shadow(g, tx + 1.5F, y + 2, tx + tw - 1.5F, y + 13.5F, 5.5F, 1.5F, 0x28000000);
        D.rr(g, tx + 1.5F, y + 1.5F, tx + tw - 1.5F, y + 12.5F, 5.5F, Prefs.dark ? 0xFF4A4540 : 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) {
            int q = i;
            D.fit(g, f, Component.translatable("celular.cases.tab_" + TABS[i]).getString(), x0 + tw * (i + 0.5F), y + 4.2F, 0.7F, 0.45F, (int) tw - 5,
                    i == tab ? s.fg() : s.sub(), false, true);
            hit(Math.round(x0 + tw * i), y, Math.round(x0 + tw * (i + 1)), y + 14, () -> {
                tab = q;
                scroll.reset();
            });
        }
        y += 18;
        g.scissor(s.dx0, y, s.dx1, s.cy1);
        int alto = tab == 2 ? propias(g, a, x0, w, y, mx, my) : disenos(g, a, x0, w, y, mx, my);
        g.noScissor();
        scroll.update(alto + 6, s.cy1 - y);
    }

    /** Cuadrícula de fundas ya hechas; devuelve cuánto mide. */
    private int disenos(G g, int[] a, int x0, int w, int top, int mx, int my) {
        int n = 6, ini = tab == 0 ? 1 : Fundas.NAVIDAD + 1, cols = 4, gap = 7;
        float cw = (w - 4 - gap * (cols - 1)) / (float) cols, ch = cw * 584 / 304;
        for (int i = 0; i < n; i++) {
            int f = ini + i;
            float x = x0 + 2 + (i % cols) * (cw + gap), y = top + 3 + (i / cols) * (ch + 8) - scroll.off();
            boolean on = a[0] == f, h = s.in(mx, my, x, Math.max(top, y), x + cw, y + ch);
            espalda(g, f, 0, 0, s.color, x, y - (h ? 1 : 0), cw, true);
            if (on) {
                marca(g, x, y, cw, ch, cw * 0.17F);
            }
            hitIn((int) x, (int) y, (int) (x + cw), (int) (y + ch), top, s.cy1, () -> usar(f, a[1], a[2]));
        }
        return Math.round(6 + ((n + cols - 1) / cols) * (ch + 8));
    }

    private void marca(G g, float x, float y, float w, float h, float r) {
        D.rrLine(g, x - 2, y - 2, x + w + 2, y + h + 2, r + 2, 1.1F, s.accent());
        D.circle(g, x + w, y + h, 4.4F, s.bg());
        D.circle(g, x + w, y + h, 3.7F, s.accent());
        D.icon(g, D.CHECK, Math.round(x + w) - 2, Math.round(y + h) - 2, 5, 0xFFFFFFFF);
    }

    /** Hacer la mía: el dibujo, el color de la funda y el del dibujo. */
    private int propias(G g, int[] a, int x0, int w, int top, int mx, int my) {
        int f = Fundas.propia(a[0]) ? a[0] : 0, cols = 4, gap = 6, y = top + 2 - scroll.off(), y0 = y;
        int n = Fundas.CLAVES.length - Fundas.PROPIAS;
        float cw = (w - 4 - gap * (cols - 1)) / (float) cols;
        for (int i = 0; i < n; i++) {
            int q = Fundas.PROPIAS + i;
            float x = x0 + 2 + (i % cols) * (cw + gap), yy = y + (i / cols) * (cw + gap);
            D.rr(g, x, yy, x + cw, yy + cw, 6, a[1]);
            if (i > 0) {
                Nitido.imagen(g, tex(q), 0, 0, 190, 190, x, yy, cw, cw, 6, a[2]);
            }
            D.rrLine(g, x, yy, x + cw, yy + cw, 6, 0.3F, 0x22000000);
            if (f == q) {
                marca(g, x, yy, cw, cw, 6);
            }
            hitIn((int) x, (int) yy, (int) (x + cw), (int) (yy + cw), top, s.cy1, () -> usar(q, a[1], a[2]));
        }
        y += Math.round((n + cols - 1) / cols * (cw + gap)) + 2;
        int act = f == 0 ? Fundas.PROPIAS + 1 : f;
        y = paleta(g, "celular.cases.color_case", a[1], x0, w, y, top, c -> usar(act, c, a[2]));
        y = paleta(g, "celular.cases.color_print", a[2], x0, w, y, top, c -> usar(act, a[1], c));
        // sorpresa: combinación al azar
        boolean h = s.in(mx, my, x0, Math.max(top, y), x0 + w, y + 15);
        D.rr(g, x0, y, x0 + w, y + 15, 7.5F, h ? D.mix(s.card(), s.accent(), 0.12F) : s.card());
        Component t = Component.translatable("celular.cases.surprise");
        int tw = Math.round(font().width(t) * 0.8F);
        D.icon(g, D.WAND, x0 + (w - tw) / 2 - 6, y + 3, 9, s.accent());
        D.fit(g, font(), t.getString(), x0 + w / 2F + 6, y + 4.3F, 0.8F, 0.5F, w - 24, s.fg(), false, true);
        hitIn(x0, y, x0 + w, y + 15, top, s.cy1, () -> {
            java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
            int i = r.nextInt(COLORES.length), j = (i + 1 + r.nextInt(COLORES.length - 1)) % COLORES.length;
            usar(Fundas.PROPIAS + 1 + r.nextInt(n - 1), COLORES[i], COLORES[j]);
        });
        return y + 20 - y0;
    }

    private int paleta(G g, String titulo, int sel, int x0, int w, int y, int top, java.util.function.IntConsumer tocar) {
        small(g, Component.translatable(titulo).getString(), x0 + 1, y, s.sub(), 0.7F);
        y += 9;
        int n = COLORES.length;
        float paso = w / (float) n, r = Math.min(5.2F, paso / 2 - 0.9F), cy = y + 6;
        for (int i = 0; i < n; i++) {
            int c = COLORES[i];
            float cx = x0 + paso * (i + 0.5F);
            if (c == sel) {
                D.circle(g, cx, cy, r + 1.3F, s.accent());
                D.circle(g, cx, cy, r + 0.5F, s.bg());
            }
            D.circle(g, cx, cy, r, D.mix(c, 0xFF000000, 0.14F));
            D.circle(g, cx, cy, r - 0.35F, c);
            hitIn((int) (cx - paso / 2), y - 1, (int) (cx + paso / 2), y + 13, top, s.cy1, () -> tocar.accept(c));
        }
        return y + 17;
    }

    @Override
    boolean click(double x, double y, int b) {
        clickHits(x, y);
        return true;
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        scroll.drag(dy);
        return true;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        scroll.wheel(d);
        return true;
    }

    /** Para la prueba automática. */
    void prueba(int t) {
        tab = t;
        scroll.reset();
    }
}
