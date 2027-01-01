package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Vuelo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** La canasta del viaje rápido (hecha con cajitas, medidas en dieciseisavos) y el Pokémon que la lleva, con sus animaciones de Cobblemon. */
final class VueloRender extends EntityRenderer<Vuelo> {
    private static final ResourceLocation TEXTURA = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/entity/canasta.png");
    // cuadros de 16 en la textura (4 por renglón)
    private static final int MIMBRE = 0;
    private static final int MADERA = 1;
    private static final int COJIN = 2;
    private static final int LONA = 3;
    private static final int CUERDA = 4;
    private static final int ORO = 5;
    private static final int LUZ = 6;
    private static final int BULTO = 7;
    /** A qué altura van los pies del Pokémon sobre la canasta. */
    private static final float ALTO = 2.55f;

    /** Cuánto más arriba de sus pies queda el cuerpo de algunos mientras vuelan, en dieciseisavos. */
    private static float sube(String especie) {
        return especie.equals("crobat") ? 13 : 0;
    }

    VueloRender(EntityRendererProvider.Context c) {
        super(c);
        shadowRadius = 1.1f;
    }

    @Override
    public ResourceLocation getTextureLocation(Vuelo v) {
        return TEXTURA;
    }

    @Override
    public void render(Vuelo e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        double u = e.avance(pt);
        float t = e.tickCount + pt;
        boolean enAire = u > 0.005 && u < 0.999 || e.fase() == Vuelo.ATERRIZA && u >= 0.999;
        float mece = enAire ? 1 : 0.15f;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
        // cuelga y se balancea de donde la agarran
        ps.translate(0, ALTO, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.09f) * 2.6f * mece));
        ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.07f + 1) * 2f * mece));
        ps.translate(0, -ALTO, 0);
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(TEXTURA));
        int c = 0xFF000000 | CajaCliente.ZONAS[Mth.clamp(e.zona(), 1, 9)];
        canasta(ps, v, luz, c, t);
        float aleteo = Mth.sin(t * 0.42f) * 0.09f * mece;
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -12 : 12;
            float z = i < 2 ? -14 : 14;
            cuerda(ps, v, luz, x, 15, z, x * 0.16f, (ALTO + aleteo) * 16 + sube(e.pokemon()) + 9, z * 0.12f);
        }
        if (FabricLoader.getInstance().isModLoaded("cobblemon")) {
            ps.pushPose();
            ps.translate(0, ALTO + aleteo, 0);
            PokemonVivo.enMundo(ps, buf, "vuelo" + e.getId(), e.pokemon(), 2.1f, "FLY", luz);
            ps.popPose();
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, luz);
    }

    private static void canasta(PoseStack ps, VertexConsumer v, int luz, int zona, float t) {
        int b = 0xFFFFFFFF;
        // patines
        caja(ps, v, luz, MADERA, b, -11, 0, -18, -9, 2, 18);
        caja(ps, v, luz, MADERA, b, 9, 0, -18, 11, 2, 18);
        // piso y paredes de mimbre, más baja al frente para ver
        caja(ps, v, luz, MADERA, b, -13, 2, -17, 13, 4, 17);
        caja(ps, v, luz, MIMBRE, b, -14, 4, -18, -12, 14, 18);
        caja(ps, v, luz, MIMBRE, b, 12, 4, -18, 14, 14, 18);
        caja(ps, v, luz, MIMBRE, b, -12, 4, 16, 12, 11, 18);
        caja(ps, v, luz, MIMBRE, b, -12, 4, -18, 12, 19, -16);
        // orillas del color de la ciudad
        caja(ps, v, luz, LONA, zona, -15, 14, -19, -11, 16, 19);
        caja(ps, v, luz, LONA, zona, 11, 14, -19, 15, 16, 19);
        caja(ps, v, luz, LONA, zona, -11, 11, 15, 11, 13, 19);
        caja(ps, v, luz, LONA, zona, -15, 19, -19, 15, 21, -15);
        // asiento acolchado
        caja(ps, v, luz, MADERA, b, -10, 4, -14, 10, 7, -2);
        caja(ps, v, luz, COJIN, b, -10, 7, -14, 10, 10, -2);
        caja(ps, v, luz, COJIN, b, -10, 10, -16, 10, 19, -13);
        // equipaje y un tapete
        caja(ps, v, luz, BULTO, b, 5, 4, 7, 11, 9, 14);
        caja(ps, v, luz, BULTO, zona, -11, 4, 9, -5, 8, 15);
        caja(ps, v, luz, LONA, zona, -7, 4, 0, 4, 4.4f, 12);
        // postes, pomos y faroles
        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? -14 : 12;
            float z = i < 2 ? -18 : 16;
            caja(ps, v, luz, MADERA, b, x, 2, z, x + 2, i < 2 ? 22 : 18, z + 2);
            caja(ps, v, luz, ORO, b, x - 0.5f, i < 2 ? 22 : 18, z - 0.5f, x + 2.5f, i < 2 ? 24 : 20, z + 2.5f);
        }
        for (int s = -1; s <= 1; s += 2) {
            ps.pushPose();
            ps.translate(s * 13 / 16f, 15 / 16f, 20.5f / 16f);
            ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.11f + s) * 6));
            caja(ps, v, luz, ORO, b, -0.4f, -2, -0.4f, 0.4f, 0, 0.4f);
            caja(ps, v, LightTexture.FULL_BRIGHT, LUZ, b, -1.5f, -6, -1.5f, 1.5f, -2.5f, 1.5f);
            caja(ps, v, luz, ORO, b, -2, -2.5f, -2, 2, -2, 2);
            caja(ps, v, luz, ORO, b, -2, -6.5f, -2, 2, -6, 2);
            ps.popPose();
        }
        // banderines a los lados, al viento
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 5; i++) {
                float z = -14 + i * 6.5f;
                ps.pushPose();
                ps.translate(s * 15.1f / 16f, 13.5f / 16f, z / 16f);
                ps.mulPose(Axis.ZP.rotationDegrees(s * (8 + Mth.sin(t * 0.2f + i) * 7)));
                int col = i % 2 == 0 ? zona : b;
                caja(ps, v, luz, LONA, col, -0.2f, -3, 0, 0.2f, 0, 4);
                caja(ps, v, luz, LONA, col, -0.2f, -4.5f, 1, 0.2f, -3, 3);
                ps.popPose();
            }
        }
    }

    private static void cuerda(PoseStack ps, VertexConsumer v, int luz, float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float l = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        ps.pushPose();
        ps.translate(x0 / 16, y0 / 16, z0 / 16);
        ps.mulPose(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(dx / l, dy / l, dz / l)));
        caja(ps, v, luz, CUERDA, 0xFFFFFFFF, -0.5f, 0, -0.5f, 0.5f, l, 0.5f);
        ps.popPose();
    }

    /** Una caja; cada cara repite su cuadro de textura cada 16. */
    private static void caja(PoseStack ps, VertexConsumer v, int luz, int tex, int col, float x0, float y0, float z0, float x1, float y1, float z1) {
        PoseStack.Pose p = ps.last();
        cara(p, v, luz, tex, col, x0, y1, z0, x1 - x0, 0, 0, 0, 0, z1 - z0, 0, 1, 0);
        cara(p, v, luz, tex, col, x0, y0, z0, x1 - x0, 0, 0, 0, 0, z1 - z0, 0, -1, 0);
        cara(p, v, luz, tex, col, x0, y1, z1, x1 - x0, 0, 0, 0, y0 - y1, 0, 0, 0, 1);
        cara(p, v, luz, tex, col, x0, y1, z0, x1 - x0, 0, 0, 0, y0 - y1, 0, 0, 0, -1);
        cara(p, v, luz, tex, col, x1, y1, z0, 0, 0, z1 - z0, 0, y0 - y1, 0, 1, 0, 0);
        cara(p, v, luz, tex, col, x0, y1, z0, 0, 0, z1 - z0, 0, y0 - y1, 0, -1, 0, 0);
    }

    private static void cara(PoseStack.Pose p, VertexConsumer v, int luz, int tex, int col, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz,
                             float nx, float ny, float nz) {
        float la = Math.abs(ax + ay + az);
        float lb = Math.abs(bx + by + bz);
        int ca = Math.max(1, Mth.ceil(la / 16));
        int cb = Math.max(1, Mth.ceil(lb / 16));
        float u0 = tex % 4 * 0.25f;
        float v0 = tex / 4 * 0.25f;
        for (int i = 0; i < ca; i++) {
            for (int j = 0; j < cb; j++) {
                float a0 = i * 16 / la;
                float a1 = Math.min(1, (i + 1) * 16 / la);
                float b0 = j * 16 / lb;
                float b1 = Math.min(1, (j + 1) * 16 / lb);
                float ul = (a1 - a0) * la / 64;
                float vl = (b1 - b0) * lb / 64;
                float[][] q = {{a0, b0, 0, 0}, {a0, b1, 0, vl}, {a1, b1, ul, vl}, {a1, b0, ul, 0}};
                for (float[] w : q) {
                    v.addVertex(p, (x + ax * w[0] + bx * w[1]) / 16, (y + ay * w[0] + by * w[1]) / 16, (z + az * w[0] + bz * w[1]) / 16)
                            .setColor(col).setUv(u0 + w[2], v0 + w[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz).setNormal(p, nx, ny, nz);
                }
            }
        }
    }
}
