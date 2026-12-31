package com.cajitamusical.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;

/**
 * Una persona con su skin (64 x 64), con codos y rodillas. Se dibuja en la postura exacta que se le pide, sin pasar por la física ni por los
 * ticks del juego: por eso no tiembla. Mide 32 dieciseisavos (como un jugador); el frente mira hacia +Z.
 */
final class Muneco {
    final Imagenes.Skin skin;
    final boolean delgado;

    Muneco(Imagenes.Skin skin, boolean delgado) {
        this.skin = skin;
        this.delgado = delgado;
    }

    private VertexConsumer v;
    private PoseStack ps;
    private int luz;

    private void rot(float x, float y, float z) {
        ps.mulPose(new Quaternionf().rotationZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x)));
    }

    /** Con la pila puesta en los pies, a escala de bloques. */
    void dibujar(PoseStack pila, MultiBufferSource buf, Postura p, int luz) {
        ps = pila;
        this.luz = luz;
        v = buf.getBuffer(RenderType.entityCutoutNoCull(skin.rl()));
        ps.pushPose();
        // un jugador mide 1.8 bloques y su modelo 32/16: Minecraft lo encoge a 0.9375
        ps.scale(0.9375F / 16, 0.9375F / 16, 0.9375F / 16);
        ps.translate(p.lado, -p.baja, 0);
        // piernas (de la cadera hacia abajo)
        pierna(false, p.pdX, p.pdZ, p.rodD, p);
        pierna(true, p.piX, p.piZ, p.rodI, p);
        ps.pushPose();
        ps.translate(0, 12, 0);
        rot(p.troncoX, p.troncoY, p.troncoZ);
        ps.translate(0, -12, 0);
        caja(16, 16, 8, 12, 4, 0, 12, -4, 12, -2, 0);
        caja(16, 32, 8, 12, 4, 0, 12, -4, 12, -2, 0.25F);
        brazo(false, p.bdX, p.bdY, p.bdZ, p.codoD);
        brazo(true, p.biX, p.biY, p.biZ, p.codoI);
        ps.pushPose();
        ps.translate(0, 24, 0);
        rot(p.cabezaX, p.cabezaY, p.cabezaZ);
        caja(0, 0, 8, 8, 8, 0, 8, -4, 0, -4, 0);
        caja(32, 0, 8, 8, 8, 0, 8, -4, 0, -4, 0.5F);
        if (p.parpado > 0.5F) {
            parpados();
        }
        ps.popPose();
        ps.popPose();
        ps.popPose();
    }

    private void parpados() {
        for (int i = 0; i < 8; i++) {
            if (skin.ojo()[i]) {
                float u = (8 + i + 0.5F) / 64, w = (8 + 6.5F) / 64, z = 4.03F;
                punto(-4 + i, 4, z, u, w, 0, 0, 1);
                punto(-3 + i, 4, z, u, w, 0, 0, 1);
                punto(-3 + i, 2, z, u, w, 0, 0, 1);
                punto(-4 + i, 2, z, u, w, 0, 0, 1);
            }
        }
    }

    private void pierna(boolean izq, float x, float z, float rodilla, Postura p) {
        ps.pushPose();
        ps.translate(izq ? 2 : -2, 12, 0);
        rot(-x, 0, izq ? z : -z);
        int u = izq ? 16 : 0, w = izq ? 48 : 16, u2 = 0, w2 = izq ? 48 : 32;
        caja(u, w, 4, 12, 4, 0, 6, -2, -6, -2, 0);
        caja(u2, w2, 4, 12, 4, 0, 6, -2, -6, -2, 0.25F);
        ps.translate(0, -6, 0);
        // la rodilla dobla hacia atrás, con el eje un poco adelante para que no se abra
        ps.translate(0, 0, rodilla > 0 ? 1 : 0);
        rot(rodilla, 0, 0);
        ps.translate(0, 0, rodilla > 0 ? -1 : 0);
        caja(u, w, 4, 12, 4, 6, 12, -2, -6, -2, -0.01F);
        caja(u2, w2, 4, 12, 4, 6, 12, -2, -6, -2, 0.24F);
        ps.popPose();
    }

    private void brazo(boolean izq, float x, float y, float z, float codo) {
        int an = delgado ? 3 : 4;
        ps.pushPose();
        ps.translate(izq ? 5 : -5, 22, 0);
        rot(-x, izq ? -y : y, izq ? z : -z);
        float x0 = izq ? -1 : 1 - an;
        int u = izq ? 32 : 40, w = izq ? 48 : 16, u2 = izq ? 48 : 40, w2 = izq ? 48 : 32;
        caja(u, w, an, 12, 4, 0, 6, x0, -4, -2, 0);
        caja(u2, w2, an, 12, 4, 0, 6, x0, -4, -2, 0.25F);
        ps.translate(0, -4, codo > 0 ? -1 : 0);
        rot(-codo, 0, 0);
        ps.translate(0, 0, codo > 0 ? 1 : 0);
        caja(u, w, an, 12, 4, 6, 12, x0, -6, -2, -0.01F);
        caja(u2, w2, an, 12, 4, 6, 12, x0, -6, -2, 0.24F);
        ps.popPose();
    }

    /**
     * Un pedazo de la skin: la caja completa mide (w, h, d) y empieza en (tu, tv); de lo alto solo va de {@code a} a {@code b} (contado desde
     * arriba). (x, y, z) es la esquina de abajo del pedazo.
     */
    private void caja(int tu, int tv, int w, int h, int d, int a, int b, float x, float y, float z, float i) {
        float x0 = x - i, x1 = x + w + i, z0 = z - i, z1 = z + d + i, y0 = y - (b == h ? i : 0), y1 = y + (b - a) + (a == 0 ? i : 0);
        float va = tv + d + a, vb = tv + d + b;
        // derecha (-x), frente (+z), izquierda (+x), atrás (-z)
        cara(x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, tu, va, tu + d, vb, -1, 0, 0);
        cara(x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, tu + d, va, tu + d + w, vb, 0, 0, 1);
        cara(x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, tu + d + w, va, tu + d + w + d, vb, 1, 0, 0);
        cara(x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, tu + d + w + d, va, tu + 2 * d + 2 * w, vb, 0, 0, -1);
        if (a == 0) {
            cara(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, tu + d, tv, tu + d + w, tv + d, 0, 1, 0);
        } else if (i < 0.1F) {
            cara(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, tu + d, va, tu + d + w, va + 1, 0, 1, 0);
        }
        if (b == h) {
            cara(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, tu + d + w, tv, tu + d + w + w, tv + d, 0, -1, 0);
        } else if (i < 0.1F) {
            cara(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, tu + d, vb - 1, tu + d + w, vb, 0, -1, 0);
        }
    }

    private void cara(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1,
            float nx, float ny, float nz) {
        float e = 0.02F;
        u0 = (u0 + e) / 64;
        v0 = (v0 + e) / 64;
        u1 = (u1 - e) / 64;
        v1 = (v1 - e) / 64;
        punto(ax, ay, az, u0, v0, nx, ny, nz);
        punto(bx, by, bz, u1, v0, nx, ny, nz);
        punto(cx, cy, cz, u1, v1, nx, ny, nz);
        punto(dx, dy, dz, u0, v1, nx, ny, nz);
    }

    private void punto(float x, float y, float z, float u, float w, float nx, float ny, float nz) {
        v.vertex(ps.last().pose(), x, y, z).color(1F, 1F, 1F, 1F).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(ps.last().normal(), nx, ny, nz).endVertex();
    }
}
