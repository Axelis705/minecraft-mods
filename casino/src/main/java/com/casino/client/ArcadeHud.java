package com.casino.client;

import com.casino.plat.client.G;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Las piezas de las pantallas de la sala recreativa, todas con el mismo estilo de neón: paneles oscuros con orillas de color, reloj de
 * anillo, palanca y botón dibujados, letreros que aparecen con un saltito y la ayuda de controles con teclitas. Los círculos se dibujan
 * a media unidad de la interfaz para que se vean redondos.
 */
public final class ArcadeHud {
    public static final int PINK = 0xFFFF4FD8, CYAN = 0xFF3FE8FF, YELLOW = 0xFFFFE04A, GREEN = 0xFF7CFF5A, ORANGE = 0xFFFF8A1E,
            RED = 0xFFFF4040, WHITE = 0xFFFFFFFF;

    private ArcadeHud() {
    }

    public static int alpha(int c, float a) {
        int al = Math.max(0, Math.min(255, Math.round(((c >>> 24) & 255) * a)));
        return (al << 24) | (c & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24) & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24) & 255;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    /** Panel oscuro con esquinas recortadas, orilla del color y una rayita brillante arriba. */
    public static void panel(G g, int x0, int y0, int x1, int y1, int accent) {
        int bg = 0xC80E0A1C;
        g.fill(x0 + 2, y0, x1 - 2, y1, bg);
        g.fill(x0, y0 + 2, x0 + 2, y1 - 2, bg);
        g.fill(x1 - 2, y0 + 2, x1, y1 - 2, bg);
        int edge = alpha(accent, 0.55F);
        g.fill(x0 + 2, y0, x1 - 2, y0 + 1, accent);
        g.fill(x0 + 2, y1 - 1, x1 - 2, y1, edge);
        g.fill(x0, y0 + 2, x0 + 1, y1 - 2, edge);
        g.fill(x1 - 1, y0 + 2, x1, y1 - 2, edge);
        g.fill(x0 + 1, y0 + 1, x0 + 2, y0 + 2, accent);
        g.fill(x1 - 2, y0 + 1, x1 - 1, y0 + 2, accent);
        g.fill(x0 + 1, y1 - 2, x0 + 2, y1 - 1, edge);
        g.fill(x1 - 2, y1 - 2, x1 - 1, y1 - 1, edge);
        // brillo suave debajo de la orilla de arriba
        g.fillGradient(x0 + 2, y0 + 1, x1 - 2, y0 + 6, alpha(accent, 0.22F), 0x00000000);
    }

    /** Texto con escala, alineado (0 = izquierda, 0.5 = centro, 1 = derecha). */
    public static void text(G g, Font f, Component c, float x, float y, float scale, int color, float align) {
        g.push();
        g.translate(x, y, 0);
        g.scale(scale, scale, 1);
        g.drawString(f, c, Math.round(-f.width(c) * align), 0, color, true);
        g.pop();
    }

    // ------------------------------------------------------------------ círculos (a media unidad)

    private static void halfStart(G g) {
        g.push();
        g.scale(0.5F, 0.5F, 1);
    }

    /** Círculo relleno (centro y radio en unidades de la interfaz). */
    public static void disc(G g, float cx, float cy, float r, int color) {
        halfStart(g);
        int c2x = Math.round(cx * 2), c2y = Math.round(cy * 2), r2 = Math.round(r * 2);
        for (int dy = -r2; dy < r2; dy++) {
            double yy = dy + 0.5;
            int w = (int) Math.round(Math.sqrt(Math.max(0, r2 * r2 - yy * yy)));
            if (w > 0) {
                g.fill(c2x - w, c2y + dy, c2x + w, c2y + dy + 1, color);
            }
        }
        g.pop();
    }

    /** Anillo (de r0 a r1) que cubre de las 12 en punto hasta {@code frac} de la vuelta, en el sentido del reloj. */
    public static void ring(G g, float cx, float cy, float r0, float r1, float frac, int color) {
        if (frac <= 0) {
            return;
        }
        halfStart(g);
        int c2x = Math.round(cx * 2), c2y = Math.round(cy * 2);
        float a0 = r0 * 2, a1 = r1 * 2;
        int R = (int) Math.ceil(a1);
        double lim = Math.PI * 2 * Math.min(1, frac);
        for (int dy = -R; dy < R; dy++) {
            double yy = dy + 0.5;
            int run = Integer.MIN_VALUE;
            for (int dx = -R; dx <= R; dx++) {
                double xx = dx + 0.5;
                double d2 = xx * xx + yy * yy;
                boolean in = dx < R && d2 <= a1 * a1 && d2 >= a0 * a0;
                if (in && frac < 1) {
                    double ang = Math.atan2(xx, -yy);   // 0 arriba, crece en el sentido del reloj
                    if (ang < 0) {
                        ang += Math.PI * 2;
                    }
                    in = ang <= lim;
                }
                if (in && run == Integer.MIN_VALUE) {
                    run = dx;
                } else if (!in && run != Integer.MIN_VALUE) {
                    g.fill(c2x + run, c2y + dy, c2x + dx, c2y + dy + 1, color);
                    run = Integer.MIN_VALUE;
                }
            }
        }
        g.pop();
    }

    /** Reloj de anillo: el anillo se va vaciando y en medio los segundos. Se pone rojo y late al final. */
    public static void timer(G g, Font f, float cx, float cy, float r, float frac, int secs, int accent, long tick) {
        boolean low = secs <= 5 && secs > 0;
        int col = low ? ((tick / 4) % 2 == 0 ? RED : 0xFFFF9090) : accent;
        float pulse = low ? 1 + 0.06F * (float) Math.sin(tick * 0.8) : 1;
        disc(g, cx, cy, r + 2, 0xD00E0A1C);
        ring(g, cx, cy, r - 3, r, 1, alpha(col, 0.22F));
        ring(g, cx, cy, r - 3, r, frac, col);
        text(g, f, Component.literal(String.valueOf(secs)), cx, cy - 5 * pulse * 1.4F, 1.4F * pulse, WHITE, 0.5F);
    }

    /** La palanca de la garra vista de arriba: base, aro, palito y la bola roja que se inclina (tx, tz de -1 a 1). */
    public static void joystick(G g, float cx, float cy, float r, float tx, float tz, boolean active) {
        disc(g, cx, cy, r + 2, 0xD00E0A1C);
        disc(g, cx, cy, r, 0xFF241840);
        ring(g, cx, cy, r - 1.5F, r, 1, active ? PINK : 0xFF6A5A8A);
        // flechitas de las cuatro direcciones
        int ac = alpha(active ? CYAN : 0xFF8A80A8, 0.8F);
        for (int k = 0; k < 4; k++) {
            float ax = k == 0 ? 0 : k == 1 ? r * 0.72F : k == 2 ? 0 : -r * 0.72F;
            float ay = k == 0 ? -r * 0.72F : k == 1 ? 0 : k == 2 ? r * 0.72F : 0;
            disc(g, cx + ax, cy + ay, 1.2F, ac);
        }
        float kx = cx + tx * r * 0.55F, ky = cy + tz * r * 0.55F;
        // el palito: puntos del centro a la bola
        for (int i = 0; i <= 6; i++) {
            float t = i / 6F;
            disc(g, cx + (kx - cx) * t, cy + (ky - cy) * t, 1.6F, 0xFFB8BCC8);
        }
        disc(g, kx + 1, ky + 1.5F, r * 0.36F, 0x80000000);
        disc(g, kx, ky, r * 0.36F, 0xFFE02040);
        disc(g, kx - r * 0.1F, ky - r * 0.12F, r * 0.14F, 0xFFFF8098);
    }

    /** Botón de arcade (visto de frente): se hunde y se ilumina al apretarlo; si {@code call} late para pedir que lo aprietes. */
    public static void button(G g, float cx, float cy, float r, float press, boolean call, long tick) {
        disc(g, cx, cy + 2, r + 2, 0xD00E0A1C);
        disc(g, cx, cy + 1.5F, r + 1, 0xFF8C93A8);
        float glow = call ? 0.5F + 0.5F * (float) Math.sin(tick * 0.5) : 0;
        if (glow > 0) {
            ring(g, cx, cy, r + 2, r + 4 + glow * 2, 1, alpha(RED, 0.5F * glow));
        }
        float dy = press * 1.5F;
        disc(g, cx, cy + 1.5F, r, 0xFFA01828);
        disc(g, cx, cy - 1 + dy, r, press > 0 ? 0xFFFF6070 : 0xFFE02838);
        disc(g, cx - r * 0.3F, cy - 1 - r * 0.3F + dy, r * 0.3F, 0x80FFFFFF);
    }

    /** Letrero grande al centro que aparece con un saltito ({@code age} = ticks desde que salió). */
    public static void banner(G g, Font f, Component c, float cx, float cy, float scale, int color, float age) {
        float pop = age < 4 ? 0.6F + 0.4F * (age / 4F) + 0.15F * (float) Math.sin(age / 4F * Math.PI) : 1;
        float s = scale * pop;
        int w = Math.round(f.width(c) * s);
        int h = Math.round(9 * s);
        int x0 = Math.round(cx - w / 2F) - 8, x1 = Math.round(cx + w / 2F) + 8;
        int y0 = Math.round(cy - h / 2F) - 4, y1 = Math.round(cy + h / 2F) + 3;
        g.fill(x0, y0, x1, y1, 0x90100820);
        g.fill(x0, y0, x1, y0 + 1, alpha(color, 0.8F));
        g.fill(x0, y1 - 1, x1, y1, alpha(color, 0.8F));
        text(g, f, c, cx, cy - 4.5F * s, s, color, 0.5F);
    }

    /** Una teclita con su nombre ({@code key}); devuelve su ancho. */
    public static int keycap(G g, Font f, String key, int x, int y, float a) {
        int w = f.width(key) + 6;
        g.fill(x, y, x + w, y + 11, alpha(0xFFE8E4F4, a));
        g.fill(x, y + 10, x + w, y + 12, alpha(0xFF8A84A0, a));
        g.drawString(f, key, x + 3, y + 2, alpha(0xFF1A1428, a), false);
        return w;
    }

    /**
     * La ayuda de controles abajo al centro: pares {tecla, qué hace}. Se desvanece después de unos segundos ({@code age} en ticks) y
     * queda tenue.
     */
    public static void hint(G g, Font f, int width, int y, float age, String... pairs) {
        float a = age < 100 ? 1 : Math.max(0.35F, 1 - (age - 100) / 40F);
        int total = 0;
        for (int i = 0; i < pairs.length; i += 2) {
            total += f.width(pairs[i]) + 6 + 4 + f.width(pairs[i + 1]) + (i + 2 < pairs.length ? 14 : 0);
        }
        int x = (width - total) / 2;
        g.fill(x - 8, y - 4, x + total + 8, y + 15, alpha(0xB00E0A1C, a));
        for (int i = 0; i < pairs.length; i += 2) {
            x += keycap(g, f, pairs[i], x, y, a) + 4;
            g.drawString(f, pairs[i + 1], x, y + 2, alpha(0xFFE0D8FF, a), true);
            x += f.width(pairs[i + 1]);
            if (i + 2 < pairs.length) {
                g.fill(x + 6, y + 4, x + 8, y + 6, alpha(0xFF8A80A8, a));
                x += 14;
            }
        }
    }

    /** Barra de tiempo delgada (de izquierda a derecha). */
    public static void bar(G g, int x0, int y0, int x1, int y1, float frac, int color) {
        g.fill(x0, y0, x1, y1, 0xFF1A1430);
        int w = Math.round((x1 - x0) * Math.max(0, Math.min(1, frac)));
        g.fill(x0, y0, x0 + w, y1, color);
        g.fill(x0, y0, x0 + w, y0 + 1, mix(color, WHITE, 0.4F));
    }
}
