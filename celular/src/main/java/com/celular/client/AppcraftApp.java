package com.celular.client;

import com.celular.plat.Ids;
import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Appcraft: la tienda de aplicaciones. Cada app tiene su ficha con foto, qué hace y cómo se usa; se baja o se quita con un toque. */
final class AppcraftApp extends App {
    private static final int AZUL = 0xFF0A7AFF;
    /** Color del recuadro de la app destacada, según su categoría. */
    private static final int[][] TONO = {{0xFFFF9A5A, 0xFFF0607E}, {0xFF7C8BFF, 0xFFB46BE8}, {0xFF35B98A, 0xFF2D8CDB}, {0xFFFF7A8A, 0xFFC8202F}, {0xFF6F7E92, 0xFF3D4A5E}};

    /** Alto de cada app en la lista. */
    private static final int FILA = 30;

    /** 0 descubrir, 1 mis apps. */
    private int tab;
    /** La ficha abierta (null = la lista). */
    private Apps.Info ficha;
    private boolean confirmar;
    private final Scroll scroll = new Scroll(), scrollF = new Scroll();

    AppcraftApp(PhoneScreen s) {
        super(s, D.APP_STORE, "store");
    }

    @Override
    void enter() {
        if (!Apps.tiendaVista) {
            Apps.tiendaVista = true;
            Prefs.save();
        }
        confirmar = false;
    }

    @Override
    void leave() {
        ficha = null;
        scroll.reset();
    }

    void abrir(String key) {
        ficha = Apps.info(key);
        confirmar = false;
        scrollF.reset();
    }

    private String tr(String k, Object... a) {
        return Component.translatable("celular.store." + k, a).getString();
    }

    private static String negrita(String t) {
        return ChatFormatting.BOLD + t;
    }

    /** La foto de la app en el idioma del juego (español o inglés); null si no hay. */
    private static ResourceLocation foto(String key) {
        Minecraft mc = Minecraft.getInstance();
        boolean es = Component.translatable("celular.store.shots").getString().equals("es");
        ResourceLocation rl = Ids.mod("textures/gui/tienda_apps/" + key + (es ? "_es" : "_en") + ".png");
        return mc.getResourceManager().getResource(rl).isPresent() ? rl : null;
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, s.bg());
        if (ficha != null) {
            drawFicha(g, mx, my);
            return;
        }
        int top = header(g, "celular.app.store", false, mx, my);
        int x0 = s.dx0 + 7, x1 = s.dx1 - 7, w = x1 - x0;
        // pestañas
        D.rr(g, x0, top, x1, top + 14, 7, D.mix(s.bg(), s.fg(), 0.08F));
        float tw = w / 2F, tx = x0 + Anim.ease("appcraft:tab", tab, 14F) * tw;
        D.shadow(g, tx + 1.5F, top + 2, tx + tw - 1.5F, top + 13.5F, 5.5F, 1.5F, 0x28000000);
        D.rr(g, tx + 1.5F, top + 1.5F, tx + tw - 1.5F, top + 12.5F, 5.5F, Prefs.dark ? 0xFF4A4540 : 0xFFFFFFFF);
        for (int i = 0; i < 2; i++) {
            int q = i;
            D.fit(g, font(), tr(i == 0 ? "discover" : "mine"), x0 + tw * (i + 0.5F), top + 4.2F, 0.72F, 0.45F, (int) tw - 6, i == tab ? s.fg() : s.sub(), false, true);
            hit(Math.round(x0 + tw * i), top, Math.round(x0 + tw * (i + 1)), top + 14, () -> {
                tab = q;
                scroll.reset();
            });
        }
        top += 17;
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int y = top + 2 - scroll.off(), y0 = y;
        if (tab == 0) {
            y = hero(g, x0, x1, y, top, mx, my);
        }
        for (int c = 0; c < Apps.CATS.length; c++) {
            boolean titulo = false;
            for (Apps.Info a : Apps.ALL) {
                if (a.cat() != c || tab == 0 && Apps.basica(a.id()) || tab == 1 && !Apps.instalada(a.id())) {
                    continue;
                }
                if (!titulo) {
                    titulo = true;
                    y += 4;
                    small(g, negrita(tr("cat." + Apps.CATS[c])), x0 + 1, y, s.fg(), 0.85F);
                    y += 11;
                }
                fila(g, a, x0, x1, y, top, mx, my);
                y += FILA + 2;
            }
        }
        g.noScissor();
        scroll.update(y - y0 + 6, s.cy1 - top);
    }

    /** La app destacada, en grande. */
    private int hero(G g, int x0, int x1, int y, int top, int mx, int my) {
        Apps.Info a = Apps.destacada();
        int h = 84;
        int[] t = TONO[a.cat()];
        boolean hov = my >= top && s.in(mx, my, x0, y, x1, y + h);
        D.rr(g, x0, y, x1, y + h, 11, hov ? D.mix(t[0], 0xFFFFFFFF, 0.1F) : t[0]);
        // dos círculos suaves de adorno y la app asomándose por abajo
        g.scissor(x0, Math.max(top, y), x1, Math.max(top, Math.min(s.cy1, y + h)));
        D.circle(g, x1 - 6, y + h - 4, 46, D.alpha(t[1], 0.55F));
        D.circle(g, x0 + 10, y + h + 12, 34, D.alpha(t[1], 0.35F));
        ResourceLocation f = foto(a.key());
        float cw = 38, px = x1 - cw - 7, py = y + 43;
        if (f != null) {
            D.shadow(g, px - 2, py, px + cw + 2, py + 60, 7, 3, 0x40000000);
            D.rr(g, px - 2, py - 2, px + cw + 2, py + cw * 2.05F + 2, 7, 0xFF16110F);
            Nitido.imagen(g, f, 0, 0, 160, 328, px, py, cw, cw * 2.05F, 5.5F, 0xFFFFFFFF);
        } else {
            D.app(g, a.id(), x1 - 38, y + h - 38, 30);
        }
        D.round(g, x0, y, x1, y + h, 11, s.bg());
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int tw = x1 - x0 - 16;
        small(g, tr("featured"), x0 + 8, y + 7, 0xD0FFFFFF, 0.55F);
        D.fit(g, font(), negrita(a.name()), x0 + 8, y + 14, 1.15F, 0.7F, tw, 0xFFFFFFFF, false, false);
        int ty = y + 27;
        for (FormattedCharSequence l : renglones(a.tag(), tw, 0.62F, 2)) {
            linea(g, l, x0 + 8, ty, 0xF0FFFFFF, 0.62F);
            ty += 7;
        }
        hitIn(x0, y, x1, y + h, top, s.cy1, () -> abrir(a.key()));
        boton(g, a, x0 + 8, y + h - 17, x0 + 8 + 42, y + h - 6, top, mx, my, true);
        return y + h + 3;
    }

    private void fila(G g, Apps.Info a, int x0, int x1, int y, int top, int mx, int my) {
        if (y > s.cy1 || y + FILA < top) {
            return;
        }
        boolean h = my >= top && s.in(mx, my, x0, y, x1, y + FILA);
        D.rr(g, x0, y, x1, y + FILA, 8, h ? D.mix(s.card(), s.fg(), 0.05F) : s.card());
        D.app(g, a.id(), x0 + 4, y + 5, 20);
        int bw = 27, tx = x0 + 28, tw = x1 - bw - 4 - tx - 2;
        D.fit(g, font(), negrita(a.name()), tx, y + 5.5F, 0.78F, 0.5F, tw, s.fg(), false, false);
        float ty = y + 16;
        for (FormattedCharSequence l : renglones(a.tag(), x1 - 4 - tx, 0.52F, 2)) {
            linea(g, l, tx, ty, s.sub(), 0.52F);
            ty += 6;
        }
        hitIn(x0, y, x1, y + FILA, top, s.cy1, () -> abrir(a.key()));
        boton(g, a, x1 - bw - 3, y + 3, x1 - 3, y + 14, top, mx, my, false);
    }

    /** El botón de la app: Obtener, el anillo de la descarga o Abrir. */
    private void boton(G g, Apps.Info a, int x0, int y0, int x1, int y1, int top, int mx, int my, boolean claro) {
        float k = Apps.avance(a.id());
        if (k >= 0) {
            float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F;
            int c = claro ? 0xFFFFFFFF : AZUL;
            D.arc(g, cx, cy, 5.5F, 1.4F, 1F, D.alpha(c, 0.25F));
            D.arc(g, cx, cy, 5.5F, 1.4F, Math.max(0.02F, k), c);
            D.rr(g, cx - 1.5F, cy - 1.5F, cx + 1.5F, cy + 1.5F, 0.6F, c);
            return;
        }
        boolean on = Apps.instalada(a.id()), h = my >= top && s.in(mx, my, x0, y0, x1, y1);
        int fondo = claro ? 0xFFFFFFFF : D.mix(s.card(), s.fg(), 0.08F);
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2F, h ? D.mix(fondo, AZUL, 0.18F) : fondo);
        D.fit(g, font(), negrita(tr(on ? "open" : "get")), (x0 + x1) / 2F, (y0 + y1) / 2F - 2.4F, 0.66F, 0.4F, x1 - x0 - 5, AZUL, false, true);
        hitIn(x0, y0, x1, y1, top, s.cy1, () -> {
            if (on) {
                s.openApp(a.key());
            } else {
                Apps.bajar(a.id());
            }
        });
    }

    private List<FormattedCharSequence> renglones(String t, int w, float sc, int max) {
        Font f = font();
        List<FormattedCharSequence> l = f.split(Component.literal(t), (int) (w / sc));
        return l.size() > max ? l.subList(0, max) : l;
    }

    private void linea(G g, FormattedCharSequence l, float x, float y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), l, 0, 0, color, false);
        g.pop();
    }

    private int parrafo(G g, String t, int x, int y, int w, int color, float sc) {
        for (FormattedCharSequence l : renglones(t, w, sc, 40)) {
            linea(g, l, x, y, color, sc);
            y += Math.round(11.2F * sc);
        }
        return y;
    }

    /** La ficha de una app: qué hace, una foto y cómo se usa. */
    private void drawFicha(G g, int mx, int my) {
        Apps.Info a = ficha;
        int top = s.cy0 + 15, x0 = s.dx0 + 8, x1 = s.dx1 - 8, w = x1 - x0;
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int y = top + 1 - scrollF.off(), y0 = y;
        D.shadow(g, x0, y + 1.5F, x0 + 34, y + 35.5F, 9, 3, 0x30000000);
        D.app(g, a.id(), x0, y, 34);
        int tx = x0 + 41, tw = x1 - tx;
        D.fit(g, font(), negrita(a.name()), tx, y + 2, 1.1F, 0.6F, tw, s.fg(), false, false);
        D.fit(g, font(), tr("cat." + Apps.CATS[a.cat()]), tx, y + 13, 0.62F, 0.45F, tw, s.sub(), false, false);
        boton(g, a, tx, y + 21, tx + Math.min(46, tw), y + 33, top, mx, my, false);
        y += 40;
        y = parrafo(g, a.tag(), x0, y, w, s.fg(), 0.78F) + 3;
        ResourceLocation f = foto(a.key());
        if (f != null) {
            float cw = Math.min(62, w * 0.62F), ch = cw * 2.05F, px = (x0 + x1) / 2F - cw / 2;
            D.rr(g, x0, y, x1, y + ch + 14, 11, D.mix(s.card(), TONO[a.cat()][0], 0.28F));
            D.shadow(g, px - 3, y + 7, px + cw + 3, y + ch + 11, 10, 4, 0x40000000);
            D.rr(g, px - 3, y + 4, px + cw + 3, y + ch + 10, 10, 0xFF16110F);
            Nitido.imagen(g, f, 0, 0, 160, 328, px, y + 7, cw, ch, 8, 0xFFFFFFFF);
            y += Math.round(ch) + 19;
        }
        small(g, negrita(tr("about")), x0, y, s.fg(), 0.85F);
        y = parrafo(g, a.about(), x0, y + 11, w, s.sub(), 0.68F) + 5;
        small(g, negrita(tr("how")), x0, y, s.fg(), 0.85F);
        y = pasos(g, a, x0, y + 12, w, s.fg(), 0.68F) + 4;
        if (a.id() == 14 && !net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(Ids.rl("casino", "chip_1"))) {
            y = parrafo(g, tr("needs_casino"), x0, y, w, 0xFFE07A1F, 0.68F) + 4;
        }
        if (Apps.instalada(a.id()) && !Apps.basica(a.id())) {
            boolean h = my >= top && s.in(mx, my, x0, y, x1, y + 15);
            D.rr(g, x0, y, x1, y + 15, 7.5F, h || confirmar ? 0xFFE5484D : s.card());
            D.fit(g, font(), tr(confirmar ? "remove_sure" : "remove"), (x0 + x1) / 2F, y + 4.4F, 0.78F, 0.45F, w - 10, h || confirmar ? 0xFFFFFFFF : 0xFFE5484D, false, true);
            hitIn(x0, y, x1, y + 15, top, s.cy1, () -> {
                if (confirmar) {
                    Apps.quitar(a.id());
                    confirmar = false;
                } else {
                    confirmar = true;
                }
            });
            y += 19;
        } else if (Apps.basica(a.id())) {
            y = parrafo(g, tr("basic"), x0, y, w, s.sub(), 0.6F) + 4;
        }
        g.noScissor();
        scrollF.update(y - y0 + 6, s.cy1 - top);
        // volver
        boolean h = s.in(mx, my, s.dx0, s.cy0, s.dx0 + 50, s.cy0 + 14);
        D.icon(g, D.BACK, s.dx0 + 4, s.cy0 + 2, 10, AZUL);
        small(g, Component.translatable("celular.app.store").getString(), s.dx0 + 14, s.cy0 + 4, h ? D.mix(AZUL, 0xFF000000, 0.2F) : AZUL, 0.75F);
        hit(s.dx0, s.cy0, s.dx0 + 50, s.cy0 + 14, this::back);
    }

    /** Los pasos con su número en un circulito; devuelve dónde termina. */
    private int pasos(G g, Apps.Info a, int x, int y, int w, int color, float sc) {
        String[] p = a.steps();
        for (int i = 0; i < p.length; i++) {
            D.circle(g, x + 4.5F, y + 2.4F, 4.5F, AZUL);
            D.fit(g, font(), Integer.toString(i + 1), x + 4.5F, y + 0.2F, 0.62F, 0.62F, 10, 0xFFFFFFFF, false, true);
            y = Math.max(y + 9, parrafo(g, p[i], x + 13, y, w - 13, color, sc)) + 3;
        }
        return y;
    }

    // ------------------------------------------------------------------ la hojita de "cómo se usa" (la primera vez que se abre una app)

    /** Dibuja la hojita encima de la app; k: 0 abajo (escondida) … 1 arriba. */
    void hojita(G g, Apps.Info a, float k, int mx, int my) {
        int w = s.dw() - 16, x0 = s.dx0 + 8;
        int alto = 60;
        for (String p : a.steps()) {
            alto += Math.max(9, renglones(p, w - 27, 0.68F, 40).size() * 8) + 3;
        }
        int y0 = Math.round(s.dy1 - 6 - alto * k);
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, D.alpha(0xFF000000, 0.45F * k));
        D.rr(g, s.dx0, y0, s.dx1, y0 + alto + 30, 12, s.card());
        D.app(g, a.id(), x0 + 1, y0 + 8, 20);
        D.fit(g, font(), negrita(a.name()), x0 + 26, y0 + 9, 0.95F, 0.6F, w - 28, s.fg(), false, false);
        D.fit(g, font(), tr("how"), x0 + 26, y0 + 19, 0.62F, 0.45F, w - 28, s.sub(), false, false);
        int y = pasos(g, a, x0 + 2, y0 + 34, w - 12, s.fg(), 0.68F) + 3;
        boolean h = s.in(mx, my, x0, y, x0 + w, y + 15);
        D.rr(g, x0, y, x0 + w, y + 15, 7.5F, h ? D.mix(AZUL, 0xFFFFFFFF, 0.15F) : AZUL);
        D.fit(g, font(), tr("got_it"), x0 + w / 2F, y + 4.2F, 0.85F, 0.5F, w - 10, 0xFFFFFFFF, false, true);
    }

    // ------------------------------------------------------------------ entrada

    @Override
    boolean back() {
        if (ficha != null) {
            ficha = null;
            confirmar = false;
            return true;
        }
        return false;
    }

    // se toca al soltar: así, arrastrar la lista no abre lo que quedó debajo del mouse
    private boolean apretado;
    private double movido;

    @Override
    boolean click(double x, double y, int b) {
        apretado = true;
        movido = 0;
        return true;
    }

    @Override
    boolean release(double x, double y, int b) {
        if (apretado && movido < 4) {
            tocar(x, y);
        }
        apretado = false;
        return true;
    }

    private boolean tocar(double x, double y) {
        boolean c = confirmar;
        boolean r = clickHits(x, y);
        if (c && confirmar && r) {
            return true;
        }
        if (c && !r) {
            confirmar = false;
        }
        return r;
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        movido += Math.abs(dy) + Math.abs(dx);
        (ficha != null ? scrollF : scroll).drag(dy);
        return true;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        (ficha != null ? scrollF : scroll).wheel(d);
        return true;
    }

    /** Para la prueba automática. */
    void prueba(int t, int baja) {
        tab = t;
        ficha = null;
        scroll.target = baja;
        scrollF.target = baja;
    }

    void bajaFicha(int n) {
        scrollF.target = n;
    }
}
