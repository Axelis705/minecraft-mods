package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.Renacer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3f;

/**
 * (Cliente) La reliquia en 3D cuando flota (sobre el cuerpo y en el altar): un cristal de alma de ocho caras que late de luz, dentro de dos
 * aros de oro que giran cruzados, con una chispa en el centro.
 */
public final class Reliquia3D {
    private Reliquia3D() {
    }

    private static final ResourceLocation ORO = new ResourceLocation(Renacer.MODID, "textures/block/altar_oro.png");

    /** Dibuja la reliquia centrada en el origen. {@code brillo}: 0..1 qué tanto resplandece. */
    public static void dibujar(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, float escala, float brillo) {
        ms.pushPose();
        ms.scale(escala, escala, escala);
        float late = 0.8F + 0.2F * MathHelper.sin(t * 0.18F);
        // los aros de oro (cruzados, giran a distinta velocidad)
        IVertexBuilder oro = buf.getBuffer(RenderType.entityCutoutNoCull(ORO));
        ms.pushPose();
        ms.mulPose(Vector3f.YP.rotationDegrees(t * 2.2F));
        aro(ms, oro, 0.34F, 0.028F);
        ms.mulPose(Vector3f.YP.rotationDegrees(90));
        ms.mulPose(Vector3f.ZP.rotationDegrees(MathHelper.sin(t * 0.05F) * 20));
        aro(ms, oro, 0.30F, 0.022F);
        ms.popPose();
        // el cristal
        ms.pushPose();
        ms.mulPose(Vector3f.YP.rotationDegrees(-t * 3.1F));
        IVertexBuilder cristal = buf.getBuffer(RenderType.entityTranslucent(Pincel.BLANCO));
        octaedro(ms, cristal, 0.25F, 0.14F, 0.35F, 0.85F, 0.95F, 0.78F, Pincel.LUZ);
        IVertexBuilder luz = buf.getBuffer(RenderType.eyes(Pincel.BLANCO));
        float b = (0.35F + 0.65F * brillo) * late;
        octaedro(ms, luz, 0.22F, 0.12F, 0.20F * b, 0.65F * b, 0.75F * b, 1F, Pincel.LUZ);
        ms.popPose();
        // chispa del centro y halo
        IVertexBuilder chispa = Pincel.luz(buf, Pincel.CHISPA);
        Pincel.cartel(ms, chispa, cam, 0, 0, 0, 0.55F * late, t * 5F, 0.7F * b, 0.95F * b, b);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        Pincel.cartel(ms, halo, cam, 0, 0, 0, 1.3F * late, 0, 0.12F * b, 0.42F * b, 0.5F * b);
        ms.popPose();
    }

    private static void v(IVertexBuilder vb, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float w, float r, float g, float b, float a,
            int luz) {
        vb.vertex(m, x, y, z).color(Pincel.c(r), Pincel.c(g), Pincel.c(b), Pincel.c(a)).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, 0, 1, 0).endVertex();
    }

    /** Un cristal de ocho caras (punta arriba y abajo de alto h, ancho w). */
    private static void octaedro(MatrixStack ms, IVertexBuilder vb, float h, float w, float r, float g, float b, float a, int luz) {
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        float[][] lado = {{w, 0, 0}, {0, 0, w}, {-w, 0, 0}, {0, 0, -w}};
        for (int k = 0; k < 4; k++) {
            float[] p = lado[k], q = lado[(k + 1) % 4];
            // cara de arriba y de abajo (cada triángulo como cuadro con un vértice repetido), un poco más oscuras las de abajo
            float s = 0.85F + 0.15F * (k % 2);
            v(vb, m, n, 0, h, 0, 0.5F, 0, r * s, g * s, b * s, a, luz);
            v(vb, m, n, p[0], p[1], p[2], 0, 1, r * s, g * s, b * s, a, luz);
            v(vb, m, n, q[0], q[1], q[2], 1, 1, r * s, g * s, b * s, a, luz);
            v(vb, m, n, q[0], q[1], q[2], 1, 1, r * s, g * s, b * s, a, luz);
            float d = s * 0.7F;
            v(vb, m, n, 0, -h, 0, 0.5F, 0, r * d, g * d, b * d, a, luz);
            v(vb, m, n, q[0], q[1], q[2], 1, 1, r * d, g * d, b * d, a, luz);
            v(vb, m, n, p[0], p[1], p[2], 0, 1, r * d, g * d, b * d, a, luz);
            v(vb, m, n, p[0], p[1], p[2], 0, 1, r * d, g * d, b * d, a, luz);
        }
    }

    /** Un aro en el plano XY (radio r, grosor e), de 20 tramos con cuatro caras cada uno. */
    private static void aro(MatrixStack ms, IVertexBuilder vb, float r, float e) {
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        int tramos = 20;
        for (int i = 0; i < tramos; i++) {
            double a0 = i * Math.PI * 2 / tramos, a1 = (i + 1) * Math.PI * 2 / tramos;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float ri = r - e, ro = r + e;
            float u0 = (i % 4) / 4F, u1 = u0 + 0.25F;
            // frente y vuelta (z = ±e)
            for (float z : new float[] {e, -e}) {
                v(vb, m, n, c0 * ri, s0 * ri, z, u0, 0.2F, 1, 1, 1, 1, Pincel.LUZ);
                v(vb, m, n, c1 * ri, s1 * ri, z, u1, 0.2F, 1, 1, 1, 1, Pincel.LUZ);
                v(vb, m, n, c1 * ro, s1 * ro, z, u1, 0.4F, 1, 1, 1, 1, Pincel.LUZ);
                v(vb, m, n, c0 * ro, s0 * ro, z, u0, 0.4F, 1, 1, 1, 1, Pincel.LUZ);
            }
            // borde de afuera y de adentro
            for (float rr : new float[] {ro, ri}) {
                float k = rr == ro ? 1F : 0.75F;
                v(vb, m, n, c0 * rr, s0 * rr, -e, u0, 0.6F, k, k, k, 1, Pincel.LUZ);
                v(vb, m, n, c1 * rr, s1 * rr, -e, u1, 0.6F, k, k, k, 1, Pincel.LUZ);
                v(vb, m, n, c1 * rr, s1 * rr, e, u1, 0.7F, k, k, k, 1, Pincel.LUZ);
                v(vb, m, n, c0 * rr, s0 * rr, e, u0, 0.7F, k, k, k, 1, Pincel.LUZ);
            }
        }
    }
}
