package com.endupdate.client;

import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Cuadritos sueltos para los efectos: con luz propia, de dos caras, y tiras que siempre miran a la cámara. */
final class Pincel {
    static final int LLENA = 0xF000F0;
    private final VB v;
    private final PoseStack.Pose p;
    private final boolean dos;
    int r = 255, g = 255, b = 255, a = 255, luz = LLENA;

    /** @param suma si el pincel es de luz (ahí la fuerza va en el color, y en 1.20 cada cuadrito se dibuja por los dos lados) */
    Pincel(VB v, PoseStack.Pose p, boolean suma) {
        this.v = v;
        this.p = p;
        this.dos = suma && !Draw.LUZ_DOS_CARAS;
    }

    Pincel color(int rgb, float fuerza) {
        r = Math.min(255, (int) ((rgb >> 16 & 255) * fuerza));
        g = Math.min(255, (int) ((rgb >> 8 & 255) * fuerza));
        b = Math.min(255, (int) ((rgb & 255) * fuerza));
        return this;
    }

    Pincel alfa(float x) {
        a = Math.max(0, Math.min(255, (int) (x * 255)));
        return this;
    }

    private void punto(Vec3 q, float u, float w, Vec3 n) {
        v.v(p, (float) q.x, (float) q.y, (float) q.z, r, g, b, a, u, w, OverlayTexture.NO_OVERLAY, luz, (float) n.x, (float) n.y, (float) n.z);
    }

    /** Cuatro esquinas en orden; la textura va de (u0, v0) en la primera a (u1, v1) en la tercera. */
    void cuadro(Vec3 a0, Vec3 b0, Vec3 c0, Vec3 d0, float u0, float v0, float u1, float v1) {
        Vec3 n = b0.subtract(a0).cross(d0.subtract(a0));
        n = n.lengthSqr() < 1.0E-9 ? new Vec3(0, 1, 0) : n.normalize();
        punto(a0, u0, v0, n);
        punto(b0, u1, v0, n);
        punto(c0, u1, v1, n);
        punto(d0, u0, v1, n);
        if (dos) {
            Vec3 m = n.scale(-1);
            punto(d0, u0, v1, m);
            punto(c0, u1, v1, m);
            punto(b0, u1, v0, m);
            punto(a0, u0, v0, m);
        }
    }

    /** Cuatro esquinas de un piso: la textura queda pegada al suelo (un bloque de textura por bloque), sin estirarse. */
    void losa(Vec3 a0, Vec3 b0, Vec3 c0, Vec3 d0) {
        Vec3 n = new Vec3(0, 1, 0);
        for (Vec3 q : new Vec3[] {a0, b0, c0, d0}) {
            punto(q, (float) q.x, (float) q.z, n);
        }
    }

    /** Una tira entre dos puntos que siempre da la cara a la cámara. {@code cam}: la cámara, contada desde el mismo origen. */
    void tira(Vec3 a0, Vec3 b0, double ancho0, double ancho1, Vec3 cam, float v0, float v1) {
        Vec3 d = b0.subtract(a0), m = a0.add(b0).scale(0.5).subtract(cam), s = d.cross(m);
        s = s.lengthSqr() < 1.0E-9 ? new Vec3(1, 0, 0) : s.normalize();
        Vec3 x = s.scale(ancho0 / 2), y = s.scale(ancho1 / 2);
        cuadro(a0.subtract(x), a0.add(x), b0.add(y), b0.subtract(y), 0, v0, 1, v1);
    }

    /**
     * Una cinta por varios puntos, sin cortes en las esquinas (con tiras sueltas, en cada quiebre queda una rajita negra).
     * {@code ancho(k)} y {@code fuerza(k)}: de 0 al principio a 1 al final. Si la cinta da la vuelta completa, {@code cierra}.
     */
    void cinta(Vec3[] q, Vec3 cam, boolean cierra, int rgb, java.util.function.DoubleUnaryOperator ancho, java.util.function.DoubleUnaryOperator fuerza) {
        int n = q.length;
        Vec3 l0 = null;
        for (int i = 0; i < n; i++) {
            Vec3 antes = i > 0 ? q[i - 1] : cierra ? q[n - 2] : q[0], sigue = i < n - 1 ? q[i + 1] : cierra ? q[1] : q[n - 1];
            Vec3 s = sigue.subtract(antes).cross(q[i].subtract(cam)), a = q[i].subtract(antes), b = sigue.subtract(q[i]);
            // en una esquina cerrada la cinta se ensancha un poco, para no adelgazarse
            double gira = a.lengthSqr() < 1.0E-9 || b.lengthSqr() < 1.0E-9 ? 1 : Math.sqrt(Math.max(0.3, (1 + a.normalize().dot(b.normalize())) / 2));
            Vec3 l = (s.lengthSqr() < 1.0E-9 ? new Vec3(1, 0, 0) : s.normalize()).scale(ancho.applyAsDouble(i / (n - 1.0)) / 2 / gira);
            if (i > 0) {
                color(rgb, (float) fuerza.applyAsDouble((i - 0.5) / (n - 1.0)));
                cuadro(q[i - 1].subtract(l0), q[i - 1].add(l0), q[i].add(l), q[i].subtract(l), 0, 0.5F, 1, 0.5F);
            }
            l0 = l;
        }
    }

    /** Un cuadro que mira a la cámara, girado {@code giro}. */
    void frente(Vec3 c, double tam, float giro, Vec3 cam, float u0, float v0, float u1, float v1) {
        Vec3 n = cam.subtract(c);
        n = n.lengthSqr() < 1.0E-9 ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 x = new Vec3(0, 1, 0).cross(n);
        x = x.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : x.normalize();
        Vec3 y = n.cross(x);
        double co = Math.cos(giro) * tam / 2, se = Math.sin(giro) * tam / 2;
        Vec3 e = x.scale(co).add(y.scale(se)), f = y.scale(co).subtract(x.scale(se));
        cuadro(c.subtract(e).add(f), c.add(e).add(f), c.add(e).subtract(f), c.subtract(e).subtract(f), u0, v0, u1, v1);
    }

    /** Una llama parada en el piso que gira para dar la cara (solo de lado: no se acuesta al verla desde arriba). */
    void parado(Vec3 pie, double ancho, double alto, Vec3 cam, float u0, float v0, float u1, float v1) {
        Vec3 n = new Vec3(cam.x - pie.x, 0, cam.z - pie.z);
        n = n.lengthSqr() < 1.0E-9 ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 x = new Vec3(n.z, 0, -n.x).scale(ancho / 2), y = new Vec3(0, alto, 0);
        cuadro(pie.subtract(x).add(y), pie.add(x).add(y), pie.add(x), pie.subtract(x), u0, v0, u1, v1);
    }
}
