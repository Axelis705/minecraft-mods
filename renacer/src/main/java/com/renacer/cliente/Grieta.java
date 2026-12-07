package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.Renacer;
import com.renacer.altar.Ritual;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3f;

import java.util.Random;

/**
 * (Cliente) La grieta en el espacio: primero una línea de luz que parte el aire en zigzag, luego se abre y por dentro se ve otra dimensión
 * (el infinito, con estrellas que se mueven, como el portal del End pero en colores de alma). Sus orillas brillan y tiemblan, le salen
 * rayitos, flotan astillas de "cristal" del espacio roto y el aire alrededor se oscurece. Al final se cierra de golpe.
 *
 * <p>Se dibuja de frente a la cámara (gira solo en vertical), centrada sobre el altar.
 */
public final class Grieta {
    private Grieta() {
    }

    public static final float ALTO = 2.05F;
    /** Qué tan atrás del centro del altar queda (lejos de la cámara). */
    public static final float ATRAS = 0.32F;
    private static final ResourceLocation SOMBRA = new ResourceLocation(Renacer.MODID, "textures/efectos/sombra.png");
    private static final ResourceLocation FRAGMENTO = new ResourceLocation(Renacer.MODID, "textures/efectos/fragmento.png");
    private static final int FILAS = 28;

    /** Qué tan larga es (0..1). */
    public static float largo(float t) {
        return Ritual.frena(t, Ritual.GRIETA, Ritual.GRIETA + 16) * (t > Ritual.RENACE + 1 ? 0 : 1);
    }

    /** Qué tan abierta está (0..1): se abre, respira y se cierra de golpe. */
    public static float abierta(float t) {
        float abre = Ritual.entre(t, Ritual.ABRE, Ritual.ABRE + 24);
        float cierra = Ritual.lineal(t, Ritual.CIERRA, Ritual.RENACE - 1);
        float latido = 1 + 0.06F * MathHelper.sin(t * 0.45F);
        return Math.max(0, abre * (1 - cierra * cierra * cierra) * latido);
    }

    /** Giro (grados) para que la grieta dé la cara a la cámara que está en (cx, cz) respecto al altar. */
    public static float giro(double cx, double cz) {
        return (float) Math.toDegrees(Math.atan2(cx, cz));
    }

    public static void dibujar(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, double cx, double cz, long semilla) {
        float largo = largo(t);
        if (largo <= 0) {
            // ya se cerró: queda la cicatriz de luz un momento y las astillas salen volando
            cicatriz(ms, buf, t, cx, cz);
            astillas(ms, buf, cam, t, semilla, 0);
            return;
        }
        float abierta = abierta(t);
        float alto = 4.1F * largo;
        float ancho = 1.3F * abierta;
        // la forma: filas de arriba a abajo, cada una con su orilla izquierda y derecha (en zigzag, como algo roto)
        float[] ys = new float[FILAS + 1], izq = new float[FILAS + 1], der = new float[FILAS + 1], cen = new float[FILAS + 1];
        Random r = new Random(semilla);
        for (int k = 0; k <= FILAS; k++) {
            float f = k / (float) FILAS;
            float lente = (float) Math.pow(Math.max(0, 1 - Math.pow(2 * f - 1, 2)), 0.7);
            float zig = (k % 2 == 0 ? 1 : -1) * (0.05F + r.nextFloat() * 0.13F);
            float jl = r.nextFloat(), jr = r.nextFloat();
            cen[k] = zig * (1 - 0.4F * abierta) + 0.015F * MathHelper.sin(t * 0.35F + k * 1.3F);
            float w = ancho * lente * (1 + 0.07F * MathHelper.sin(t * 0.6F + k * 0.9F));
            ys[k] = (f - 0.5F) * alto;
            izq[k] = cen[k] - w * (0.55F + 0.45F * jl);
            der[k] = cen[k] + w * (0.55F + 0.45F * jr);
        }
        ms.pushPose();
        ms.translate(0, ALTO, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(giro(cx, cz)));
        ms.translate(0, 0, -ATRAS);
        // el aire alrededor se oscurece
        if (abierta > 0.02F) {
            IVertexBuilder sombra = buf.getBuffer(RenderType.entityTranslucent(SOMBRA));
            float s = 2.6F * (0.35F + 0.65F * abierta) * largo;
            cuadro(ms, sombra, -s, -s * 1.35F, s, s * 1.35F, -0.05F, 0, 0, 0, Math.min(1F, 0.85F * abierta));
        }
        // por dentro: la otra dimensión (las capas del portal del End, en colores de alma)
        if (abierta > 0.01F) {
            Random c = new Random(31100L);
            for (int capa = 0; capa < 15; capa++) {
                float brillo = capa == 0 ? 0.15F : 2.0F / (18 - capa);
                float rr = (c.nextFloat() * 0.5F + 0.1F) * brillo, gg = (c.nextFloat() * 0.5F + 0.4F) * brillo, bb = (c.nextFloat() * 0.5F + 0.5F) * brillo;
                // más violeta y cian que el End, y más brillante (que se note el infinito)
                float mas = capa == 0 ? 1F : 2.1F;
                rr = Math.min(1, (rr * 1.35F + 0.02F) * mas);
                gg = Math.min(1, gg * 0.95F * mas);
                bb = Math.min(1, bb * 1.15F * mas);
                IVertexBuilder vb = buf.getBuffer(RenderType.endPortal(capa + 1));
                Matrix4f m = ms.last().pose();
                for (int k = 0; k < FILAS; k++) {
                    vacio(vb, m, izq[k], ys[k], der[k], ys[k], der[k + 1], ys[k + 1], izq[k + 1], ys[k + 1], rr, gg, bb);
                }
            }
        }
        // estrellas que vienen del fondo del infinito hacia ti (crecen y se abren desde el centro)
        if (abierta > 0.05F) {
            IVertexBuilder est = Pincel.luz(buf, Pincel.CHISPA);
            Random re = new Random(semilla ^ 0xA11CE);
            for (int i = 0; i < 34; i++) {
                float fase = re.nextFloat(), vel = 0.012F + re.nextFloat() * 0.02F;
                float ang = re.nextFloat() * 6.2832F;
                float p = (t * vel + fase) % 1F;
                float d = p * p;
                float fy = 0.5F + 0.5F * MathHelper.sin(ang) * d * 0.95F;
                int k = Math.min(FILAS - 1, Math.max(0, (int) (fy * FILAS)));
                float mitad = (der[k] - izq[k]) * 0.5F, centro = (der[k] + izq[k]) * 0.5F;
                float x = centro + MathHelper.cos(ang) * d * mitad * 0.9F;
                float y = (fy - 0.5F) * alto;
                float tam = (0.05F + 0.22F * d) * (0.6F + re.nextFloat() * 0.8F);
                float f = Math.min(1F, p * 4F) * (1 - p) * 1.6F * abierta;
                boolean violeta = re.nextInt(3) == 0;
                cuadroLuz(ms, est, x - tam, y - tam, x + tam, y + tam, 0.006F, (violeta ? 0.8F : 0.55F) * f, (violeta ? 0.45F : 0.9F) * f, f);
            }
        }
        // las orillas que brillan (una ancha violeta y una delgada blanca), o la línea de luz cuando apenas se agrieta
        IVertexBuilder luz = Pincel.luz(buf, Pincel.RAYO);
        float tiembla = 0.85F + 0.15F * MathHelper.sin(t * 1.7F) * MathHelper.sin(t * 0.9F + 1);
        float fuerte = Math.max(0.35F, 1 - abierta * 0.4F) * tiembla;
        float cerrando = Ritual.lineal(t, Ritual.CIERRA, Ritual.RENACE);
        fuerte *= 1 + 1.5F * cerrando;
        for (int k = 0; k < FILAS; k++) {
            if (abierta < 0.04F) {
                tira(ms, luz, cen[k], ys[k], cen[k + 1], ys[k + 1], 0.16F, 0.45F * fuerte, 0.3F * fuerte, 0.85F * fuerte);
                tira(ms, luz, cen[k], ys[k], cen[k + 1], ys[k + 1], 0.06F, fuerte, fuerte, fuerte);
            } else {
                tira(ms, luz, izq[k], ys[k], izq[k + 1], ys[k + 1], 0.2F, 0.4F * fuerte, 0.22F * fuerte, 0.8F * fuerte);
                tira(ms, luz, der[k], ys[k], der[k + 1], ys[k + 1], 0.2F, 0.4F * fuerte, 0.22F * fuerte, 0.8F * fuerte);
                tira(ms, luz, izq[k], ys[k], izq[k + 1], ys[k + 1], 0.07F, 0.75F * fuerte, 0.95F * fuerte, fuerte);
                tira(ms, luz, der[k], ys[k], der[k + 1], ys[k + 1], 0.07F, 0.75F * fuerte, 0.95F * fuerte, fuerte);
            }
        }
        // rayitos que le salen de las orillas (cambian cada 2 ticks)
        if (t < Ritual.RENACE - 2) {
            Random rr = new Random(semilla * 31 + (long) (t / 2));
            int n = abierta < 0.04F ? 4 : 7;
            for (int i = 0; i < n; i++) {
                int k = rr.nextInt(FILAS);
                boolean lado = rr.nextBoolean();
                float x = abierta < 0.04F ? cen[k] : (lado ? der[k] : izq[k]);
                float y = ys[k];
                float dir = lado ? 1 : -1;
                float f = (0.5F + rr.nextFloat() * 0.5F) * tiembla;
                for (int s = 0; s < 6; s++) {
                    float nx = x + dir * (0.08F + rr.nextFloat() * 0.18F), ny = y + (rr.nextFloat() - 0.5F) * 0.3F;
                    float a = f * (1 - s / 6F);
                    tira(ms, luz, x, y, nx, ny, 0.045F, 0.55F * a, 0.8F * a, a);
                    x = nx;
                    y = ny;
                }
            }
        }
        // halo violeta alrededor
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float h = (0.3F + 0.7F * abierta) * largo * tiembla;
        cuadroLuz(ms, halo, -2.4F * h, -3F * h, 2.4F * h, 3F * h, 0.05F, 0.28F * h, 0.12F * h, 0.45F * h);
        ms.popPose();
        astillas(ms, buf, cam, t, semilla, abierta);
    }

    /** Donde estuvo la grieta queda una raya de luz que se encoge y se apaga. */
    private static void cicatriz(MatrixStack ms, IRenderTypeBuffer buf, float t, double cx, double cz) {
        float p = Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 26);
        if (p <= 0 || p >= 1) {
            return;
        }
        float f = (1 - p) * (1 - p);
        float alto = 4.1F * (1 - p * 0.85F);
        ms.pushPose();
        ms.translate(0, ALTO, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(giro(cx, cz)));
        ms.translate(0, 0, -ATRAS);
        IVertexBuilder luz = Pincel.luz(buf, Pincel.RAYO);
        tira(ms, luz, 0, -alto / 2, 0, alto / 2, 0.35F * (1 - p), 0.5F * f, 0.3F * f, 0.9F * f);
        tira(ms, luz, 0, -alto / 2, 0, alto / 2, 0.1F, f, f, f);
        ms.popPose();
    }

    /** Astillas del espacio roto que salen despacio de la grieta y giran. */
    private static void astillas(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, long semilla, float abierta) {
        if (t < Ritual.ABRE || t > Ritual.RENACE + 25) {
            return;
        }
        IVertexBuilder vb = Pincel.luz(buf, FRAGMENTO);
        Random r = new Random(semilla ^ 0x5EED);
        float sale = t - Ritual.ABRE;
        float apaga = 1 - Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 25);
        // al renacer salen disparadas
        float empuje = 1 + 6F * Ritual.frena(t, Ritual.RENACE, Ritual.RENACE + 20);
        for (int i = 0; i < 26; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            float vel = 0.006F + r.nextFloat() * 0.012F;
            float dist = 0.4F + sale * vel * empuje;
            float y = (r.nextFloat() - 0.5F) * 3.2F + sale * (r.nextFloat() - 0.5F) * 0.006F;
            float tam = 0.18F + r.nextFloat() * 0.3F;
            float giro = r.nextFloat() * 360 + t * (r.nextFloat() - 0.5F) * 9;
            float f = Math.min(1, sale / 10F) * apaga * (0.5F + 0.5F * abierta);
            boolean violeta = r.nextInt(3) == 0;
            Pincel.cartel(ms, vb, cam, Math.cos(a) * dist, ALTO + y, Math.sin(a) * dist, tam, giro, (violeta ? 0.7F : 0.45F) * f, (violeta ? 0.35F : 0.85F) * f,
                    f);
        }
    }

    // ------------------------------------------------------------------ piezas

    private static void vacio(IVertexBuilder vb, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float r, float g,
            float b) {
        vb.vertex(m, x0, y0, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x1, y1, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x2, y2, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x3, y3, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x3, y3, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x2, y2, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x1, y1, 0).color(r, g, b, 1F).endVertex();
        vb.vertex(m, x0, y0, 0).color(r, g, b, 1F).endVertex();
    }

    /** Una tira de luz de (x0,y0) a (x1,y1), de ancho e (la textura del rayo va de lado a lado). */
    static void tira(MatrixStack ms, IVertexBuilder vb, float x0, float y0, float x1, float y1, float e, float r, float g, float b) {
        float dx = x1 - x0, dy = y1 - y0;
        float l = MathHelper.sqrt(dx * dx + dy * dy);
        if (l < 1e-4F) {
            return;
        }
        float nx = -dy / l * e, ny = dx / l * e;
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        Pincel.v(vb, m, n, x0 - nx, y0 - ny, 0.01F, 0, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x0 + nx, y0 + ny, 0.01F, 1, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x1 + nx, y1 + ny, 0.01F, 1, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x1 - nx, y1 - ny, 0.01F, 0, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x1 - nx, y1 - ny, 0.01F, 0, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x1 + nx, y1 + ny, 0.01F, 1, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x0 + nx, y0 + ny, 0.01F, 1, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x0 - nx, y0 - ny, 0.01F, 0, 0, r, g, b, 1);
    }

    private static void cuadro(MatrixStack ms, IVertexBuilder vb, float x0, float y0, float x1, float y1, float z, float r, float g, float b, float a) {
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        int luz = Pincel.LUZ;
        vb.vertex(m, x0, y0, z).color(r, g, b, a).uv(0, 1).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 0, 1)
                .endVertex();
        vb.vertex(m, x1, y0, z).color(r, g, b, a).uv(1, 1).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 0, 1)
                .endVertex();
        vb.vertex(m, x1, y1, z).color(r, g, b, a).uv(1, 0).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 0, 1)
                .endVertex();
        vb.vertex(m, x0, y1, z).color(r, g, b, a).uv(0, 0).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 0, 1)
                .endVertex();
    }

    private static void cuadroLuz(MatrixStack ms, IVertexBuilder vb, float x0, float y0, float x1, float y1, float z, float r, float g, float b) {
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        Pincel.v(vb, m, n, x0, y0, z, 0, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x1, y0, z, 1, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x1, y1, z, 1, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x0, y1, z, 0, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x0, y1, z, 0, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x1, y1, z, 1, 0, r, g, b, 1);
        Pincel.v(vb, m, n, x1, y0, z, 1, 1, r, g, b, 1);
        Pincel.v(vb, m, n, x0, y0, z, 0, 1, r, g, b, 1);
    }
}
