package com.celular.client;

import com.celular.plat.client.G;

import java.util.ArrayList;
import java.util.List;

/** Papelitos de colores para celebrar (adivinar, ganar una partida). */
final class Confeti {
    private static final int[] COLOR = {0xFFFF5A5F, 0xFFFFD23F, 0xFF4ADE80, 0xFF5BB8FF, 0xFFFF8AD4, 0xFFB08CFF};

    private record P(double x, double y, double vx, double vy, int c, float r, double fase) {
    }

    private final List<P> l = new ArrayList<>();
    private long at;

    void lanzar(double x, double y, int n) {
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        l.clear();
        at = System.currentTimeMillis();
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + r.nextDouble(-1.15, 1.15), v = r.nextDouble(70, 190);
            l.add(new P(x, y, Math.cos(a) * v, Math.sin(a) * v, COLOR[i % COLOR.length], (float) r.nextDouble(1.2, 2.4), r.nextDouble(6.28)));
        }
    }

    void draw(G g) {
        double t = (System.currentTimeMillis() - at) / 1000.0;
        if (l.isEmpty() || t > 2.2) {
            l.clear();
            return;
        }
        float a = (float) Math.min(1, (2.2 - t) / 0.6);
        for (P p : l) {
            float x = (float) (p.x + p.vx * t * (1 - 0.2 * t) + Math.sin(t * 7 + p.fase) * 2), y = (float) (p.y + p.vy * t + 125 * t * t);
            float w = p.r * (0.35F + 0.65F * (float) Math.abs(Math.sin(t * 8 + p.fase)));      // giran al caer
            D.rr(g, x - w, y - p.r, x + w, y + p.r, 0.4F, D.alpha(p.c, a));
        }
    }
}
