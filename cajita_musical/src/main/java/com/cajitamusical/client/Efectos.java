package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Tiempos;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Random;

/** Luces y pétalos: el anillo de la ola, la luz que sale de la cajita, los focos de los faroles, las luciérnagas y el cielo. */
final class Efectos {
    private Efectos() {
    }

    static final ResourceLocation BRILLO = CajitaMusical.rl("textures/entity/brillo.png"), PETALO = CajitaMusical.rl("textures/entity/petalo.png"), CORTINA = CajitaMusical.rl("textures/entity/cortina.png"),
            RAYO = CajitaMusical.rl("textures/entity/rayo.png");
    static final RenderType GLOW = Tipos.suma("brillo", BRILLO), LCORTINA = Tipos.suma("cortina", CORTINA), LRAYO = Tipos.suma("rayo", RAYO), COPO = Tipos.mezcla("copo", CajitaMusical.rl("textures/entity/copo.png")), ORILLA = Tipos.mezcla("orilla", CajitaMusical.rl("textures/entity/cortina_a.png")), CIELO = Tipos.cielo();

    private static final class Tipos extends RenderType {
        private Tipos() {
            super("cajita_nada", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, false, () -> {
            }, () -> {
            });
        }

        /** Se suma a lo que hay atrás (luz). */
        static RenderType suma(String n, ResourceLocation t) {
            return RenderType.create("cajita_" + n, DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 1 << 14, false, true,
                    RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_TEX_SHADER).setTextureState(new TextureStateShard(t, true, false))
                            .setTransparencyState(ADDITIVE_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }

        /** Transparente, normal. */
        static RenderType mezcla(String n, ResourceLocation t) {
            return RenderType.create("cajita_" + n, DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 1 << 14, false, true,
                    RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_TEX_SHADER).setTextureState(new TextureStateShard(t, true, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }

        static RenderType cielo() {
            return RenderType.create("cajita_cielo", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 14, false, true,
                    RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE).setDepthTestState(NO_DEPTH_TEST).createCompositeState(false));
        }
    }

    // ------------------------------------------------------------------ ayudas

    static void punto(VertexConsumer v, PoseStack ps, double x, double y, double z, float u, float w, float r, float g, float b) {
        v.vertex(ps.last().pose(), (float) x, (float) y, (float) z).color(Mth.clamp(r, 0, 1), Mth.clamp(g, 0, 1), Mth.clamp(b, 0, 1), 1F).uv(u, w).endVertex();
    }

    /** Un resplandor que siempre mira a la cámara. */
    static void brillo(VertexConsumer v, PoseStack ps, Vec3 c, Vec3 der, Vec3 arr, double a, double b, float r, float g, float az) {
        punto(v, ps, c.x - der.x * a - arr.x * b, c.y - der.y * a - arr.y * b, c.z - der.z * a - arr.z * b, 0, 1, r, g, az);
        punto(v, ps, c.x + der.x * a - arr.x * b, c.y + der.y * a - arr.y * b, c.z + der.z * a - arr.z * b, 1, 1, r, g, az);
        punto(v, ps, c.x + der.x * a + arr.x * b, c.y + der.y * a + arr.y * b, c.z + der.z * a + arr.z * b, 1, 0, r, g, az);
        punto(v, ps, c.x - der.x * a + arr.x * b, c.y - der.y * a + arr.y * b, c.z - der.z * a + arr.z * b, 0, 0, r, g, az);
    }

    /** Un resplandor acostado en el suelo. */
    static void piso(VertexConsumer v, PoseStack ps, Vec3 c, double a, float r, float g, float az) {
        punto(v, ps, c.x - a, c.y, c.z - a, 0, 0, r, g, az);
        punto(v, ps, c.x - a, c.y, c.z + a, 0, 1, r, g, az);
        punto(v, ps, c.x + a, c.y, c.z + a, 1, 1, r, g, az);
        punto(v, ps, c.x + a, c.y, c.z - a, 1, 0, r, g, az);
    }

    // ------------------------------------------------------------------ el anillo

    static void luces(Cuento c, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 cam, Vec3 der, Vec3 arr) {
        float t = c.t;
        float R = Tiempos.radio(t), k = Tiempos.suave(Tiempos.OLA + 0.05F, Tiempos.OLA + 0.9F, t) * (1 - Tiempos.suave(Tiempos.OLA + Tiempos.OLA_DURA - 1.1F, Tiempos.OLA + Tiempos.OLA_DURA + 0.4F, t));
        if (c.cierre >= 0) {
            R = 46 * (1 - Tiempos.suave(0, Tiempos.CIERRA, c.cierre));
            k = Tiempos.suave(0, 0.5F, c.cierre) * (1 - Tiempos.suave(Tiempos.CIERRA - 0.5F, Tiempos.CIERRA, c.cierre)) * 0.7F;
        }
        if (k > 0.004F) {
            // al nacer, chiquita, es tenue: nada de fogonazos
            float luz = k * (0.25F + 0.75F * Tiempos.suave(1, 11, R));
            anillo(c, ps, buf, R, luz, Math.min(1, k * (0.75F + 0.25F * Tiempos.suave(1, 8, R))), t);
            // chispas de luz que brotan de la orilla
            VertexConsumer v = buf.getBuffer(GLOW);
            int n = Mth.clamp((int) (R * 14), 30, 420);
            for (int i = 0; i < n; i++) {
                float[] z = AZAR[i];
                float u = Mth.frac(t * (0.55F + 0.4F * z[1]) + z[2]);
                double g = Math.PI * 2 * (i + z[0]) / n, rr = R - 1.6 * u + 0.5 * (z[3] - 0.5);
                double x = c.centro.x + Math.cos(g) * rr, y = c.centro.z + Math.sin(g) * rr;
                float f = k * (float) Math.sin(Math.PI * u) * (0.45F + 0.55F * z[4]);
                // pegadas a la cámara no: se verían como un destello
                Vec3 oj = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                f *= (float) Mth.clamp((Math.hypot(x - oj.x, y - oj.z) - 2.2) / 2.5, oj.y - c.piso(x, y) > 4 ? 1 : 0, 1);
                double ta = 0.05 + 0.07 * z[5];
                boolean ro = z[6] < 0.45F;
                brillo(v, ps, new Vec3(x, c.piso(x, y) + 0.1 + (0.5 + 1.9 * z[7]) * u, y), der, arr, ta, ta, f, (ro ? 0.52F : 0.76F) * f, (ro ? 0.60F : 0.36F) * f);
            }
        }
        // la luz tibia que sale de la cajita
        float q = c.calor();
        if (q > 0.004F) {
            Vec3 o = c.centro.add(0, 0.47, 0);
            float p = q * (1 + 0.04F * Mth.sin(t * 2.3F) + 0.03F * Mth.sin(t * 5.1F));
            VertexConsumer v = buf.getBuffer(GLOW);
            brillo(v, ps, o.add(0, 0.06, 0), der, arr, 0.75, 0.62, 0.27F * p, 0.165F * p, 0.068F * p);
            brillo(v, ps, o.add(0, 0.25, 0), der, arr, 3.0, 2.4, 0.17F * p, 0.095F * p, 0.045F * p);
            piso(v, ps, c.centro.add(0, 0.02, 0), 3.4, 0.15F * p, 0.070F * p, 0.022F * p);
            // rayos finos que suben, girando muy despacio
            VertexConsumer w = buf.getBuffer(LRAYO);
            for (int i = 0; i < 9; i++) {
                double g = i * 0.698 + t * 0.11 + 0.3 * Math.sin(i * 5.3), abre = 0.30 + 0.16 * Math.sin(i * 2.7 + t * 0.35);
                float f = p * (0.075F + 0.05F * (float) Math.sin(t * 0.9 + i * 1.9));
                Vec3 base = o.add(Math.cos(g) * 0.12, 0, Math.sin(g) * 0.09), punta = o.add(Math.cos(g) * (0.2 + abre * 1.7), 1.75, Math.sin(g) * (0.2 + abre * 1.7));
                Vec3 lado = punta.subtract(base).cross(cam.subtract(base)).normalize();
                Vec3 a = lado.scale(0.035), b = lado.scale(0.24);
                punto(w, ps, base.x - a.x, base.y - a.y, base.z - a.z, 0, 1, f, 0.66F * f, 0.32F * f);
                punto(w, ps, base.x + a.x, base.y + a.y, base.z + a.z, 1, 1, f, 0.66F * f, 0.32F * f);
                punto(w, ps, punta.x + b.x, punta.y + b.y, punta.z + b.z, 1, 0, f, 0.66F * f, 0.32F * f);
                punto(w, ps, punta.x - b.x, punta.y - b.y, punta.z - b.z, 0, 0, f, 0.66F * f, 0.32F * f);
            }
            // chispitas doradas que suben de adentro
            v = buf.getBuffer(GLOW);
            for (int i = 0; i < 26; i++) {
                double vida = 2.6 + 0.5 * Math.sin(i * 3.1), u = Mth.frac(t / vida + i * 0.382), g = i * 2.399 + u * 1.5;
                float f = q * (float) (Math.sin(Math.PI * u) * 0.75);
                double ra = 0.10 + 0.42 * u * (0.5 + 0.5 * Math.sin(i * 7.7));
                brillo(v, ps, o.add(Math.cos(g) * ra, u * 1.5, Math.sin(g) * ra), der, arr, 0.028, 0.028, f, 0.74F * f, 0.38F * f);
            }
        }
        for (Cuento.Farol f : c.faroles) {
            float l = Float.isNaN(f.prende) ? 0 : Tiempos.suave(0, 1.3F, t - f.prende) * c.todo();
            if (l > 0.004F) {
                l *= 1 + 0.035F * Mth.sin(t * 3.1F + f.s * 2);
                Vec3 o = Escena.foco(c, f);
                VertexConsumer v = buf.getBuffer(GLOW);
                float n = 0.55F + 0.45F * c.noche();
                brillo(v, ps, o, der, arr, 0.42, 0.42, 0.46F * l, 0.28F * l, 0.11F * l);
                brillo(v, ps, o, der, arr, 1.5, 1.5, 0.17F * l * n, 0.095F * l * n, 0.036F * l * n);
                piso(v, ps, new Vec3(o.x, f.pos.getY() + 0.03, o.z), 2.2, 0.17F * l * n, 0.095F * l * n, 0.035F * l * n);
            }
        }
        luciernagas(c, ps, buf, cam, der, arr);
    }

    private static void anillo(Cuento c, PoseStack ps, MultiBufferSource buf, float R, float k, float tinte, float t) {
        int n = Mth.clamp((int) (R * 9), 48, 300);
        VertexConsumer v = buf.getBuffer(LCORTINA);
        double[][] p = new double[n + 1][];
        Vec3 ojo = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (int i = 0; i <= n; i++) {
            double g = Math.PI * 2 * i / n, rr = R + 0.16 * Math.sin(g * 9 + t * 1.7) + 0.10 * Math.sin(g * 23 - t * 2.3);
            double x = c.centro.x + Math.cos(g) * rr, z = c.centro.z + Math.sin(g) * rr;
            // de dorado a rosa, dando la vuelta despacio; y no toda la orilla brilla igual
            double m = 0.5 + 0.5 * Math.sin(g * 5 + t * 0.8 + Math.sin(g * 11)), f = 0.72 + 0.28 * Math.sin(g * 17 + t * 2.1) * Math.sin(g * 6 - t);
            // las cortinas se desvanecen al pasar por la cámara (si no, pintaban toda la pantalla y se cortaban de golpe)
            double cd = Mth.clamp((Math.hypot(x - ojo.x, z - ojo.z) - 1.7) / 3.2, 0, 1);
            p[i] = new double[]{x, z, Math.cos(g), Math.sin(g), m, f, 0, ojo.y - c.piso(x, z) > 2.5 ? 1 : cd * cd * (3 - 2 * cd)};
        }
        // el alto sigue al suelo, sin escalones bruscos
        for (int i = 0; i <= n; i++) {
            double s = 0;
            for (int j = -2; j <= 2; j++) {
                double[] q = p[Math.floorMod(i + j, n)];
                s += c.piso(q[0], q[1]);
            }
            p[i][6] = s / 5;
        }
        double alza = Math.min(1.7, 0.35 + R * 0.09);
        for (int i = 0; i < n; i++) {
            double[] a = p[i], b = p[i + 1];
            // una cortina bajita de luz (tres, cada vez más atrás y más tenues)
            for (int j = 0; j < 4; j++) {
                double at = j * 0.5, h = (j == 0 ? 0.42 : 1.55 - j * 0.22) * alza;
                float q = k * (j == 0 ? 0.42F : 0.24F - 0.05F * j);
                float[] ca = color(a[4], q * (float) (a[5] * a[7])), cb = color(b[4], q * (float) (b[5] * b[7]));
                punto(v, ps, a[0] - a[2] * at, a[6] + 0.02, a[1] - a[3] * at, 0, 1, ca[0], ca[1], ca[2]);
                punto(v, ps, b[0] - b[2] * at, b[6] + 0.02, b[1] - b[3] * at, 1, 1, cb[0], cb[1], cb[2]);
                punto(v, ps, b[0] - b[2] * at, b[6] + h, b[1] - b[3] * at, 1, 0, cb[0], cb[1], cb[2]);
                punto(v, ps, a[0] - a[2] * at, a[6] + h, a[1] - a[3] * at, 0, 0, ca[0], ca[1], ca[2]);
            }
            // y en el suelo, una estela que se apaga hacia adentro
            double la = Math.min(6, R * 0.5);
            float[] ca = color(a[4], k * 0.16F * (float) a[5]), cb = color(b[4], k * 0.16F * (float) b[5]);
            punto(v, ps, a[0] + a[2] * 0.22, a[6] + 0.035, a[1] + a[3] * 0.22, 0, 1, ca[0], ca[1], ca[2]);
            punto(v, ps, b[0] + b[2] * 0.22, b[6] + 0.035, b[1] + b[3] * 0.22, 1, 1, cb[0], cb[1], cb[2]);
            punto(v, ps, b[0] - b[2] * la, b[6] + 0.035, b[1] - b[3] * la, 1, 0, cb[0], cb[1], cb[2]);
            punto(v, ps, a[0] - a[2] * la, a[6] + 0.035, a[1] - a[3] * la, 0, 0, ca[0], ca[1], ca[2]);
        }
        // la misma orilla en color (no solo luz): así también se ve sobre la nieve blanca
        v = buf.getBuffer(ORILLA);
        for (int i = 0; i < n; i++) {
            double[] a = p[i], b = p[i + 1];
            double[][] fr = {{0.55, 0, -Math.min(6.5, R * 0.45), 0, 0.92}, {0.02, 1.25 * alza, 0.02, 0, 0.72}};
            for (double[] o : fr) {
                double[][] e = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                for (double[] q : e) {
                    double[] z = q[0] == 0 ? a : b;
                    boolean lejos = q[1] == 1;
                    double se = o[1] == 0 ? lejos ? o[2] : o[0] : o[0], y = o[1] == 0 ? 0.045 : lejos ? o[1] : 0.02;
                    float f = Mth.clamp(tinte * (float) (o[4] * z[5] * (o[1] == 0 ? 1 : z[7])), 0, 1), m = (float) z[4];
                    v.vertex(ps.last().pose(), (float) (z[0] + z[2] * se), (float) (z[6] + y), (float) (z[1] + z[3] * se)).color(1F, 0.74F - 0.24F * m, 0.42F + 0.30F * m, f).uv((float) q[0], lejos ? 0 : 1).endVertex();
                }
            }
        }
    }

    private static float[] color(double m, float f) {
        return new float[]{f * (float) (1.0), f * (float) (0.70 - 0.24 * m), f * (float) (0.32 + 0.28 * m)};
    }

    // ------------------------------------------------------------------ pétalos

    private static final int N = 3800;
    private static final float[][] AZAR = new float[N][8];

    static {
        Random a = new Random(5);
        for (float[] f : AZAR) {
            for (int i = 0; i < 8; i++) {
                f[i] = a.nextFloat();
            }
        }
    }

    /** Los que levanta la ola al pasar y, después, unos cuantos que siguen cayendo por todos lados. */
    static void petalos(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam) {
        float t = c.t;
        if (t < Tiempos.OLA || c.cierre > 1) {
            return;
        }
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(PETALO));
        if (c.cierre < 0) {
            for (int i = 0; i < N; i++) {
                float[] z = AZAR[i];
                double ra = Tiempos.RADIO * Math.sqrt(0.0006 + 0.9994 * z[0]);
                float nace = Tiempos.llega(ra) - 0.05F, vida = 2.4F + 1.8F * z[1], e = (t - nace) / vida;
                if (e <= 0 || e >= 1) {
                    continue;
                }
                double g = z[2] * Math.PI * 2, s = e * vida, emp = 2.0 * (1 - Math.exp(-s * 1.4)), rr = ra + emp * (0.5 + z[3]);
                double x = c.centro.x + Math.cos(g) * rr + 0.25 * Math.sin(s * 3 + z[4] * 6), zz = c.centro.z + Math.sin(g) * rr + 0.25 * Math.cos(s * 2.6 + z[5] * 6);
                double y = c.piso(c.centro.x + Math.cos(g) * ra, c.centro.z + Math.sin(g) * ra) + 0.08 + (0.75 + 1.9 * z[6]) * Math.sin(Math.PI * Math.min(1, e * 1.02)) * (1 - 0.25 * e);
                double cd = Math.sqrt((x - cam.x) * (x - cam.x) + (y - cam.y) * (y - cam.y) + (zz - cam.z) * (zz - cam.z));
                uno(v, ps, x, y, zz, s, z, (float) (Math.min(1, Math.min(e * 8, (1 - e) * 5)) * Mth.clamp((cd - 1.3) / 1.2, 0, 1)), cam, c);
            }
        }
        // los que siguen cayendo: una nube fija alrededor de quien mira, solo donde ya hay flores
        float q = c.color() * c.todo();
        if (q > 0.05F) {
            double A = 30, H = 11;
            for (int i = 0; i < 420 * q; i++) {
                float[] z = AZAR[i];
                double cae = 0.55 + 0.35 * z[3];
                double x = cam.x + (Mth.positiveModulo(z[0] * A + t * 0.35 - cam.x, A) - A / 2) + 0.5 * Math.sin(t * 0.9 + z[4] * 6.3), zz = cam.z + (Mth.positiveModulo(z[1] * A + t * 0.12 - cam.z, A) - A / 2) + 0.4 * Math.cos(t * 0.7 + z[5] * 6.3);
                double base = c.caja.getY(), y = base + Mth.positiveModulo(z[2] * H - t * cae, H);
                double d = Math.hypot(x - c.centro.x, zz - c.centro.z), cd = Math.sqrt((x - cam.x) * (x - cam.x) + (y - cam.y) * (y - cam.y) + (zz - cam.z) * (zz - cam.z));
                // cerca de la cámara no (taparían a los personajes)
                float e = (float) (Mth.clamp((cd - 1.8) / 1.2, 0, 1) * Mth.clamp((Tiempos.radio(t) - d) / 4, 0, 1) * Mth.clamp((y - base - c.piso(x, zz) + c.caja.getY()) * 3, 0, 1) * Mth.clamp((base + H - y) / 2, 0, 1));
                if (e > 0.03F) {
                    uno(v, ps, x, y, zz, t + z[6] * 20, z, e, cam, c);
                }
            }
        }
    }

    private static void uno(VertexConsumer v, PoseStack ps, double x, double y, double z, double s, float[] a, float e, Vec3 cam, Cuento c) {
        float tam = (0.055F + 0.040F * a[7]) * e;
        Quaternionf q = new Quaternionf().rotationXYZ((float) (s * (1.1 + a[1]) + a[4] * 6), (float) (s * 0.9 + a[5] * 6), (float) (s * (0.7 + a[2]) + a[6] * 6));
        org.joml.Vector3f p = new org.joml.Vector3f(), n = q.transform(new org.joml.Vector3f(0, 0, 1));
        // rosa, crema o dorado pálido
        float r = 1, g = a[7] < 0.62F ? 0.66F + 0.16F * a[3] : a[7] < 0.88F ? 0.94F : 0.82F, b = a[7] < 0.62F ? 0.74F + 0.14F * a[3] : a[7] < 0.88F ? 0.86F : 0.52F;
        int luz = LightTexture.pack(3, 15), k = (int) (a[0] * 3.99F);
        float u0 = (k & 1) * 0.5F, w0 = (k >> 1) * 0.5F;
        float[][] es = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] o : es) {
            q.transform(p.set(o[0] * tam, o[1] * tam, 0));
            v.vertex(ps.last().pose(), (float) (x + p.x), (float) (y + p.y), (float) (z + p.z)).color(r, g, b, 1F).uv(u0 + (o[0] + 1) / 4, w0 + (o[1] + 1) / 4).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(luz).normal(ps.last().normal(), n.x * 0.3F, 0.95F, n.z * 0.3F).endVertex();
        }
    }

    /** Copos finos que caen despacio alrededor de quien mira (nunca pegados a la cámara). */
    static void nieve(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam, Vec3 der, Vec3 arr, float q) {
        VertexConsumer v = buf.getBuffer(COPO);
        double A = 26, H = 14, t = com.axeliscore.plat.Reloj.nanos() % 3_600_000_000_000L / 1e9;
        for (int i = 0; i < 2600; i++) {
            float[] z = AZAR[i];
            double va = 0.75 + 0.55 * z[3];
            double dx = Mth.positiveModulo(z[0] * A + t * 0.42 - cam.x, A) - A / 2 + 0.25 * Math.sin(t * 0.8 + z[4] * 6.3), dz = Mth.positiveModulo(z[1] * A + t * 0.16 - cam.z, A) - A / 2 + 0.25 * Math.cos(t * 0.7 + z[5] * 6.3);
            double dy = Mth.positiveModulo(z[2] * H - t * va - cam.y, H) - H / 2, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float f = q * (float) (Mth.clamp((d - 1.6) / 1.4, 0, 1) * Mth.clamp((A / 2 - Math.max(Math.abs(dx), Math.abs(dz))) / 3, 0, 1) * Mth.clamp((H / 2 - Math.abs(dy)) / 1.5, 0, 1)) * (0.45F + 0.45F * z[6]);
            if (f > 0.02F && cam.y + dy > c.piso(cam.x + dx, cam.z + dz)) {
                double a = 0.020 + 0.022 * z[7];
                Vec3 p = new Vec3(cam.x + dx, cam.y + dy, cam.z + dz);
                for (int k = 0; k < 4; k++) {
                    double sx = k == 0 || k == 3 ? -a : a, sy = k < 2 ? -a : a;
                    v.vertex(ps.last().pose(), (float) (p.x + der.x * sx + arr.x * sy), (float) (p.y + der.y * sx + arr.y * sy), (float) (p.z + der.z * sx + arr.z * sy)).color(0.95F, 0.97F, 1F, f)
                            .uv(sx > 0 ? 1 : 0, sy > 0 ? 0 : 1).endVertex();
                }
            }
        }
    }

    private static void luciernagas(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam, Vec3 der, Vec3 arr) {
        float q = c.noche() * c.todo();
        if (q < 0.02F) {
            return;
        }
        VertexConsumer v = buf.getBuffer(GLOW);
        for (int i = 0; i < 110; i++) {
            float[] z = AZAR[i + 500];
            double s = -4 + 40 * z[0], w = (z[1] - 0.5) * 34, t = c.t;
            if (Math.abs(w) < 2.2) {
                w += Math.signum(w) * 2.2;
            }
            Vec3 p = c.en(s + 0.9 * Math.sin(t * 0.31 + z[2] * 6), w + 0.9 * Math.cos(t * 0.27 + z[3] * 6), 0);
            float f = q * (float) Math.pow(0.5 + 0.5 * Math.sin(t * (0.7 + z[4]) + z[5] * 6), 2) * 0.62F;
            if (f > 0.02F) {
                brillo(v, ps, new Vec3(p.x, c.piso(p.x, p.z) + 0.5 + 1.5 * z[6] + 0.25 * Math.sin(t * 0.6 + z[7] * 6), p.z), der, arr, 0.075, 0.075, f, 0.80F * f, 0.34F * f);
            }
        }
    }

    // ------------------------------------------------------------------ el cielo

    private static final float[][] ESTRELLAS = new float[1100][];

    static {
        Random a = new Random(140);
        for (int i = 0; i < ESTRELLAS.length; i++) {
            double g = a.nextDouble() * Math.PI * 2, e = 0.02 + Math.pow(a.nextDouble(), 1.25) * 1.45;
            boolean via = i > 640;
            if (via) {
                // una franja más tupida, como la vía láctea
                double u = (a.nextDouble() - 0.5) * 3.0, w = a.nextGaussian() * 0.13;
                double x = Math.sin(u) * 0.9, y = Math.cos(u) * 0.75 + 0.12, z = 0.35 * Math.sin(u) + w + 0.1;
                double l = Math.sqrt(x * x + y * y + z * z);
                if (y / l < 0.04) {
                    y = 0.04 * l + a.nextDouble() * 0.2;
                }
                ESTRELLAS[i] = new float[]{(float) (x / l), (float) (y / l), (float) (z / l), 0.30F + a.nextFloat() * 0.35F, 0.34F + 0.5F * a.nextFloat(), 0.5F + a.nextFloat() * 1.4F, a.nextFloat() * 6.28F};
            } else {
                ESTRELLAS[i] = new float[]{(float) (Math.cos(e) * Math.cos(g)), (float) Math.sin(e), (float) (Math.cos(e) * Math.sin(g)), 0.45F + a.nextFloat() * a.nextFloat() * a.nextFloat() * 1.9F,
                        0.55F + 0.45F * a.nextFloat(), 0.5F + a.nextFloat() * 1.5F, a.nextFloat() * 6.28F};
            }
        }
    }

    /** Con la pila girada como la cámara y sin mover: el cielo está infinitamente lejos. */
    static void cielo(Cuento c, PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 der, Vec3 arr) {
        float k = c.color(), n = c.noche();
        if (k <= 0.003F) {
            return;
        }
        double haciaF = Math.atan2(c.f.getStepZ(), c.f.getStepX());
        RenderSystem.depthMask(false);
        VertexConsumer v = buf.getBuffer(CIELO);
        // de abajo hacia arriba: alto (radianes), color de la tarde, fuerza; y color de la noche, fuerza
        float[][] q = {
                {-0.12F, 1.00F, 0.70F, 0.42F, 1.00F, 0.34F, 0.22F, 0.38F, 0.92F},
                {0.00F, 1.00F, 0.72F, 0.46F, 1.00F, 0.36F, 0.23F, 0.40F, 0.92F},
                {0.07F, 1.00F, 0.66F, 0.52F, 1.00F, 0.27F, 0.19F, 0.38F, 0.92F},
                {0.18F, 0.98F, 0.59F, 0.60F, 0.98F, 0.17F, 0.14F, 0.34F, 0.92F},
                {0.36F, 0.88F, 0.56F, 0.70F, 0.94F, 0.09F, 0.095F, 0.27F, 0.92F},
                {0.62F, 0.66F, 0.52F, 0.76F, 0.88F, 0.05F, 0.065F, 0.20F, 0.92F},
                {1.00F, 0.48F, 0.49F, 0.78F, 0.84F, 0.032F, 0.045F, 0.15F, 0.92F},
                {1.571F, 0.42F, 0.47F, 0.76F, 0.82F, 0.025F, 0.038F, 0.13F, 0.92F}};
        int m = 48;
        for (int i = 0; i < m; i++) {
            double a = Math.PI * 2 * i / m, b = Math.PI * 2 * (i + 1) / m;
            for (int j = 0; j < q.length - 1; j++) {
                esquina(v, ps, a, q[j], k, n, haciaF);
                esquina(v, ps, b, q[j], k, n, haciaF);
                esquina(v, ps, b, q[j + 1], k, n, haciaF);
                esquina(v, ps, a, q[j + 1], k, n, haciaF);
            }
        }
        buf.endBatch(CIELO);
        VertexConsumer g = buf.getBuffer(GLOW);
        // el sol tibio, bajando al fondo del lago
        float s = k * (1 - Tiempos.suave(0, 0.55F, n));
        if (s > 0.003F) {
            double el = 0.20 - 0.30 * n;
            Vec3 o = new Vec3(Math.cos(el) * Math.cos(haciaF) * 90, Math.sin(el) * 90, Math.cos(el) * Math.sin(haciaF) * 90);
            brillo(g, ps, o, der, arr, 74, 40, 0.24F * s, 0.115F * s, 0.055F * s);
            brillo(g, ps, o, der, arr, 27, 24, 0.34F * s, 0.20F * s, 0.10F * s);
            brillo(g, ps, o, der, arr, 8.5, 8.5, 0.95F * s, 0.72F * s, 0.42F * s);
        }
        float e = Tiempos.suave(0.35F, 1, n);
        if (e > 0.003F) {
            for (float[] z : ESTRELLAS) {
                float f = z[4] * e * (0.82F + 0.18F * Mth.sin(c.t * z[5] + z[6]));
                brillo(g, ps, new Vec3(z[0] * 100, z[1] * 100, z[2] * 100), der, arr, z[3] * 0.42, z[3] * 0.42, 0.95F * f, 0.92F * f, f);
            }
        }
        buf.endBatch(GLOW);
        RenderSystem.depthMask(true);
    }

    private static void esquina(VertexConsumer v, PoseStack ps, double a, float[] q, float k, float n, double f) {
        double el = q[0], sol = 0.5 + 0.5 * Math.cos(a - f);
        // hacia el sol, más dorado; del otro lado, más lila
        float lila = (float) (1 - sol) * (1 - n) * 0.55F * (float) Math.max(0, 1 - el);
        float r = Mth.lerp(n, Mth.lerp(lila, q[1], 0.78F), q[5]), g = Mth.lerp(n, Mth.lerp(lila, q[2], 0.56F), q[6]), b = Mth.lerp(n, Mth.lerp(lila, q[3], 0.74F), q[7]);
        v.vertex(ps.last().pose(), (float) (Math.cos(el) * Math.cos(a) * 95), (float) (Math.sin(el) * 95), (float) (Math.cos(el) * Math.sin(a) * 95)).color(r, g, b, k * Mth.lerp(n, q[4], q[8])).endVertex();
    }
}
