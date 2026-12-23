package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Si te lastiman mientras ves el celular, la orilla de la pantalla se pone roja y Esc lo guarda de una vez (sin pasar por el inicio). */
final class Peligro {
    private static long ultimo;
    private static int antes;

    private Peligro() {
    }

    static boolean reciente() {
        return System.currentTimeMillis() - ultimo < 3000;
    }

    static void draw(G g, int w, int h) {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (p.hurtTime > antes) {
            ultimo = now;
        }
        antes = p.hurtTime;
        float k = 1 - (now - ultimo) / 1100F;
        if (k > 0) {
            int n = 9, b = 4;
            for (int i = 0; i < n; i++) {
                int c = D.alpha(0xFFE02020, 0.5F * k * (1 - i / (float) n));
                g.fill(i * b, i * b, w - i * b, i * b + b, c);
                g.fill(i * b, h - i * b - b, w - i * b, h - i * b, c);
                g.fill(i * b, i * b + b, i * b + b, h - i * b - b, c);
                g.fill(w - i * b - b, i * b + b, w - i * b, h - i * b - b, c);
            }
        }
        if (reciente()) {
            String t = Component.translatable("celular.danger").getString();
            var f = Letra.get();
            float tw = f.width(t) * 0.85F + 14, a = Math.min(1, (3000 - (now - ultimo)) / 400F);
            D.rr(g, w / 2F - tw / 2, 4, w / 2F + tw / 2, 17, 6.5F, D.alpha(0xE0C62828, a));
            if (a > 0.1F) {
                D.fit(g, f, t, w / 2F, 7.6F, 0.85F, 0.6F, w - 20, D.alpha(0xFFFFFFFF, a), false, true);
            }
        }
    }

    /** Para la prueba automática. */
    static void prueba() {
        ultimo = System.currentTimeMillis();
    }
}
