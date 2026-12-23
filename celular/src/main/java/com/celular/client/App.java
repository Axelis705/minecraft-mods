package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/** Una app del celular. Dibuja dentro de la pantalla del celular ({@link PhoneScreen#dx0} ... {@link PhoneScreen#dy1}). */
abstract class App {
    final PhoneScreen s;
    final int icon;
    final String key;

    App(PhoneScreen s, int icon, String key) {
        this.s = s;
        this.icon = icon;
        this.key = key;
    }

    Font font() {
        return Letra.get();
    }

    /** Color de fondo (para la animación al abrir). */
    int bg() {
        return s.bg();
    }

    /** ¿La barra de arriba (hora, batería) va con letras oscuras? */
    boolean lightStatus() {
        return !Prefs.dark;
    }

    void enter() {
    }

    /** Al salir de la app (quitar cajas de texto, etc.). */
    void leave() {
    }

    abstract void draw(G g, int mx, int my, float pt);

    boolean click(double x, double y, int b) {
        return false;
    }

    boolean release(double x, double y, int b) {
        return false;
    }

    boolean drag(double x, double y, double dx, double dy) {
        return false;
    }

    boolean scroll(double x, double y, double d) {
        return false;
    }

    boolean key(int key) {
        return false;
    }

    /** Atrás dentro de la app (true si se quedó en la app). */
    boolean back() {
        return false;
    }

    /** Encabezado con título y, si se pide, flecha para volver. Devuelve la y donde empieza el contenido. */
    int header(G g, String titleKey, boolean arrow, int mx, int my) {
        int y = s.cy0;
        g.fill(s.dx0, y, s.dx1, y + 19, s.bg());
        int tx = s.dx0 + 7;
        if (arrow) {
            boolean h = s.in(mx, my, s.dx0 + 2, y + 2, s.dx0 + 16, y + 16);
            D.icon(g, D.BACK, s.dx0 + 3, y + 3, 12, h ? s.accent() : s.fg());
            tx = s.dx0 + 18;
        }
        // título grande, como en los celulares de verdad (sin raya abajo)
        g.push();
        g.translate(tx, y + 4, 0);
        g.scale(1.15F, 1.15F, 1);
        g.drawString(font(), net.minecraft.network.chat.Component.translatable(titleKey).withStyle(net.minecraft.ChatFormatting.BOLD), 0, 0, s.fg(), false);
        g.pop();
        return y + 19;
    }

    /** ¿Hicieron clic en la flecha del encabezado? */
    boolean headerArrow(double x, double y) {
        return s.in(x, y, s.dx0, s.cy0, s.dx0 + 18, s.cy0 + 18);
    }

    /** Un botón redondeado con texto; devuelve si el mouse está encima. */
    boolean button(G g, int x0, int y0, int x1, int y1, net.minecraft.network.chat.Component text, int color, int mx, int my) {
        boolean h = s.in(mx, my, x0, y0, x1, y1);
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2, h ? D.mix(color, 0xFFFFFFFF, 0.15F) : color);
        Font f = font();
        g.drawString(f, text, (x0 + x1) / 2 - f.width(text) / 2, (y0 + y1) / 2 - 4, 0xFFFFFFFF, false);
        return h;
    }

    /** Ruedita de "cargando". */
    void spinner(G g, int cx, int cy, int color) {
        long t = System.currentTimeMillis();
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + t / 160.0;
            D.circle(g, cx + (float) Math.cos(a) * 6, cy + (float) Math.sin(a) * 6, 1.2F, D.alpha(color, 0.15F + 0.85F * (i / 7F)));
        }
    }

    // ------------------------------------------------------------------ zonas que se pueden tocar (se arman al dibujar)

    record Hit(int x0, int y0, int x1, int y1, Runnable run) {
    }

    final java.util.List<Hit> hits = new java.util.ArrayList<>();

    void hit(int x0, int y0, int x1, int y1, Runnable run) {
        hits.add(new Hit(x0, y0, x1, y1, run));
    }

    /** Igual, pero recortada a la parte visible de una lista. */
    void hitIn(int x0, int y0, int x1, int y1, int top, int bottom, Runnable run) {
        int a = Math.max(y0, top), b = Math.min(y1, bottom);
        if (b > a) {
            hits.add(new Hit(x0, a, x1, b, run));
        }
    }

    /** Toca la zona de más arriba que contenga el punto. */
    boolean clickHits(double x, double y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (s.in(x, y, h.x0(), h.y0(), h.x1(), h.y1())) {
                ClientHooks.tap();
                pressed = h;
                pressedAt = System.currentTimeMillis();
                h.run().run();
                return true;
            }
        }
        return false;
    }

    private Hit pressed;
    private long pressedAt;

    /** Encima de todo: un brillo que se apaga donde se tocó (como al tocar un botón de verdad). */
    void drawPress(G g) {
        if (pressed == null) {
            return;
        }
        float t = (System.currentTimeMillis() - pressedAt) / 220F;
        if (t >= 1) {
            pressed = null;
            return;
        }
        Hit h = pressed;
        int r = Math.min(6, (h.y1() - h.y0()) / 2);
        D.rr(g, h.x0(), h.y0(), h.x1(), h.y1(), r, D.alpha(Prefs.dark ? 0xFFFFFFFF : 0xFF000000, 0.18F * (1 - t)));
    }

    /** Texto chico (escalado). */
    void small(G g, String text, int x, int y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), text, 0, 0, color, false);
        g.pop();
    }

    /** Como {@link #centered(G, net.minecraft.network.chat.Component, int, int)} pero achica la letra para que quepa antes de {@code bottom}. */
    void centered(G g, net.minecraft.network.chat.Component text, int y, int color, int bottom) {
        Font f = font();
        int w = s.dx1 - s.dx0 - 16;
        float sc = 1F;
        java.util.List<net.minecraft.util.FormattedCharSequence> lines = f.split(text, w);
        while (sc > 0.6F && y + lines.size() * 10 * sc > bottom) {
            sc -= 0.1F;
            lines = f.split(text, (int) (w / sc));
        }
        int cx = (s.dx0 + s.dx1) / 2;
        for (net.minecraft.util.FormattedCharSequence l : lines) {
            g.push();
            g.translate(cx, y, 0);
            g.scale(sc, sc, 1);
            g.drawString(f, l, -f.width(l) / 2, 0, color, false);
            g.pop();
            y += Math.round(10 * sc);
        }
    }

    /** Texto centrado en varias líneas (para los mensajes de "no hay nada aquí"). */
    void centered(G g, net.minecraft.network.chat.Component text, int y, int color) {
        Font f = font();
        int w = s.dx1 - s.dx0 - 16;
        for (net.minecraft.util.FormattedCharSequence l : f.split(text, w)) {
            g.drawString(f, l, (s.dx0 + s.dx1) / 2 - f.width(l) / 2, y, color, false);
            y += 10;
        }
    }
}
