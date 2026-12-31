//#if MC < 1.20.5
package com.endupdate.client.fin;

import com.axeliscore.plat.Ids;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * (Video de fin de año; esta rama no se une) Lo que hay sobre la mesa y en el cielo, dibujado directo en cada cuadro: muebles hechos con
 * pedacitos de bloques, platos, comida, velas, focos, linternas de papel, estrellas y su reflejo en el lago.
 */
final class Cosas {
    private Cosas() {
    }

    static final ResourceLocation PAPEL = Ids.rl("end_update", "textures/video/papel.png"), BRILLO = Ids.rl("end_update", "textures/video/brillo.png"),
            LLAMA = Ids.rl("end_update", "textures/video/llama.png"), BLANCO = Ids.rl("end_update", "textures/video/blanco.png");
    /** Lo alto del agua. */
    static final double AGUA = -60.095;

    /** Un pedazo de bloque o un objeto. */
    static final class Cosa {
        BlockState bloque;
        ItemStack item;
        Vec3 pos;
        /** Lo que se mueve en la toma (brinco, robo). */
        Vec3 aparte = Vec3.ZERO;
        float giroY, acostado, ladeo;
        float ex = 1, ey = 1, ez = 1;
        boolean ver = true, brilla;
        String grupo = "";
        /** Qué tanto brinca cuando cae el dragón (0 = nada). */
        float salta;

        Cosa grupo(String g) {
            grupo = g;
            return this;
        }

        Cosa salta(float s) {
            salta = s;
            return this;
        }

        Cosa giro(float y) {
            giroY = y;
            return this;
        }
    }

    /** Una linterna de papel. {@code luz}: 0 apagada, 1 prendida. */
    static final class Linterna {
        Vec3 pos;
        float tam, luz, giro, ladeo, fase;
        boolean ver = true, cielo;
        String grupo = "";

        Linterna(Vec3 pos, float tam, float luz, float fase) {
            this.pos = pos;
            this.tam = tam;
            this.luz = luz;
            this.fase = fase;
        }
    }

    static final List<Cosa> COSAS = new ArrayList<>();
    static final List<Linterna> LINTERNAS = new ArrayList<>();
    /** Llamas de las velas: lugar y tamaño. */
    static final List<double[]> LLAMAS = new ArrayList<>();
    /** Focos de las tiras: lugar y qué tono. */
    static final List<double[]> FOCOS = new ArrayList<>();
    static final List<Vec3[]> CABLES = new ArrayList<>(), CABLES2 = new ArrayList<>();
    /** Las tiras que cruzan por encima de la mesa (se quitan si taparían al dragón). */
    static final List<double[]> FOCOS2 = new ArrayList<>();
    static boolean cruz, cruzadas = true;

    private static <T> List<T> dos(List<T> a, List<T> b) {
        if (!cruzadas) {
            return a;
        }
        List<T> r = new ArrayList<>(a);
        r.addAll(b);
        return r;
    }
    private static final List<float[]> ESTRELLAS = new ArrayList<>();
    /** Qué tan de noche se ven las estrellas y su reflejo. */
    static float estrellas = 1;
    /** El amanecer rosa: 0 nada, 1 completo. */
    static float amanece;
    /** El sol en el agua: 0 nada. */
    static float camino;
    static boolean prendido;

    static Cosa bloque(BlockState b, double x, double y, double z, double ex, double ey, double ez) {
        Cosa c = new Cosa();
        c.bloque = b;
        c.pos = new Vec3(x, y, z);
        c.ex = (float) ex;
        c.ey = (float) ey;
        c.ez = (float) ez;
        COSAS.add(c);
        return c;
    }

    static Cosa item(ItemStack i, double x, double y, double z, double tam, float giro, float acostado) {
        Cosa c = new Cosa();
        c.item = i;
        c.pos = new Vec3(x, y, z);
        c.ex = c.ey = c.ez = (float) tam;
        c.giroY = giro;
        c.acostado = acostado;
        COSAS.add(c);
        return c;
    }

    static float seg() {
        return (com.axeliscore.plat.Reloj.ms() % 1_000_000L) / 1000F;
    }

    static void dibujar(RenderLevelStageEvent e) {
        if (!prendido || Minecraft.getInstance().level == null) {
            return;
        }
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            cielo(e);
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            solidas(e);
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            luces(e);
        }
    }

    // ------------------------------------------------------------------ lo sólido

    private static void solidas(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 cam = e.getCamera().getPosition();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (Cosa c : COSAS) {
            if (!c.ver) {
                continue;
            }
            Vec3 p = c.pos.add(c.aparte);
            if (p.distanceToSqr(cam) > 70 * 70) {
                continue;
            }
            int luz = c.brilla ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(mc.level, BlockPos.containing(p.x, p.y + 0.3, p.z));
            ps.pushPose();
            ps.translate(p.x, p.y, p.z);
            ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(-c.giroY)));
            if (c.ladeo != 0) {
                ps.mulPose(new Quaternionf().rotationZ((float) Math.toRadians(c.ladeo)));
            }
            if (c.bloque != null) {
                ps.scale(c.ex, c.ey, c.ez);
                ps.translate(-0.5, 0, -0.5);
                mc.getBlockRenderer().renderSingleBlock(c.bloque, ps, buf, luz, OverlayTexture.NO_OVERLAY, net.minecraftforge.client.model.data.ModelData.EMPTY, null);
            } else {
                if (c.acostado != 0) {
                    ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(c.acostado)));
                }
                ps.scale(c.ex, c.ey, c.ez);
                mc.getItemRenderer().renderStatic(c.item, ItemDisplayContext.NONE, luz, OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
            }
            ps.popPose();
        }
        // los cables de las tiras
        VertexConsumer negro = buf.getBuffer(RenderType.entityCutoutNoCull(BLANCO));
        for (Vec3[] k : dos(CABLES, CABLES2)) {
            Vec3 lado = new Vec3(0, 0.012, 0), lado2 = k[1].subtract(k[0]).cross(new Vec3(0, 1, 0)).normalize().scale(0.012);
            for (Vec3 l : new Vec3[]{lado, lado2}) {
                cara(negro, ps, k[0].subtract(l), k[1].subtract(l), k[1].add(l), k[0].add(l), 0.07F, 0.06F, 0.06F, LightTexture.FULL_BRIGHT);
            }
        }
        VertexConsumer foco = buf.getBuffer(RenderType.entityCutoutNoCull(BLANCO));
        for (double[] f : dos(FOCOS, FOCOS2)) {
            float t = (float) f[3];
            cubo(foco, ps, new Vec3(f[0], f[1], f[2]), 0.05F, 0.07F, 1F, 0.80F + 0.1F * t, 0.42F + 0.2F * t, LightTexture.FULL_BRIGHT);
        }
        // las linternas
        VertexConsumer papel = buf.getBuffer(RenderType.entityCutoutNoCull(PAPEL));
        for (Linterna l : LINTERNAS) {
            if (l.ver) {
                papel(papel, ps, l, LevelRenderer.getLightColor(mc.level, BlockPos.containing(l.pos.x, l.pos.y + 0.4, l.pos.z)));
            }
        }
        ps.popPose();
        buf.endBatch();
    }

    /** Un prisma de papel, más ancho arriba, que brilla más abajo (donde está la vela). */
    private static void papel(VertexConsumer v, PoseStack ps, Linterna l, int luzDeAhi) {
        float a = l.tam * 0.34F, b = l.tam * 0.45F, h = l.tam * 1.05F;
        ps.pushPose();
        ps.translate(l.pos.x, l.pos.y, l.pos.z);
        ps.mulPose(new Quaternionf().rotationY(l.giro));
        ps.mulPose(new Quaternionf().rotationZ(l.ladeo));
        float t = seg(), p = 1 + 0.05F * Mth.sin(t * 7 + l.fase * 9) + 0.03F * Mth.sin(t * 13 + l.fase * 5);
        float k = Mth.clamp(l.luz, 0, 1);
        int luz = k > 0.02F ? LightTexture.pack(Math.max(LightTexture.block(luzDeAhi), (int) (15 * k)), Math.max(LightTexture.sky(luzDeAhi), (int) (15 * k))) : luzDeAhi;
        // apagada: papel crema; prendida: del amarillo al naranja
        float[] ab = {Mth.lerp(k, 0.86F, 1.0F * p), Mth.lerp(k, 0.80F, 0.86F * p), Mth.lerp(k, 0.70F, 0.46F * p)};
        float[] ar = {Mth.lerp(k, 0.86F, 0.98F * p), Mth.lerp(k, 0.80F, 0.55F * p), Mth.lerp(k, 0.70F, 0.20F * p)};
        float[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            float[] m = q[i], n = q[(i + 1) % 4];
            vert(v, ps, m[0] * a, 0, m[1] * a, 0, 1, ab, luz);
            vert(v, ps, n[0] * a, 0, n[1] * a, 1, 1, ab, luz);
            vert(v, ps, n[0] * b, h, n[1] * b, 1, 0, ar, luz);
            vert(v, ps, m[0] * b, h, m[1] * b, 0, 0, ar, luz);
        }
        for (int i = 0; i < 4; i++) {
            vert(v, ps, q[i][0] * b, h, q[i][1] * b, (q[i][0] + 1) / 2, (q[i][1] + 1) / 2, ar, luz);
        }
        ps.popPose();
    }

    private static void vert(VertexConsumer v, PoseStack ps, float x, float y, float z, float u, float w, float[] c, int luz) {
        v.vertex(ps.last().pose(), x, y, z).color(Mth.clamp(c[0], 0, 1), Mth.clamp(c[1], 0, 1), Mth.clamp(c[2], 0, 1), 1F).uv(u, w)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz).normal(ps.last().normal(), 0, 1, 0).endVertex();
    }

    private static void cara(VertexConsumer v, PoseStack ps, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float az, int luz) {
        float[] k = {r, g, az};
        vert(v, ps, (float) a.x, (float) a.y, (float) a.z, 0, 0, k, luz);
        vert(v, ps, (float) b.x, (float) b.y, (float) b.z, 1, 0, k, luz);
        vert(v, ps, (float) c.x, (float) c.y, (float) c.z, 1, 1, k, luz);
        vert(v, ps, (float) d.x, (float) d.y, (float) d.z, 0, 1, k, luz);
    }

    private static void cubo(VertexConsumer v, PoseStack ps, Vec3 p, float w, float h, float r, float g, float b, int luz) {
        Vec3[] q = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            q[i] = p.add((i & 1) == 0 ? -w : w, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -w : w);
        }
        int[][] c = {{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {2, 3, 7, 6}, {4, 5, 1, 0}};
        for (int[] f : c) {
            cara(v, ps, q[f[0]], q[f[1]], q[f[2]], q[f[3]], r, g, b, luz);
        }
    }

    // ------------------------------------------------------------------ los resplandores y el reflejo

    private static void luces(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 cam = e.getCamera().getPosition();
        Vec3 der = new Vec3(e.getCamera().getLeftVector()).scale(-1), arr = new Vec3(e.getCamera().getUpVector());
        float t = seg();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer v = buf.getBuffer(GLOW);
        for (Linterna l : LINTERNAS) {
            if (!l.ver || l.luz <= 0.01F) {
                continue;
            }
            Vec3 c = l.pos.add(0, l.tam * 0.45, 0);
            float f = l.luz * (1 + 0.06F * Mth.sin(t * 6 + l.fase * 8));
            double r = l.tam * (l.cielo ? 1.75 : 1.5);
            plano(v, ps, c, der, arr, r, r, 0.50F * f, 0.27F * f, 0.09F * f);
            if (l.cielo) {
                // el cuerpo y su resplandor en el agua
                reflejo(v, ps, cam, c, der, arr, l.tam * 0.95, l.tam * 1.15, 0.95F * f, 0.62F * f, 0.26F * f, t, l.fase);
                reflejo(v, ps, cam, c, der, arr, r * 1.1, r * 1.9, 0.30F * f, 0.16F * f, 0.05F * f, t, l.fase);
            }
        }
        for (double[] f : dos(FOCOS, FOCOS2)) {
            float k = 0.85F + 0.15F * Mth.sin(t * 1.3F + (float) f[0] * 3 + (float) f[2]);
            plano(v, ps, new Vec3(f[0], f[1], f[2]), der, arr, 0.34, 0.34, 0.52F * k, 0.34F * k, 0.13F * k);
        }
        for (double[] f : LLAMAS) {
            float k = 1 + 0.10F * Mth.sin(t * 9 + (float) f[0] * 7) + 0.05F * Mth.sin(t * 17 + (float) f[2] * 5);
            plano(v, ps, new Vec3(f[0], f[1] + 0.05, f[2]), der, arr, 0.34 * k, 0.34 * k, 0.46F, 0.28F, 0.10F);
        }
        if (estrellas > 0.01F) {
            for (float[] s : estrellas()) {
                float k = s[4] * estrellas * (0.8F + 0.2F * Mth.sin(t * s[5] + s[6]));
                Vec3 c = cam.add(s[0] * 220, s[1] * 220 - (cam.y - AGUA) * 0, s[2] * 220);
                reflejo(v, ps, cam, c, der, arr, s[3] * 0.8, s[3] * 1.3, 0.55F * k, 0.60F * k, 0.75F * k, t, s[6]);
            }
        }
        if (camino > 0.01F) {
            // el sol en el agua: manchas doradas que bailan del horizonte hacia acá
            for (int i = 0; i < 90; i++) {
                double d = 6 + 95 * Math.pow(i / 90.0, 1.6), an = 0.4 + d * 0.035;
                double z = cam.z + Math.sin(i * 12.9898) * an, bri = 0.5 + 0.5 * Math.sin(t * 1.7 + i * 2.4);
                Vec3 c = new Vec3(cam.x + d, AGUA + 0.02, z);
                if (c.x < Lugar.orilla(z) + 0.5) {
                    continue;
                }
                float k = (float) (camino * (0.10 + 0.34 * bri));
                planoAgua(v, ps, c, 0.4 + d * 0.035, 0.25 + d * 0.02, k, 0.52F * k, 0.34F * k);
            }
        }
        buf.endBatch(GLOW);
        VertexConsumer ll = buf.getBuffer(RenderType.entityCutoutNoCull(LLAMA));
        for (double[] f : LLAMAS) {
            float k = 1 + 0.12F * Mth.sin(t * 9 + (float) f[0] * 7);
            Vec3 c = new Vec3(f[0] + 0.004 * Math.sin(t * 5 + f[2] * 9), f[1] + 0.05 * k, f[2]);
            Vec3 a = der.scale(0.026), b = new Vec3(0, 0.055 * k, 0);
            float[] w = {1, 1, 1};
            puntoE(ll, ps, c.subtract(a).subtract(b), 0, 1, w);
            puntoE(ll, ps, c.add(a).subtract(b), 1, 1, w);
            puntoE(ll, ps, c.add(a).add(b), 1, 0, w);
            puntoE(ll, ps, c.subtract(a).add(b), 0, 0, w);
        }
        buf.endBatch(RenderType.entityCutoutNoCull(LLAMA));
        ps.popPose();
    }

    /** Un punto de un resplandor (se suma a lo que hay atrás; sin neblina). */
    private static void punto(VertexConsumer v, PoseStack ps, Vec3 p, float u, float w, float[] c) {
        v.vertex(ps.last().pose(), (float) p.x, (float) p.y, (float) p.z).color(Mth.clamp(c[0], 0, 1), Mth.clamp(c[1], 0, 1), Mth.clamp(c[2], 0, 1), 1F).uv(u, w).endVertex();
    }

    private static void puntoE(VertexConsumer v, PoseStack ps, Vec3 p, float u, float w, float[] c) {
        vert(v, ps, (float) p.x, (float) p.y, (float) p.z, u, w, c, LightTexture.FULL_BRIGHT);
    }

    private static void plano(VertexConsumer v, PoseStack ps, Vec3 c, Vec3 der, Vec3 arr, double a, double b, float r, float g, float az) {
        float[] k = {r, g, az};
        punto(v, ps, c.subtract(der.scale(a)).subtract(arr.scale(b)), 0, 1, k);
        punto(v, ps, c.add(der.scale(a)).subtract(arr.scale(b)), 1, 1, k);
        punto(v, ps, c.add(der.scale(a)).add(arr.scale(b)), 1, 0, k);
        punto(v, ps, c.subtract(der.scale(a)).add(arr.scale(b)), 0, 0, k);
    }

    private static void planoAgua(VertexConsumer v, PoseStack ps, Vec3 c, double a, double b, float r, float g, float az) {
        float[] k = {r, g, az};
        punto(v, ps, c.add(-b, 0, -a), 0, 1, k);
        punto(v, ps, c.add(-b, 0, a), 1, 1, k);
        punto(v, ps, c.add(b, 0, a), 1, 0, k);
        punto(v, ps, c.add(b, 0, -a), 0, 0, k);
    }

    /**
     * El reflejo exacto de algo en el lago: se refleja hacia abajo del agua y cada esquina se lleva, por la misma línea de vista, a la
     * superficie (así lo tapa lo que está enfrente). Con un vaivén chiquito, como agua tranquila.
     */
    private static void reflejo(VertexConsumer v, PoseStack ps, Vec3 cam, Vec3 c, Vec3 der, Vec3 arr, double a, double b, float r, float g, float az, float t, float fase) {
        double ola = 0.10 * Math.sin(t * 1.1 + fase * 6 + c.y * 0.35) * a;
        Vec3 d = new Vec3(c.x, 2 * AGUA - c.y, c.z).add(der.scale(ola)), ab = new Vec3(0, b, 0);
        Vec3[] q = {d.subtract(der.scale(a)).subtract(ab), d.add(der.scale(a)).subtract(ab), d.add(der.scale(a)).add(ab), d.subtract(der.scale(a)).add(ab)};
        float[] k = {r * 0.62F, g * 0.62F, az * 0.62F};
        for (int i = 0; i < 4; i++) {
            if (q[i].y > AGUA - 0.05) {
                return;
            }
            double s = (cam.y - AGUA - 0.03) / (cam.y - q[i].y);
            q[i] = cam.lerp(q[i], s);
            if (q[i].x < Lugar.orilla(q[i].z)) {
                return;
            }
        }
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int i = 0; i < 4; i++) {
            punto(v, ps, q[i], uv[i][0], uv[i][1], k);
        }
    }

    // ------------------------------------------------------------------ el cielo

    private static List<float[]> estrellas() {
        if (ESTRELLAS.isEmpty()) {
            java.util.Random a = new java.util.Random(2027);
            for (int i = 0; i < 520; i++) {
                double az = (a.nextDouble() - 0.5) * Math.PI * 1.1, el = 0.03 + Math.pow(a.nextDouble(), 1.4) * 1.1;
                ESTRELLAS.add(new float[]{(float) (Math.cos(el) * Math.cos(az)), (float) Math.sin(el), (float) (Math.cos(el) * Math.sin(az)),
                        0.45F + a.nextFloat() * a.nextFloat() * 1.3F, 0.4F + 0.6F * a.nextFloat(), 0.6F + a.nextFloat() * 1.6F, a.nextFloat() * 6.28F});
            }
        }
        return ESTRELLAS;
    }

    private static void cielo(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 der = new Vec3(e.getCamera().getLeftVector()).scale(-1), arr = new Vec3(e.getCamera().getUpVector());
        float t = seg();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        if (amanece > 0.01F) {
            // franjas de color alrededor del horizonte: durazno abajo, rosa y lila arriba
            VertexConsumer v = buf.getBuffer(CIELO);
            float[][] c = {{-0.10F, 1.00F, 0.62F, 0.36F, 0.95F}, {0.03F, 1.00F, 0.60F, 0.40F, 0.92F}, {0.14F, 0.98F, 0.52F, 0.56F, 0.80F},
                    {0.32F, 0.72F, 0.46F, 0.74F, 0.55F}, {0.62F, 0.40F, 0.38F, 0.72F, 0.28F}, {1.2F, 0.24F, 0.28F, 0.60F, 0F}};
            int n = 48;
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
                for (int j = 0; j < c.length - 1; j++) {
                    esquina(v, ps, a0, c[j]);
                    esquina(v, ps, a1, c[j]);
                    esquina(v, ps, a1, c[j + 1]);
                    esquina(v, ps, a0, c[j + 1]);
                }
            }
            buf.endBatch(CIELO);
        }
        if (camino > 0.01F) {
            // el sol grande y tibio, y su resplandor
            double a = mc.level.getTimeOfDay(e.getPartialTick()) * Math.PI * 2;
            Vec3 s = new Vec3(-Math.sin(a), Math.cos(a), 0).scale(90);
            VertexConsumer v = buf.getBuffer(GLOW);
            plano(v, ps, s, der, arr, 62, 40, 0.42F * camino, 0.20F * camino, 0.08F * camino);
            plano(v, ps, s, der, arr, 24, 22, 0.55F * camino, 0.32F * camino, 0.14F * camino);
            plano(v, ps, s, der, arr, 9.5, 9.5, 1.0F * camino, 0.80F * camino, 0.45F * camino);
            plano(v, ps, s, der, arr, 7.0, 7.0, 1.0F * camino, 0.9F * camino, 0.6F * camino);
        }
        if (estrellas > 0.01F) {
            VertexConsumer v = buf.getBuffer(GLOW);
            for (float[] s : estrellas()) {
                float k = s[4] * estrellas * (0.8F + 0.2F * Mth.sin(t * s[5] + s[6]));
                plano(v, ps, new Vec3(s[0] * 100, s[1] * 100, s[2] * 100), der, arr, s[3] * 0.42, s[3] * 0.42, 0.85F * k, 0.9F * k, k);
            }
            buf.endBatch(GLOW);
        }
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
    }

    private static void esquina(VertexConsumer v, PoseStack ps, double az, float[] c) {
        // más fuerte hacia donde sale el sol (+x)
        float haciaSol = (float) (0.55 + 0.45 * Math.cos(az));
        double el = c[0];
        v.vertex(ps.last().pose(), (float) (Math.cos(el) * Math.cos(az) * 90), (float) (Math.sin(el) * 90), (float) (Math.cos(el) * Math.sin(az) * 90))
                .color(c[1], c[2], c[3], c[4] * amanece * haciaSol).endVertex();
    }

    static final RenderType CIELO = Tipos.cielo(), GLOW = Tipos.brillo();

    private static final class Tipos extends RenderType {
        private Tipos() {
            super("fin_nada", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 256, false, false, () -> {
            }, () -> {
            });
        }

        static RenderType brillo() {
            return RenderType.create("fin_brillo", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_TEX, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 4096,
                    false, true, RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_TEX_SHADER).setTextureState(new TextureStateShard(BRILLO, true, false))
                            .setTransparencyState(ADDITIVE_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }

        static RenderType cielo() {
            return RenderType.create("fin_cielo", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 4096,
                    false, true, RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).setDepthTestState(NO_DEPTH_TEST).createCompositeState(false));
        }
    }
}
//#endif
