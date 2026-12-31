package com.cajitamusical.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Quaternionf;

import static com.cajitamusical.client.Malla.*;

/** La mascota: un perrito de orejas caídas (o un gatito). El frente mira hacia +Z. */
final class Perro {
    /** Color del pelo, de las manchas (orejas, lomo) y del pecho y las patas. */
    float[] pelo = {0.80F, 0.52F, 0.28F}, mancha = {0.45F, 0.26F, 0.14F}, pecho = {1.0F, 0.95F, 0.86F};
    boolean gato;

    /** Fase del trote (1 = un ciclo), qué tanto corre, qué tan sentado está (0..1), la cola (segundos), cabeza y lengua. */
    float fase, corre, sentado, t, cabezaY, cabezaX, cabezaZ, lengua, ladeo, alegria = 1;

    /** "perro cafe", "gato gris"... */
    static Perro de(String s) {
        Perro p = new Perro();
        p.gato = s.contains("gat");
        if (s.contains("negr")) {
            p.pelo = new float[]{0.20F, 0.18F, 0.19F};
            p.mancha = new float[]{0.12F, 0.11F, 0.12F};
        } else if (s.contains("blanc")) {
            p.pelo = new float[]{0.97F, 0.94F, 0.89F};
            p.mancha = new float[]{0.86F, 0.72F, 0.55F};
        } else if (s.contains("gris")) {
            p.pelo = new float[]{0.58F, 0.58F, 0.62F};
            p.mancha = new float[]{0.38F, 0.38F, 0.42F};
        } else if (s.contains("dorad") || s.contains("naranj")) {
            p.pelo = new float[]{0.95F, 0.68F, 0.34F};
            p.mancha = new float[]{0.82F, 0.48F, 0.20F};
        }
        return p;
    }

    private Malla m;
    private PoseStack ps;

    private Malla c(float[] k) {
        return m.color(k[0], k[1], k[2]);
    }

    private void rot(double x, double y, double z) {
        ps.mulPose(new Quaternionf().rotationZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x)));
    }

    private void ir(double x, double y, double z) {
        ps.translate(x / 16, y / 16, z / 16);
    }

    void dibujar(PoseStack pila, MultiBufferSource buf, int luz) {
        ps = pila;
        m = new Malla(buf.getBuffer(tipo()), ps, luz);
        double f = fase * Math.PI * 2, bota = corre * (0.9 + 0.9 * Math.sin(f * 2 + 0.6)), s = sentado;
        ps.pushPose();
        ps.mulPose(new Quaternionf().rotationZ((float) Math.toRadians(ladeo)));
        ir(0, bota, 0);
        // el tronco gira sobre la cadera al sentarse
        ps.pushPose();
        ir(0, 5.2 - 2.6 * s, -3.0);
        rot(-38 * s + corre * 5 * Math.sin(f * 2), 0, 0);
        ir(0, -5.2, 3.0);
        c(pelo).cubo(TELA, -2.2F, 3.6F, -4.2F, 2.2F, 7.6F, 0.2F);
        c(pelo).cubo(TELA, -2.45F, 3.5F, 0, 2.45F, 8.0F, 4.0F);
        c(mancha).cubo(TELA, -1.9F, 7.55F, -3.6F, 1.9F, 7.85F, 1.2F);
        c(pecho).cubo(TELA, -1.9F, 3.3F, 0.6F, 1.9F, 7.0F, 4.25F);
        // la cola
        ps.pushPose();
        ir(0, 7.0, -4.0);
        double me = alegria * Math.sin(t * (17 - 3 * s)) * 34;
        rot(38 + 6 * Math.sin(t * 3), me, 0);
        c(pelo).cubo(TELA, -0.6F, -0.3F, -0.6F, 0.6F, gato ? 3.4F : 2.4F, 0.6F);
        ir(0, gato ? 3.2 : 2.2, 0);
        rot(-26, me * 0.5, 0);
        c(gato ? mancha : pecho).cubo(TELA, -0.55F, -0.2F, -0.55F, 0.55F, gato ? 2.6F : 2.0F, 0.55F);
        ps.popPose();
        // patas de adelante (al sentarse se quedan derechas)
        pata(-1.4F, 4.0F, 3.0F, corre * 46 * Math.sin(f) + 38 * s, corre * 40 * Math.max(0, Math.cos(f)), 4.0F + 1.9F * (float) s);
        pata(1.4F, 4.0F, 3.0F, corre * 46 * Math.sin(f + 0.9) + 38 * s, corre * 40 * Math.max(0, Math.cos(f + 0.9)), 4.0F + 1.9F * (float) s);
        // collar y plaquita
        m.color(0.80F, 0.16F, 0.22F).cubo(TELA, -2.1F, 6.6F, 2.6F, 2.1F, 7.5F, 4.75F);
        m.color(1, 1, 1).cubo(ORO, -0.45F, 5.8F, 4.6F, 0.45F, 6.7F, 4.95F);
        cabeza(f, s);
        ps.popPose();
        // patas de atrás
        if (s < 0.98) {
            pata(-1.5F, 4.0F, -3.0F, corre * 50 * Math.sin(f + 3.0) - 62 * s, corre * 34 * Math.max(0, Math.cos(f + 3.0)) + 30 * s, 4.0F);
            pata(1.5F, 4.0F, -3.0F, corre * 50 * Math.sin(f + 3.8) - 62 * s, corre * 34 * Math.max(0, Math.cos(f + 3.8)) + 30 * s, 4.0F);
        }
        if (s > 0.02) {
            for (int i = -1; i <= 1; i += 2) {
                ps.pushPose();
                float e = (float) s;
                ir(i * 2.1, 0, -3.2);
                ps.scale(e, e, e);
                c(pelo).cubo(TELA, -1.1F, 0.2F, -1.8F, 1.1F, 3.6F, 1.8F);
                c(pecho).cubo(TELA, -0.95F, 0, 0.6F, 0.95F, 1.3F, 3.6F);
                ps.popPose();
            }
        }
        ps.popPose();
        m.color(1, 1, 1);
    }

    private void pata(float x, float y, float z, double a, double rodilla, float largo) {
        ps.pushPose();
        ir(x, y, z);
        rot(-a, 0, 0);
        c(pelo).cubo(TELA, -0.85F, -largo * 0.55F, -0.85F, 0.85F, 0.9F, 0.85F);
        ir(0, -largo * 0.5, 0);
        rot(rodilla, 0, 0);
        c(pecho).cubo(TELA, -0.8F, -largo * 0.5F, -0.8F, 0.8F, 0.1F, 0.8F);
        c(pecho).cubo(TELA, -0.85F, -largo * 0.5F, -0.6F, 0.85F, -largo * 0.5F + 0.9F, 1.15F);
        ps.popPose();
    }

    private void cabeza(double f, double s) {
        ps.pushPose();
        ir(0, 8.0, 3.8);
        rot(38 * s + cabezaX - corre * 4 * Math.sin(f * 2), cabezaY, cabezaZ);
        c(pelo).cubo(TELA, -2.7F, -0.9F, -1.4F, 2.7F, 4.0F, 3.4F);
        // una franja clara en la frente y el hocico
        c(pecho).cubo(TELA, -0.7F, 1.4F, 3.38F, 0.7F, 4.05F, 3.52F);
        c(pecho).cubo(TELA, -1.5F, -0.85F, 3.3F, 1.5F, 1.35F, gato ? 4.1F : 5.4F);
        float h = gato ? 4.1F : 5.4F;
        m.color(0.13F, 0.10F, 0.11F).cubo(TELA, -0.6F, 0.65F, h - 0.15F, 0.6F, 1.5F, h + 0.25F);
        // ojos grandes con brillito
        for (int i = -1; i <= 1; i += 2) {
            m.color(0.10F, 0.08F, 0.09F).cubo(TELA, i * 1.75F - 0.55F, 1.35F, 3.36F, i * 1.75F + 0.55F, 2.65F, 3.56F);
            m.color(1, 1, 1).cubo(BLANCO, i * 1.75F - 0.05F, 2.1F, 3.5F, i * 1.75F + 0.35F, 2.5F, 3.62F);
        }
        // lengua
        if (lengua > 0.02F && !gato) {
            m.color(0.95F, 0.48F, 0.55F).cubo(TELA, -0.5F, -0.85F - 1.5F * lengua, 4.6F, 0.5F, -0.6F, 5.0F);
        }
        for (int i = -1; i <= 1; i += 2) {
            ps.pushPose();
            if (gato) {
                ir(i * 1.8, 3.9, 0.8);
                rot(0, 0, -i * 8);
                c(mancha).cubo(TELA, -0.9F, 0, -0.4F, 0.9F, 1.0F, 0.4F);
                c(mancha).cubo(TELA, -0.5F, 1.0F, -0.35F, 0.5F, 1.9F, 0.35F);
            } else {
                // orejas caídas que rebotan
                ir(i * 2.6, 3.9, 0.7);
                rot(0, 0, i * (10 + corre * (24 + 20 * Math.sin(f * 2)) + 3 * Math.sin(t * 2.3 + i)));
                c(mancha).cubo(TELA, i < 0 ? -0.7F : 0, -3.6F, -1.1F, i < 0 ? 0 : 0.7F, 0.25F, 1.1F);
            }
            ps.popPose();
        }
        ps.popPose();
    }
}
