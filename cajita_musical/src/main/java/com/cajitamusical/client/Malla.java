package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Cubitos con materiales (madera, oro, terciopelo...) para armar los modelos finos: la cajita, la banca, el marco. */
final class Malla {
    /** Los materiales: cuadros de 64 x 64 en una imagen de 512 x 512. */
    static final ResourceLocation MATERIALES = CajitaMusical.rl("textures/entity/materiales.png");
    static final int MADERA = 0, TALLADA = 1, ORO = 2, FILIGRANA = 3, TERCIOPELO = 4, ESPEJO = 5, CREMA = 6, HIERRO = 7, CLARA = 8, TAPA = 9, DISCO = 10, PAPEL = 11, FAROLITO = 12,
            LISTON = 13, CERA = 14, BLANCO = 15, TELA = 16;

    static RenderType tipo() {
        return RenderType.entityCutoutNoCull(MATERIALES);
    }

    private final VertexConsumer v;
    private final PoseStack ps;
    int luz;
    float r = 1, g = 1, b = 1;

    Malla(VertexConsumer v, PoseStack ps, int luz) {
        this.v = v;
        this.ps = ps;
        this.luz = luz;
    }

    Malla color(float r, float g, float b) {
        this.r = r;
        this.g = g;
        this.b = b;
        return this;
    }

    void girar(float x, float y, float z) {
        ps.mulPose(new Quaternionf().rotationYXZ((float) Math.toRadians(y), (float) Math.toRadians(x), (float) Math.toRadians(z)));
    }

    PoseStack pila() {
        return ps;
    }

    /** Un cubo en dieciseisavos de bloque; la textura va a 4 puntos por dieciseisavo (repetida desde la orilla del material). */
    void cubo(int m, float x0, float y0, float z0, float x1, float y1, float z1) {
        cubo(m, x0, y0, z0, x1, y1, z1, false);
    }

    /** Igual, pero el dibujo del material se estira para llenar cada cara. */
    void lleno(int m, float x0, float y0, float z0, float x1, float y1, float z1) {
        cubo(m, x0, y0, z0, x1, y1, z1, true);
    }

    private void cubo(int m, float x0, float y0, float z0, float x1, float y1, float z1, boolean lleno) {
        float w = x1 - x0, h = y1 - y0, d = z1 - z0, a = x0 / 16, c = y0 / 16, e = z0 / 16, A = x1 / 16, C = y1 / 16, E = z1 / 16;
        // el inicio del dibujo cambia de un cubo a otro para que las vetas no se repitan
        int s = lleno ? 0 : (int) (Math.abs(x0 * 7.3F + y0 * 13.1F + z0 * 5.7F) * 4) & 31;
        cara(m, s, w, h, lleno, A, C, e, a, C, e, a, c, e, A, c, e, 0, 0, -1);
        cara(m, s, w, h, lleno, a, C, E, A, C, E, A, c, E, a, c, E, 0, 0, 1);
        cara(m, s, d, h, lleno, a, C, e, a, C, E, a, c, E, a, c, e, -1, 0, 0);
        cara(m, s, d, h, lleno, A, C, E, A, C, e, A, c, e, A, c, E, 1, 0, 0);
        cara(m, s, w, d, lleno, a, C, e, A, C, e, A, C, E, a, C, E, 0, 1, 0);
        cara(m, s, w, d, lleno, a, c, E, A, c, E, A, c, e, a, c, e, 0, -1, 0);
    }

    private void cara(int m, int s, float an, float al, boolean lleno, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
            float nx, float ny, float nz) {
        float tw = lleno ? 63.5F : Math.min(63.5F, an * 4), th = lleno ? 63.5F : Math.min(63.5F, al * 4);
        float ou = m % 8 * 64 + 0.25F + (tw + s < 63 ? s : 0), ov = m / 8 * 64 + 0.25F + (th + s < 63 ? s : 0);
        punto(ax, ay, az, ou / 512, ov / 512, nx, ny, nz);
        punto(bx, by, bz, (ou + tw) / 512, ov / 512, nx, ny, nz);
        punto(cx, cy, cz, (ou + tw) / 512, (ov + th) / 512, nx, ny, nz);
        punto(dx, dy, dz, ou / 512, (ov + th) / 512, nx, ny, nz);
    }

    void punto(float x, float y, float z, float u, float w, float nx, float ny, float nz) {
        Matrix4f p = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v.vertex(p, x, y, z).color(Math.min(1, r), Math.min(1, g), Math.min(1, b), 1F).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(n, nx, ny, nz).endVertex();
    }
}
