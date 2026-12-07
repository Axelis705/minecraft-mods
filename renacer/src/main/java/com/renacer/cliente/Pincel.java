package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.Renacer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3f;

/**
 * (Cliente) Pinceles de luz para los efectos: cuadros que suman luz (la textura es gris sobre negro, el color va en cada vértice),
 * en el suelo, de frente a la cámara o como columna.
 */
public final class Pincel {
    private Pincel() {
    }

    public static final ResourceLocation CIRCULO = tex("circulo"), ONDA = tex("onda"), HALO = tex("halo"), PORTAL = tex("portal"), RAYO = tex("rayo"),
            CHISPA = tex("chispa"), RUNAS_COLUMNA = tex("runas_columna"), RUNAS_BASE = tex("runas_base"), TAPA = tex("tapa_brillo"),
            BLANCO = tex("blanco");
    /** Luz de lleno (no depende de la luz del lugar). */
    public static final int LUZ = 0xF000F0;

    private static ResourceLocation tex(String n) {
        return new ResourceLocation(Renacer.MODID, "textures/efectos/" + n + ".png");
    }

    /** Pincel que suma luz (no tapa lo de atrás). */
    public static IVertexBuilder luz(IRenderTypeBuffer b, ResourceLocation t) {
        return b.getBuffer(RenderType.eyes(t));
    }

    public static void v(IVertexBuilder vb, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float w, float r, float g, float b, float a) {
        vb.vertex(m, x, y, z).color(c(r), c(g), c(b), c(a)).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LUZ).normal(n, 0, 1, 0).endVertex();
    }

    /** Un color entre 0 y 1 (si pasa de 1, el juego le da la vuelta al byte y el color sale cambiado: azul de más se volvía amarillo). */
    public static float c(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    /** Un cuadro acostado en el suelo (a la altura y), de radio r, girado {@code grados}; se ve de arriba y de abajo. */
    public static void suelo(MatrixStack ms, IVertexBuilder vb, float r, float y, float grados, float cr, float cg, float cb) {
        ms.pushPose();
        ms.mulPose(Vector3f.YP.rotationDegrees(grados));
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        v(vb, m, n, -r, y, -r, 0, 0, cr, cg, cb, 1);
        v(vb, m, n, -r, y, r, 0, 1, cr, cg, cb, 1);
        v(vb, m, n, r, y, r, 1, 1, cr, cg, cb, 1);
        v(vb, m, n, r, y, -r, 1, 0, cr, cg, cb, 1);
        v(vb, m, n, r, y, -r, 1, 0, cr, cg, cb, 1);
        v(vb, m, n, r, y, r, 1, 1, cr, cg, cb, 1);
        v(vb, m, n, -r, y, r, 0, 1, cr, cg, cb, 1);
        v(vb, m, n, -r, y, -r, 0, 0, cr, cg, cb, 1);
        ms.popPose();
    }

    /** Un cuadro de frente a la cámara, centrado en (x, y, z), de lado {@code tam}, girado en su plano. */
    public static void cartel(MatrixStack ms, IVertexBuilder vb, Quaternion cam, double x, double y, double z, float tam, float giro, float cr, float cg,
            float cb) {
        ms.pushPose();
        ms.translate(x, y, z);
        ms.mulPose(cam);
        if (giro != 0) {
            ms.mulPose(Vector3f.ZP.rotationDegrees(giro));
        }
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        float h = tam / 2;
        v(vb, m, n, -h, -h, 0, 0, 1, cr, cg, cb, 1);
        v(vb, m, n, h, -h, 0, 1, 1, cr, cg, cb, 1);
        v(vb, m, n, h, h, 0, 1, 0, cr, cg, cb, 1);
        v(vb, m, n, -h, h, 0, 0, 0, cr, cg, cb, 1);
        v(vb, m, n, -h, h, 0, 0, 0, cr, cg, cb, 1);
        v(vb, m, n, h, h, 0, 1, 0, cr, cg, cb, 1);
        v(vb, m, n, h, -h, 0, 1, 1, cr, cg, cb, 1);
        v(vb, m, n, -h, -h, 0, 0, 1, cr, cg, cb, 1);
        ms.popPose();
    }

    /**
     * Una columna de luz vertical de y0 a y1 que siempre da la cara a la cámara (gira solo en vertical). {@code dx, dz}: de dónde la ve la
     * cámara (relativo a la columna). {@code corre}: cuánto se corre la textura hacia arriba.
     */
    public static void columna(MatrixStack ms, IVertexBuilder vb, float y0, float y1, float ancho, double dx, double dz, float corre, float cr, float cg,
            float cb) {
        ms.pushPose();
        float giro = (float) Math.toDegrees(Math.atan2(dx, dz));
        ms.mulPose(Vector3f.YP.rotationDegrees(giro));
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        float h = ancho / 2;
        float v0 = -corre, v1 = (y1 - y0) / 4F - corre;
        v(vb, m, n, -h, y0, 0, 0, v1, cr, cg, cb, 1);
        v(vb, m, n, h, y0, 0, 1, v1, cr, cg, cb, 1);
        v(vb, m, n, h, y1, 0, 1, v0, cr, cg, cb, 1);
        v(vb, m, n, -h, y1, 0, 0, v0, cr, cg, cb, 1);
        v(vb, m, n, -h, y1, 0, 0, v0, cr, cg, cb, 1);
        v(vb, m, n, h, y1, 0, 1, v0, cr, cg, cb, 1);
        v(vb, m, n, h, y0, 0, 1, v1, cr, cg, cb, 1);
        v(vb, m, n, -h, y0, 0, 0, v1, cr, cg, cb, 1);
        ms.popPose();
    }

    /** Cuadro vertical (pegado a una cara del altar) con la textura de una runa, de (x0,y0) a (x1,y1) en píxeles de bloque, en z (píxeles). */
    public static void caraRuna(MatrixStack ms, IVertexBuilder vb, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1,
            float cr, float cg, float cb) {
        Matrix4f m = ms.last().pose();
        Matrix3f n = ms.last().normal();
        float a = x0 / 16F, b = x1 / 16F, c = y0 / 16F, d = y1 / 16F, e = z / 16F;
        v(vb, m, n, a, c, e, u0 / 16F, v1 / 16F, cr, cg, cb, 1);
        v(vb, m, n, b, c, e, u1 / 16F, v1 / 16F, cr, cg, cb, 1);
        v(vb, m, n, b, d, e, u1 / 16F, v0 / 16F, cr, cg, cb, 1);
        v(vb, m, n, a, d, e, u0 / 16F, v0 / 16F, cr, cg, cb, 1);
    }
}
