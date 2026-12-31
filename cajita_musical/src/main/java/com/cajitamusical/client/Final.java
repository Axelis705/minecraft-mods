package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Escenario;
import com.cajitamusical.Regalo;
import com.cajitamusical.Tiempos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** El final: las linternas que escriben los dos nombres con un corazón en medio, su reflejo en el lago, y la carta. */
final class Final {
    private Final() {
    }

    static final ResourceLocation PAPEL = CajitaMusical.rl("textures/entity/papel.png"), CARTA = CajitaMusical.rl("textures/entity/carta.png");
    /** Cuándo empiezan a subir, cuánto tardan en acomodarse y cuándo baja la carta (segundos desde el final). */
    static final float SUBEN = 3.0F, ACOMODAN = 7.4F, FORMADO = SUBEN + ACOMODAN + 2.0F, BAJA = 17;

    /** Letras de 5 x 7 (cada renglón, 5 bits). */
    private static final String ABC = "ABCDEFGHIJKLMNÑOPQRSTUVWXYZ0123456789&-. ";
    private static final int[][] LETRAS = {{14, 17, 17, 31, 17, 17, 17}, {30, 17, 17, 30, 17, 17, 30}, {14, 17, 16, 16, 16, 17, 14}, {30, 17, 17, 17, 17, 17, 30}, {31, 16, 16, 30, 16, 16, 31},
            {31, 16, 16, 30, 16, 16, 16}, {14, 17, 16, 23, 17, 17, 15}, {17, 17, 17, 31, 17, 17, 17}, {14, 4, 4, 4, 4, 4, 14}, {7, 2, 2, 2, 2, 18, 12}, {17, 18, 20, 24, 20, 18, 17},
            {16, 16, 16, 16, 16, 16, 31}, {17, 27, 21, 21, 17, 17, 17}, {17, 25, 21, 19, 17, 17, 17}, {14, 0, 17, 25, 21, 19, 17}, {14, 17, 17, 17, 17, 17, 14}, {30, 17, 17, 30, 16, 16, 16},
            {14, 17, 17, 17, 21, 18, 13}, {30, 17, 17, 30, 20, 18, 17}, {15, 16, 16, 14, 1, 1, 30}, {31, 4, 4, 4, 4, 4, 4}, {17, 17, 17, 17, 17, 17, 14}, {17, 17, 17, 17, 17, 10, 4},
            {17, 17, 17, 21, 21, 21, 10}, {17, 17, 10, 4, 10, 17, 17}, {17, 17, 10, 4, 4, 4, 4}, {31, 1, 2, 4, 8, 16, 31}, {14, 17, 19, 21, 25, 17, 14}, {4, 12, 4, 4, 4, 4, 14},
            {14, 17, 1, 2, 4, 8, 31}, {31, 2, 4, 2, 1, 17, 14}, {2, 6, 10, 18, 31, 2, 2}, {31, 16, 30, 1, 1, 17, 14}, {6, 8, 16, 30, 17, 17, 14}, {31, 1, 2, 4, 8, 8, 8}, {14, 17, 17, 14, 17, 17, 14},
            {14, 17, 17, 15, 1, 2, 12}, {12, 18, 20, 8, 21, 18, 13}, {0, 0, 0, 14, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 4}, {0, 0, 0, 0, 0, 0, 0}};
    private static final String[] CORAZON = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};

    /** Una linterna del cielo: a dónde va, cuándo sale, qué tan rosa. */
    private record Linterna(float x, float y, float sale, float rosa, float z, float[] azar, boolean suelta) {
    }

    private static List<Linterna> linternas = List.of();
    private static String hechas = "";
    static float vuelo;
    static float celda = 1.45F;

    private static int columnas(String s) {
        return Math.max(1, s.length() * 6 - 1);
    }

    /** Todas las linternas, en el plano del cielo (x a la derecha de quien mira, y hacia arriba desde el agua). */
    static List<Linterna> linternas() {
        String a = limpio(Regalo.nombre(0)), b = limpio(Regalo.nombre(1));
        if (hechas.equals(a + "|" + b)) {
            return linternas;
        }
        hechas = a + "|" + b;
        List<Linterna> l = new ArrayList<>();
        Random r = new Random(77);
        int max = Math.max(columnas(a), columnas(b));
        // que quepan completos en un video vertical, por largos que sean
        celda = Math.min(1.45F, 27F / max);
        float esp = 1.4F, y = 7.5F;
        renglon(l, b, y, 0, r);
        y += (7 + esp) * celda;
        float cc = Math.max(celda, 0.9F);
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 7; j++) {
                if (CORAZON[i].charAt(j) == '#') {
                    l.add(una((j - 3) * cc, y + (5 - i) * cc, 1, r));
                }
            }
        }
        y += 6 * cc + esp * celda;
        renglon(l, a, y, 0, r);
        // otras que se quedan flotando lejos, a los lados y atrás
        for (int i = 0; i < 46; i++) {
            float x = (17 + r.nextFloat() * 42) * (r.nextBoolean() ? 1 : -1);
            l.add(new Linterna(x, 6 + r.nextFloat() * 34, r.nextFloat() * 6, r.nextFloat() < 0.25F ? 0.7F : 0, 8 + r.nextFloat() * 40, azar(r), true));
        }
        return linternas = l;
    }

    private static String limpio(String s) {
        StringBuilder o = new StringBuilder();
        for (char c : s.toCharArray()) {
            char k = c == 'Ñ' ? c : Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0);
            if (ABC.indexOf(k) >= 0) {
                o.append(k);
            }
        }
        return o.length() == 0 ? " " : o.toString();
    }

    private static float[] azar(Random r) {
        float[] f = new float[6];
        for (int i = 0; i < 6; i++) {
            f[i] = r.nextFloat();
        }
        return f;
    }

    private static Linterna una(float x, float y, float rosa, Random r) {
        return new Linterna(x, y, r.nextFloat() * 2.0F, rosa, 0, azar(r), false);
    }

    private static void renglon(List<Linterna> l, String s, float y, float rosa, Random r) {
        float x0 = -(columnas(s) - 1) / 2F;
        for (int k = 0; k < s.length(); k++) {
            int[] d = LETRAS[ABC.indexOf(s.charAt(k))];
            for (int i = 0; i < 7; i++) {
                for (int j = 0; j < 5; j++) {
                    if ((d[i] >> 4 - j & 1) == 1) {
                        l.add(una((x0 + k * 6 + j) * celda, y + (6 - i) * celda, rosa, r));
                    }
                }
            }
        }
    }

    /** A qué distancia de la cajita queda el letrero. */
    static final double LEJOS = 82;

    /** Dónde va esa linterna ahora: {lugar, tamaño (0..1), qué tan formada}. */
    private static Object[] ahora(Cuento c, Linterna l, float agua) {
        float t = c.fin - SUBEN - l.sale, k = Mth.clamp(t / ACOMODAN, 0, 1), e = k * k * (3 - 2 * k);
        e = e * 0.5F + 0.5F * Tiempos.suave(0, 1, k);
        float[] z = l.azar;
        // salen del agua, repartidas, y suben meciéndose
        double x0 = (z[0] - 0.5) * 26 + l.x * 0.35, y0 = agua + 0.4, s0 = 50 + z[1] * 26, x1 = l.x, y1 = agua + l.y, s1 = LEJOS + l.z;
        double q = 1 - e, m = Math.sin(Math.PI * e);
        double x = x0 * q + x1 * e + m * 2.6 * Math.sin(t * 0.55 + z[2] * 6.3), s = s0 * q + s1 * e + m * 2.0 * Math.cos(t * 0.45 + z[3] * 6.3), y = y0 * q + y1 * e + m * 1.2 * Math.sin(t * 0.7 + z[4] * 6.3);
        // ya en su lugar, un vaivén casi imperceptible
        double v = l.suelta ? 0.5 : 0.035;
        x += v * e * Math.sin(c.fin * 0.5 + z[5] * 6.3);
        y += v * e * Math.cos(c.fin * 0.42 + z[2] * 6.3) + (l.suelta ? 0.12 * Math.max(0, t - ACOMODAN) : 0);
        // (videos) ya después de los nombres: cada una sigue su camino hacia arriba
        if (vuelo > 0 && !l.suelta) {
            double q2 = vuelo * vuelo / (vuelo + 6);
            y += q2 * (0.9 + 1.5 * z[0]);
            x += q2 * (z[1] - 0.5) * 3.4 + Math.signum(z[3] - 0.5) * Math.min(6, q2);
            s += q2 * (z[2] - 0.3) * 2;
        }
        return new Object[]{c.en(s, x, y - c.caja.getY()), Tiempos.suave(0, 1.4F, t) * c.todo(), e};
    }

    static float agua(Cuento c) {
        return c.caja.getY() - 1 + 0.89F;
    }

    /** El papel de las linternas (sólido). */
    static void papel(Cuento c, PoseStack ps, MultiBufferSource buf) {
        if (c.fin < SUBEN) {
            return;
        }
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(PAPEL));
        float ag = agua(c);
        for (Linterna l : linternas()) {
            Object[] a = ahora(c, l, ag);
            float k = (Float) a[1];
            if (k <= 0.01F) {
                continue;
            }
            Vec3 p = (Vec3) a[0];
            float tam = (l.suelta ? 0.95F : 0.80F * celda) * k;
            ps.pushPose();
            ps.translate(p.x, p.y, p.z);
            ps.mulPose(new Quaternionf().rotationY(l.azar[0] * 0.5F + 0.12F * Mth.sin(c.fin * 0.4F + l.azar[1] * 6)));
            float w = tam * 0.42F, b = tam * 0.33F, h = tam * 1.02F, f = 1 + 0.05F * Mth.sin(c.fin * 5 + l.azar[2] * 9);
            float[] ab = l.rosa > 0 ? new float[]{1.0F * f, 0.70F * f, 0.62F * f} : new float[]{1.0F * f, 0.86F * f, 0.50F * f}, ar = l.rosa > 0 ? new float[]{1.0F * f, 0.34F * f, 0.42F * f} : new float[]{
                    0.99F * f, 0.60F * f, 0.24F * f};
            float[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
            for (int i = 0; i < 4; i++) {
                float[] m = q[i], n = q[(i + 1) % 4];
                vert(v, ps, m[0] * b, -h / 2, m[1] * b, 0, 1, ab, LightTexture.FULL_BRIGHT, 0, 1, 0);
                vert(v, ps, n[0] * b, -h / 2, n[1] * b, 1, 1, ab, LightTexture.FULL_BRIGHT, 0, 1, 0);
                vert(v, ps, n[0] * w, h / 2, n[1] * w, 1, 0, ar, LightTexture.FULL_BRIGHT, 0, 1, 0);
                vert(v, ps, m[0] * w, h / 2, m[1] * w, 0, 0, ar, LightTexture.FULL_BRIGHT, 0, 1, 0);
            }
            ps.popPose();
        }
    }

    static void vert(VertexConsumer v, PoseStack ps, float x, float y, float z, float u, float w, float[] c, int luz, float nx, float ny, float nz) {
        v.vertex(ps.last().pose(), x, y, z).color(Mth.clamp(c[0], 0, 1), Mth.clamp(c[1], 0, 1), Mth.clamp(c[2], 0, 1), 1F).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz)
                .normal(ps.last().normal(), nx, ny, nz).endVertex();
    }

    /** Sus resplandores y su reflejo en el lago. */
    static void luces(Cuento c, PoseStack ps, MultiBufferSource buf, Vec3 cam, Vec3 der, Vec3 arr) {
        if (c.fin < SUBEN) {
            return;
        }
        VertexConsumer v = buf.getBuffer(Efectos.GLOW);
        double ag = agua(c);
        boolean conShaders = com.axeliscore.shaders.client.ShadersCore.activos() && com.axeliscore.shaders.client.ShadersCore.calidad() >= 1;
        for (Linterna l : linternas()) {
            Object[] a = ahora(c, l, (float) ag);
            float k = (Float) a[1];
            if (k <= 0.01F) {
                continue;
            }
            Vec3 p = (Vec3) a[0];
            float tam = (l.suelta ? 0.95F : 0.80F * celda), f = k * (1 + 0.05F * Mth.sin(c.fin * 4.3F + l.azar[3] * 8));
            float r = 0.36F * f, g = (l.rosa > 0 ? 0.115F : 0.20F) * f, b = (l.rosa > 0 ? 0.135F : 0.065F) * f;
            Efectos.brillo(v, ps, p, der, arr, tam * 1.55, tam * 1.55, r, g, b);
            if (!conShaders) {
                // con los shaders, el agua ya las refleja
                reflejo(c, v, ps, cam, p, der, tam * 0.55, tam * 0.62, 0.78F * f, (l.rosa > 0 ? 0.30F : 0.52F) * f, (l.rosa > 0 ? 0.33F : 0.20F) * f, l.azar[4], ag);
            }
            reflejo(c, v, ps, cam, p, der, tam * 2.2, tam * 3.4, r * 0.62F, g * 0.62F, b * 0.62F, l.azar[4], ag);
        }
    }

    /** El reflejo de verdad: el punto espejeado bajo el agua, llevado por la línea de vista hasta la superficie, con un poco de ola. */
    private static void reflejo(Cuento c, VertexConsumer v, PoseStack ps, Vec3 cam, Vec3 p, Vec3 der, double a, double b, float r, float g, float az, float fase, double ag) {
        double ola = 0.22 * a * Math.sin(c.fin * 0.9 + fase * 6 + p.y * 0.6);
        double[][] q = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        Vec3[] o = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double x = p.x + der.x * (q[i][0] * a + ola), y = 2 * ag - p.y + q[i][1] * b, z = p.z + der.z * (q[i][0] * a + ola);
            if (y > ag - 0.05 || cam.y <= ag + 0.05) {
                return;
            }
            double s = (cam.y - ag - 0.025) / (cam.y - y);
            o[i] = new Vec3(cam.x + (x - cam.x) * s, cam.y + (y - cam.y) * s, cam.z + (z - cam.z) * s);
            // solo en el agua
            Vec3 d = o[i].subtract(c.centro);
            double l = d.x * c.f.getStepX() + d.z * c.f.getStepZ(), w = d.x * c.r.getStepX() + d.z * c.r.getStepZ();
            if (l < Escenario.orilla(w) + 0.6) {
                return;
            }
        }
        for (int i = 0; i < 4; i++) {
            Efectos.punto(v, ps, o[i].x, o[i].y, o[i].z, (float) (q[i][0] + 1) / 2, (float) (q[i][1] + 1) / 2, r * 0.95F, g * 0.95F, az * 0.95F);
        }
    }

    // ------------------------------------------------------------------ la carta

    private static final Style LETRA = Style.EMPTY.withFont(CajitaMusical.rl("carta"));

    /**
     * Baja meciéndose, se abre el sobre, sale la hoja y crece hasta poder leerse. {@code t} = segundos desde que aparece. La pila está en el
     * lugar donde se queda (el centro de la hoja); el frente mira a +Z.
     */
    static void carta(PoseStack ps, MultiBufferSource buf, float t, int luz, float tam) {
        if (t <= 0) {
            return;
        }
        float baja = Tiempos.suave(0, 5.2F, t), q = 1 - baja, abre = Tiempos.suave(5.4F, 6.5F, t), sale = Tiempos.suave(6.3F, 7.7F, t), crece = Tiempos.suave(7.1F, 8.8F, t), quieta = Tiempos.suave(7, 9, t);
        float v = c(1 - 0.75F * quieta);
        ps.pushPose();
        ps.scale(tam, tam, tam);
        ps.translate(q * 1.4 * Math.sin(t * 1.25), 5.2 * q + 0.03 * Math.sin(t * 1.1) * v, q * 0.8 * Math.cos(t * 0.9) - 0.5 * q);
        ps.mulPose(new Quaternionf().rotationZYX(0.30F * q * (float) Math.sin(t * 1.25 + 1) + 0.012F * (float) Math.sin(t * 0.9) * v, 0.55F * q * (float) Math.sin(t * 0.8), -0.5F * q + 0.18F * q * (float) Math.sin(t * 1.6)));
        VertexConsumer b = buf.getBuffer(RenderType.entityCutoutNoCull(CARTA));
        float[] w = {1, 1, 1};
        // el sobre se va quedando abajo y atrás
        float sy = -0.95F * crece - 0.10F * sale, se = 1 - 0.35F * crece;
        ps.pushPose();
        ps.translate(0, sy, -0.05F - 0.10F * crece);
        ps.scale(se * 0.95F, se * 0.95F, se);
        float ax = 0.46F, ay = 0.32F;
        hoja(b, ps, -ax, -ay, ax, ay, 0, 0, 0, 0.5F, 0.35F, w, luz);                     // atrás del sobre (por dentro)
        // la solapa: triangulito que gira hacia arriba
        ps.pushPose();
        ps.translate(0, ay, 0.022F);
        ps.mulPose(new Quaternionf().rotationX(-3.05F * abre));
        hoja(b, ps, -ax, -0.36F, ax, 0, 0, 0.5F, 0.5F, 1, 0.75F, w, luz);
        ps.popPose();
        hoja(b, ps, -ax, -ay, ax, ay, 0.016F, 0.5F, 0, 1, 0.35F, w, luz);                // el frente (con la muesca)
        ps.popPose();
        // la hoja
        if (abre > 0.3F) {
            float e = 0.80F + 0.62F * crece, y = sy * (1 - sale) + (0.34F * (1 - crece)) * sale;
            ps.pushPose();
            ps.translate(0, y, -0.02F + 0.12F * crece);
            ps.scale(e, e, 1);
            float hx = 0.5F, hy = 0.30F + 0.17F * crece;
            hoja(b, ps, -hx, -hy, hx, hy, 0, 0, 0.36F, 0.5F, 0.74F, w, luz);
            if (sale > 0.5F) {
                texto(ps, buf, Regalo.carta(), hx * 2 * 0.80F, hy * 2 * 0.62F, crece, luz);
            }
            ps.popPose();
        }
        ps.popPose();
    }

    private static float c(float x) {
        return Mth.clamp(x, 0, 1);
    }

    private static void hoja(VertexConsumer v, PoseStack ps, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, float[] c, int luz) {
        vert(v, ps, x0, y0, z, u0, v1, c, luz, 0, 0, 1);
        vert(v, ps, x1, y0, z, u1, v1, c, luz, 0, 0, 1);
        vert(v, ps, x1, y1, z, u1, v0, c, luz, 0, 0, 1);
        vert(v, ps, x0, y1, z, u0, v0, c, luz, 0, 0, 1);
    }

    /** El mensaje a mano, centrado, del tamaño más grande que quepa. */
    private static void texto(PoseStack ps, MultiBufferSource buf, String s, float an, float al, float ver, int luz) {
        Font f = Minecraft.getInstance().font;
        List<FormattedCharSequence> mejor = List.of();
        float e = 0;
        for (int ancho = 40; ancho <= 420; ancho += 10) {
            List<FormattedCharSequence> l = new ArrayList<>();
            int largo = 1;
            for (String r : s.split("\n")) {
                l.addAll(f.split(Component.literal(r).withStyle(LETRA), ancho));
            }
            for (FormattedCharSequence x : l) {
                largo = Math.max(largo, f.width(x));
            }
            float k = Math.min(an / largo, al / (l.size() * 11F));
            if (k > e) {
                e = k;
                mejor = l;
            }
        }
        ps.pushPose();
        ps.translate(0, 0, 0.006F);
        ps.scale(e, -e, e);
        int a = Mth.clamp((int) (255 * ver), 8, 255);
        float y = -mejor.size() * 11F / 2 + 1;
        for (FormattedCharSequence x : mejor) {
            f.drawInBatch(x, -f.width(x) / 2F, y, a << 24 | 0x5A2A34, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, luz);
            y += 11;
        }
        ps.popPose();
    }
}
