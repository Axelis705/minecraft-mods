package com.casino.client;

import com.casino.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Piezas sencillas para dibujar las máquinas de la sala recreativa con una textura blanca (el color va en cada vértice): rectángulos
 * de frente y de arriba, cajas, esferas y discos. Coordenadas locales de la máquina: x a la derecha del jugador, y hacia arriba,
 * z hacia el jugador.
 */
final class ArcadeGfx {
    static final int FULL = 0xF000F0;

    private ArcadeGfx() {
    }

    static int r(int c) {
        return (c >> 16) & 255;
    }

    static int g(int c) {
        return (c >> 8) & 255;
    }

    static int b(int c) {
        return c & 255;
    }

    static int a(int c) {
        int a = (c >>> 24) & 255;
        return a == 0 ? 255 : a;
    }

    static int shade(int c, float k) {
        int rr = Math.min(255, (int) (r(c) * k)), gg = Math.min(255, (int) (g(c) * k)), bb = Math.min(255, (int) (b(c) * k));
        return (c & 0xFF000000) | (rr << 16) | (gg << 8) | bb;
    }

    static int mix(int c1, int c2, float t) {
        int rr = (int) (r(c1) + (r(c2) - r(c1)) * t), gg = (int) (g(c1) + (g(c2) - g(c1)) * t), bb = (int) (b(c1) + (b(c2) - b(c1)) * t);
        return 0xFF000000 | (rr << 16) | (gg << 8) | bb;
    }

    private static void v(VB vb, PoseStack.Pose p, float x, float y, float z, int c, float u, float w, int light, float nx, float ny, float nz) {
        vb.v(p, x, y, z, r(c), g(c), b(c), a(c), u, w, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
    }

    /** Rectángulo que mira al frente (+z) con la textura entera (o una parte: u0,v0 arriba a la izquierda). */
    static void front(VB vb, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, int c, int light, float u0, float v0, float u1, float v1) {
        v(vb, p, x0, y0, z, c, u0, v1, light, 0, 0, 1);
        v(vb, p, x1, y0, z, c, u1, v1, light, 0, 0, 1);
        v(vb, p, x1, y1, z, c, u1, v0, light, 0, 0, 1);
        v(vb, p, x0, y1, z, c, u0, v0, light, 0, 0, 1);
    }

    static void front(VB vb, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, int c, int light) {
        front(vb, p, x0, y0, x1, y1, z, c, light, 0.45F, 0.45F, 0.55F, 0.55F);
    }

    /** Rectángulo que mira hacia arriba (+y); la textura con su "arriba" hacia el fondo (-z). */
    static void top(VB vb, PoseStack.Pose p, float x0, float z0, float x1, float z1, float y, int c, int light, float u0, float v0, float u1, float v1) {
        v(vb, p, x0, y, z1, c, u0, v1, light, 0, 1, 0);
        v(vb, p, x1, y, z1, c, u1, v1, light, 0, 1, 0);
        v(vb, p, x1, y, z0, c, u1, v0, light, 0, 1, 0);
        v(vb, p, x0, y, z0, c, u0, v0, light, 0, 1, 0);
    }

    static void top(VB vb, PoseStack.Pose p, float x0, float z0, float x1, float z1, float y, int c, int light) {
        top(vb, p, x0, z0, x1, z1, y, c, light, 0.45F, 0.45F, 0.55F, 0.55F);
    }

    /** Caja de un color, con las caras laterales un poco más oscuras. */
    static void box(VB vb, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int c, int light) {
        int up = c, side = shade(c, 0.8F), side2 = shade(c, 0.65F), down = shade(c, 0.5F);
        float u = 0.5F;
        // arriba
        v(vb, p, x0, y1, z1, up, u, u, light, 0, 1, 0);
        v(vb, p, x1, y1, z1, up, u, u, light, 0, 1, 0);
        v(vb, p, x1, y1, z0, up, u, u, light, 0, 1, 0);
        v(vb, p, x0, y1, z0, up, u, u, light, 0, 1, 0);
        // abajo
        v(vb, p, x0, y0, z0, down, u, u, light, 0, -1, 0);
        v(vb, p, x1, y0, z0, down, u, u, light, 0, -1, 0);
        v(vb, p, x1, y0, z1, down, u, u, light, 0, -1, 0);
        v(vb, p, x0, y0, z1, down, u, u, light, 0, -1, 0);
        // frente y fondo
        v(vb, p, x0, y0, z1, side, u, u, light, 0, 0, 1);
        v(vb, p, x1, y0, z1, side, u, u, light, 0, 0, 1);
        v(vb, p, x1, y1, z1, side, u, u, light, 0, 0, 1);
        v(vb, p, x0, y1, z1, side, u, u, light, 0, 0, 1);
        v(vb, p, x1, y0, z0, side, u, u, light, 0, 0, -1);
        v(vb, p, x0, y0, z0, side, u, u, light, 0, 0, -1);
        v(vb, p, x0, y1, z0, side, u, u, light, 0, 0, -1);
        v(vb, p, x1, y1, z0, side, u, u, light, 0, 0, -1);
        // lados
        v(vb, p, x1, y0, z1, side2, u, u, light, 1, 0, 0);
        v(vb, p, x1, y0, z0, side2, u, u, light, 1, 0, 0);
        v(vb, p, x1, y1, z0, side2, u, u, light, 1, 0, 0);
        v(vb, p, x1, y1, z1, side2, u, u, light, 1, 0, 0);
        v(vb, p, x0, y0, z0, side2, u, u, light, -1, 0, 0);
        v(vb, p, x0, y0, z1, side2, u, u, light, -1, 0, 0);
        v(vb, p, x0, y1, z1, side2, u, u, light, -1, 0, 0);
        v(vb, p, x0, y1, z0, side2, u, u, light, -1, 0, 0);
    }

    /** Esfera de pocos lados; {@code c2} es el color de la mitad de abajo (cápsulas de dos colores). */
    static void sphere(VB vb, PoseStack.Pose p, float cx, float cy, float cz, float rad, int c, int c2, int light, int seg) {
        int rings = Math.max(3, seg / 2);
        for (int i = 0; i < rings; i++) {
            double t0 = Math.PI * i / rings - Math.PI / 2, t1 = Math.PI * (i + 1) / rings - Math.PI / 2;
            int col = (i >= rings / 2) ? c : c2;
            float k = 0.65F + 0.35F * (float) Math.sin((t0 + t1) / 2 + Math.PI / 2) * 0.5F + 0.2F * (i / (float) rings);
            int cc = shade(col, Math.min(1.15F, k + 0.2F));
            for (int j = 0; j < seg; j++) {
                double f0 = Math.PI * 2 * j / seg, f1 = Math.PI * 2 * (j + 1) / seg;
                float[][] pt = {{(float) (Math.cos(t0) * Math.cos(f0)), (float) Math.sin(t0), (float) (Math.cos(t0) * Math.sin(f0))},
                        {(float) (Math.cos(t0) * Math.cos(f1)), (float) Math.sin(t0), (float) (Math.cos(t0) * Math.sin(f1))},
                        {(float) (Math.cos(t1) * Math.cos(f1)), (float) Math.sin(t1), (float) (Math.cos(t1) * Math.sin(f1))},
                        {(float) (Math.cos(t1) * Math.cos(f0)), (float) Math.sin(t1), (float) (Math.cos(t1) * Math.sin(f0))}};
                for (int m = 3; m >= 0; m--) {   // al revés: así la cara queda hacia afuera
                    float[] q = pt[m];
                    v(vb, p, cx + q[0] * rad, cy + q[1] * rad, cz + q[2] * rad, cc, 0.5F, 0.5F, light, q[0], q[1], q[2]);
                }
            }
        }
    }

    /** Disco acostado (una moneda): cara de arriba y canto. */
    static void coin(VB vb, PoseStack.Pose p, float cx, float cy, float cz, float rad, float thick, int face, int edge, int light, int seg) {
        for (int j = 0; j < seg; j++) {
            double f0 = Math.PI * 2 * j / seg, f1 = Math.PI * 2 * (j + 1) / seg;
            float ax = cx + rad * (float) Math.cos(f0), az = cz + rad * (float) Math.sin(f0);
            float bx = cx + rad * (float) Math.cos(f1), bz = cz + rad * (float) Math.sin(f1);
            v(vb, p, cx, cy + thick, cz, face, 0.5F, 0.5F, light, 0, 1, 0);
            v(vb, p, bx, cy + thick, bz, face, 0.5F, 0.5F, light, 0, 1, 0);
            v(vb, p, ax, cy + thick, az, face, 0.5F, 0.5F, light, 0, 1, 0);
            v(vb, p, cx, cy + thick, cz, face, 0.5F, 0.5F, light, 0, 1, 0);
            float nx = (float) Math.cos((f0 + f1) / 2), nz = (float) Math.sin((f0 + f1) / 2);
            v(vb, p, ax, cy, az, edge, 0.5F, 0.5F, light, nx, 0, nz);
            v(vb, p, ax, cy + thick, az, edge, 0.5F, 0.5F, light, nx, 0, nz);
            v(vb, p, bx, cy + thick, bz, edge, 0.5F, 0.5F, light, nx, 0, nz);
            v(vb, p, bx, cy, bz, edge, 0.5F, 0.5F, light, nx, 0, nz);
        }
    }

    /**
     * Moneda de metal con la textura de moneda (la cara usa el círculo de la textura; el canto, la orilla estriada, con sombras
     * alternadas). Centrada en el origen, acostada (cara hacia +y); se gira con la pose antes de llamar.
     */
    static void coinTex(VB vb, PoseStack.Pose p, float rad, float thick, int tint, int light, int seg) {
        float h = thick / 2;
        int under = shade(tint, 0.55F);
        for (int j = 0; j < seg; j++) {
            double f0 = Math.PI * 2 * j / seg, f1 = Math.PI * 2 * (j + 1) / seg;
            float c0 = (float) Math.cos(f0), s0 = (float) Math.sin(f0), c1 = (float) Math.cos(f1), s1 = (float) Math.sin(f1);
            float ax = rad * c0, az = rad * s0, bx = rad * c1, bz = rad * s1;
            // cara de arriba (u, v del círculo de la textura)
            v(vb, p, 0, h, 0, tint, 0.5F, 0.5F, light, 0, 1, 0);
            v(vb, p, bx, h, bz, tint, 0.5F + 0.5F * c1, 0.5F + 0.5F * s1, light, 0, 1, 0);
            v(vb, p, ax, h, az, tint, 0.5F + 0.5F * c0, 0.5F + 0.5F * s0, light, 0, 1, 0);
            v(vb, p, 0, h, 0, tint, 0.5F, 0.5F, light, 0, 1, 0);
            // cara de abajo
            v(vb, p, 0, -h, 0, under, 0.5F, 0.5F, light, 0, -1, 0);
            v(vb, p, ax, -h, az, under, 0.5F + 0.5F * c0, 0.5F + 0.5F * s0, light, 0, -1, 0);
            v(vb, p, bx, -h, bz, under, 0.5F + 0.5F * c1, 0.5F + 0.5F * s1, light, 0, -1, 0);
            v(vb, p, 0, -h, 0, under, 0.5F, 0.5F, light, 0, -1, 0);
            // canto estriado
            int e = shade(tint, j % 2 == 0 ? 0.85F : 0.62F);
            float nx = (float) Math.cos((f0 + f1) / 2), nz = (float) Math.sin((f0 + f1) / 2);
            float eu = 0.5F + 0.47F * nx, ev = 0.5F + 0.47F * nz;
            v(vb, p, ax, -h, az, e, eu, ev, light, nx, 0, nz);
            v(vb, p, ax, h, az, e, eu, ev, light, nx, 0, nz);
            v(vb, p, bx, h, bz, e, eu, ev, light, nx, 0, nz);
            v(vb, p, bx, -h, bz, e, eu, ev, light, nx, 0, nz);
        }
    }

    /** Disco parado que mira al frente (botones, perillas, bolitas planas). */
    static void discFront(VB vb, PoseStack.Pose p, float cx, float cy, float z, float rad, int c, int light, int seg) {
        for (int j = 0; j < seg; j++) {
            double f0 = Math.PI * 2 * j / seg, f1 = Math.PI * 2 * (j + 1) / seg;
            v(vb, p, cx, cy, z, c, 0.5F, 0.5F, light, 0, 0, 1);
            v(vb, p, cx + rad * (float) Math.cos(f0), cy + rad * (float) Math.sin(f0), z, c, 0.5F, 0.5F, light, 0, 0, 1);
            v(vb, p, cx + rad * (float) Math.cos(f1), cy + rad * (float) Math.sin(f1), z, c, 0.5F, 0.5F, light, 0, 0, 1);
            v(vb, p, cx, cy, z, c, 0.5F, 0.5F, light, 0, 0, 1);
        }
    }

    /** Segmento grueso de un punto a otro (cable, varilla) hecho con una caja estirada. */
    static void rod(VB vb, PoseStack p, float x0, float y0, float z0, float x1, float y1, float z1, float w, int c, int light) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) {
            return;
        }
        p.pushPose();
        p.translate(x0, y0, z0);
        // apuntar el eje y hacia (dx, dy, dz)
        org.joml.Vector3f from = new org.joml.Vector3f(0, 1, 0);
        org.joml.Vector3f to = new org.joml.Vector3f(dx / len, dy / len, dz / len);
        org.joml.Quaternionf q = new org.joml.Quaternionf().rotationTo(from, to);
        p.last().pose().rotate(q);
        p.last().normal().rotate(q);
        box(vb, p.last(), -w / 2, 0, -w / 2, w / 2, len, w / 2, c, light);
        p.popPose();
    }
}
