package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Cerrada;
import com.axelismon.Muro;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Las cúpulas cerradas: se ven tenues a lo lejos; al acercarse se enciende la pared y ahí mismo se arman, pieza por pieza, las letras
 * "ZONA NO PERMITIDA" con el motivo.
 */
public final class CupulaCliente {
    private CupulaCliente() {
    }

    private static final ResourceLocation PANAL = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/entity/cupula.png");
    private static final ResourceLocation LISO = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int GAJOS = 96;
    /** Desde qué distancia se arman las letras y cuándo se deshacen. */
    private static final double ARMA = 17;
    private static final double DESHACE = 24;

    // ------------------------------------------------------------------ las letras (la Negra de Axelis, píxel por píxel)

    private static final String[] LETRAS = {"ABCDEFGHIJKLMNOP", "QRSTUVWXYZ012345", "6789:.!¡-?+/·×,'", "()¿ÁÉÍÓÚÑÜ"};
    private static Map<Character, boolean[][]> negra;

    private static Map<Character, boolean[][]> negra() {
        if (negra == null) {
            negra = new HashMap<>();
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/font/negra.png"));
                 NativeImage im = NativeImage.read(in)) {
                for (int f = 0; f < LETRAS.length; f++) {
                    for (int c = 0; c < LETRAS[f].length(); c++) {
                        int ancho = 0;
                        boolean[][] b = new boolean[14][12];
                        for (int y = 0; y < 14; y++) {
                            for (int x = 0; x < 12; x++) {
                                if ((im.getPixelRGBA(c * 12 + x, f * 14 + y) >>> 24) > 100) {
                                    b[y][x] = true;
                                    ancho = Math.max(ancho, x + 1);
                                }
                            }
                        }
                        boolean[][] r = new boolean[14][ancho];
                        for (int y = 0; y < 14; y++) {
                            System.arraycopy(b[y], 0, r[y], 0, ancho);
                        }
                        negra.put(LETRAS[f].charAt(c), r);
                    }
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudieron leer las letras de la cúpula", e);
            }
        }
        return negra;
    }

    /** Un cubito de letra: su lugar en la pared (a lo largo y hacia arriba) y de dónde llega. */
    private record Cubo(float s, float y, float lado, boolean oro, float espera, float ds, float dy, float dn) {
    }

    private static int ancho(String t) {
        int w = 0;
        for (char c : t.toCharArray()) {
            boolean[][] b = negra().get(c);
            w += b == null ? 5 : b[0].length + 2;
        }
        return Math.max(0, w - 2);
    }

    /** Agrega un renglón centrado; y es la orilla de arriba. */
    private static void renglon(List<Cubo> l, String t, float px, float y, boolean oro, RandomSource azar) {
        t = t.toUpperCase(java.util.Locale.ROOT);
        float w = ancho(t);
        float x = -w / 2;
        for (char c : t.toCharArray()) {
            boolean[][] b = negra().get(c);
            if (b == null) {
                x += 5;
                continue;
            }
            for (int j = 0; j < b.length; j++) {
                for (int i = 0; i < b[j].length; i++) {
                    if (b[j][i]) {
                        l.add(new Cubo((x + i + 0.5f) * px, y - (j + 0.5f) * px, px, oro, (x + i + w / 2) / Math.max(1, w) * 14 + azar.nextFloat() * 9,
                                (azar.nextFloat() - 0.5f) * 7, (azar.nextFloat() - 0.3f) * 6, 0.5f + azar.nextFloat() * 4));
                    }
                }
            }
            x += b[0].length + 2;
        }
    }

    // ------------------------------------------------------------------ el estado

    private static final class Letrero {
        Cerrada de;
        double s;
        double y;
        List<Cubo> cubos = new ArrayList<>();
        /** Cuánto lleva armado, en ticks; baja al deshacerse. */
        float t;
        float antes;
        boolean seVa;
    }

    /** Qué tan arriba del suelo empieza, para que no lo tapen los bloques de abajo. */
    private static final double SUBE = 1.1;
    private static Letrero letrero;
    private static boolean tocaba;

    static void registrar() {
        ClientTickEvents.END_WORLD_TICK.register(w -> tic());
        WorldRenderEvents.AFTER_TRANSLUCENT.register(CupulaCliente::dibujar);
    }

    private static void tic() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            letrero = null;
            return;
        }
        Vec3 p = mc.player.position();
        Cerrada cerca = null;
        double menor = DESHACE;
        for (Cerrada c : Muros.cerradas) {
            double d = c.muro().distancia(p.x, p.z);
            if (d < menor) {
                menor = d;
                cerca = c;
            }
        }
        if (letrero != null) {
            letrero.antes = letrero.t;
            double l = letrero.de.muro().largo();
            double corrido = cerca == null ? 0 : Math.abs(Mth.positiveModulo(cerca.muro().donde(p.x, p.z) - letrero.s + l / 2, l) - l / 2);
            if (cerca == null || !cerca.equals(letrero.de) || corrido > 12 || Math.abs(p.y - letrero.y + SUBE) > 9) {
                letrero.seVa = true;
            }
            letrero.t += letrero.seVa ? -2.6f : 1;
            letrero.t = Math.min(letrero.t, 60);
            if (letrero.t <= 0) {
                letrero = null;
            }
        }
        if (letrero == null && cerca != null && menor < ARMA) {
            Letrero x = new Letrero();
            x.de = cerca;
            x.s = cerca.muro().donde(p.x, p.z);
            x.y = p.y;
            // apoyado en el suelo que hay junto a la pared, para que ningún renglón quede enterrado
            double base = x.y;
            for (int i = -4; i <= 4; i++) {
                // lo más alto que haya a lo ancho del letrero (muros, arbustos, escalones)
                Muro.Punto q = cerca.muro().punto(x.s + i);
                int suelo = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(q.x() + q.nx()), Mth.floor(q.z() + q.nz()));
                if (suelo > x.y && suelo < base + 4) {
                    x.y = suelo;
                }
            }
            x.y += SUBE;
            RandomSource azar = RandomSource.create();
            renglon(x.cubos, cerca.zona(), 0.085f, 6.35f, true, azar);
            renglon(x.cubos, "Zona no", 0.15f, 5.2f, false, azar);
            renglon(x.cubos, "permitida", 0.15f, 3.45f, false, azar);
            renglon(x.cubos, cerca.motivo(), 0.085f, 1.55f, true, azar);
            letrero = x;
            Sonidos.tocar("cupula", 1f, 0.55f);
        }
        boolean toca = menor < 2.12;
        if (toca && !tocaba) {
            Sonidos.tocar("cupula_choca", 0.95f + 0.1f * mc.player.getRandom().nextFloat(), 0.5f);
        }
        tocaba = toca || tocaba && menor < 3;
    }

    // ------------------------------------------------------------------ el dibujo

    private static void dibujar(WorldRenderContext c) {
        if (Muros.cerradas.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        PoseStack ps = new PoseStack();
        Vec3 cam = c.camera().getPosition();
        float pt = c.tickCounter().getGameTimeDeltaPartialTick(false);
        float t = (c.world().getGameTime() % 24000) + pt;
        RenderType pared = RenderType.entityTranslucentEmissive(PANAL, false);
        if (letrero != null) {
            RenderType letra = RenderType.entityCutoutNoCull(LISO);
            float va = Mth.lerp(pt, letrero.antes, letrero.t);
            letras(letrero, buf.getBuffer(letra), ps.last(), cam, va);
            buf.endBatch(letra);
            RenderType moneda = RenderType.entityTranslucent(Logo.textura());
            logo(letrero, buf.getBuffer(moneda), ps.last(), cam, va);
            buf.endBatch(moneda);
        }
        double vista = mc.options.getEffectiveRenderDistance() * 16;
        VertexConsumer v = buf.getBuffer(pared);
        for (Cerrada x : Muros.cerradas) {
            double d = x.muro().distancia(cam.x, cam.z);
            if (d < vista) {
                cupula(x, v, ps.last(), cam, t, (float) Mth.clamp((vista - d) / 40, 0, 1));
            }
            if (d < DESHACE) {
                encendida(x, v, ps.last(), cam, t, (float) d);
            }
        }
        buf.endBatch(pared);
    }

    private static void punto(VertexConsumer v, PoseStack.Pose p, double x, double y, double z, float u, float w, int color, float a) {
        v.addVertex(p, (float) x, (float) y, (float) z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255 * Mth.clamp(a, 0, 1)))
                .setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    /** La cúpula entera, tenue: pared recta y techo curvo. */
    private static void cupula(Cerrada x, VertexConsumer v, PoseStack.Pose p, Vec3 cam, float t, float fuerza) {
        Muro m = x.muro();
        double l = m.largo();
        double cx = (m.x0() + m.x1()) / 2.0;
        double cz = (m.z0() + m.z1()) / 2.0;
        // anillos: altura, cuánto se encoge hacia el centro y qué tan fuerte se ve
        double[][] r = new double[12][];
        r[0] = new double[]{x.suelo() - 45, 1, 0.34};
        r[1] = new double[]{x.suelo() + 6, 1, 0.34};
        r[2] = new double[]{x.suelo() + 24, 1, 0.20};
        for (int i = 3; i < 12; i++) {
            double a = (i - 3) / 8.0 * Math.PI / 2;
            r[i] = new double[]{x.suelo() + 48 + 46 * Math.sin(a), Math.cos(a), 0.16 + 0.08 * Math.sin(a)};
        }
        float sube = t * 0.0025f;
        for (int i = 0; i < GAJOS; i++) {
            Muro.Punto a = m.punto(l * i / GAJOS);
            Muro.Punto b = m.punto(l * (i + 1) / GAJOS);
            float ua = (float) (l * i / GAJOS / 8);
            float ub = (float) (l * (i + 1) / GAJOS / 8);
            // solo la cara que da hacia quien mira: si no, se vería doble
            boolean frente = (cam.x - a.x()) * a.nx() + (cam.z - a.z()) * a.nz() > 0 || (cam.x - b.x()) * b.nx() + (cam.z - b.z()) * b.nz() > 0;
            for (int j = 0; j < r.length - 1; j++) {
                if (!frente && (j < 3 || cam.y < r[j][0])) {
                    continue;
                }
                float va = (float) (r[j][0] / 8) + sube + (j > 3 ? (float) (1 - r[j][1]) * 6 : 0);
                float vb = (float) (r[j + 1][0] / 8) + sube + (j + 1 > 3 ? (float) (1 - r[j + 1][1]) * 6 : 0);
                float fa = (float) r[j][2] * fuerza;
                float fb = (float) r[j + 1][2] * fuerza;
                double ka = r[j][1];
                double kb = r[j + 1][1];
                punto(v, p, cx + (a.x() - cx) * kb - cam.x, r[j + 1][0] - cam.y, cz + (a.z() - cz) * kb - cam.z, ua, vb, x.color(), fb);
                punto(v, p, cx + (b.x() - cx) * kb - cam.x, r[j + 1][0] - cam.y, cz + (b.z() - cz) * kb - cam.z, ub, vb, x.color(), fb);
                punto(v, p, cx + (b.x() - cx) * ka - cam.x, r[j][0] - cam.y, cz + (b.z() - cz) * ka - cam.z, ub, va, x.color(), fa);
                punto(v, p, cx + (a.x() - cx) * ka - cam.x, r[j][0] - cam.y, cz + (a.z() - cz) * ka - cam.z, ua, va, x.color(), fa);
            }
        }
    }

    /** El pedazo de pared más cercano se enciende, con ondas que salen de donde uno está. */
    private static void encendida(Cerrada x, VertexConsumer v, PoseStack.Pose p, Vec3 cam, float t, float d) {
        Muro m = x.muro();
        double s0 = m.donde(cam.x, cam.z);
        double y0 = cam.y;
        float cerca = (float) Mth.clamp((DESHACE - d) / (DESHACE - 3), 0, 1);
        double ini = Math.floor(s0) - 16;
        double base = Math.floor(y0) - 12;
        for (int i = 0; i < 33; i++) {
            Muro.Punto a = m.punto(ini + i);
            Muro.Punto b = m.punto(ini + i + 1);
            for (int j = 0; j < 25; j++) {
                double y = base + j;
                float f00 = luz(ini + i - s0, y - y0, t, cerca);
                float f10 = luz(ini + i + 1 - s0, y - y0, t, cerca);
                float f11 = luz(ini + i + 1 - s0, y + 1 - y0, t, cerca);
                float f01 = luz(ini + i - s0, y + 1 - y0, t, cerca);
                if (f00 + f10 + f11 + f01 < 0.01f) {
                    continue;
                }
                float ua = (float) ((ini + i) / 4);
                float ub = (float) ((ini + i + 1) / 4);
                float va = (float) (y / 4);
                float vb = (float) ((y + 1) / 4);
                double e = 0.02;
                punto(v, p, a.x() + a.nx() * e - cam.x, y + 1 - cam.y, a.z() + a.nz() * e - cam.z, ua, vb, x.color(), f01);
                punto(v, p, b.x() + b.nx() * e - cam.x, y + 1 - cam.y, b.z() + b.nz() * e - cam.z, ub, vb, x.color(), f11);
                punto(v, p, b.x() + b.nx() * e - cam.x, y - cam.y, b.z() + b.nz() * e - cam.z, ub, va, x.color(), f10);
                punto(v, p, a.x() + a.nx() * e - cam.x, y - cam.y, a.z() + a.nz() * e - cam.z, ua, va, x.color(), f00);
            }
        }
    }

    private static float luz(double s, double y, float t, float cerca) {
        double r = Math.sqrt(s * s + y * y * 1.5);
        double borde = Mth.clamp(1 - r / 14, 0, 1);
        double onda = 0.75 + 0.25 * Math.sin(r * 1.1 - t * 0.22);
        return (float) (0.62 * borde * borde * (3 - 2 * borde) * onda * cerca);
    }

    private static void letras(Letrero q, VertexConsumer v, PoseStack.Pose p, Vec3 cam, float t) {
        Muro m = q.de.muro();
        int c = q.de.color();
        for (Cubo x : q.cubos) {
            float k = Mth.clamp((t - x.espera) / 11, 0, 1);
            if (k <= 0) {
                continue;
            }
            // llega un poquito pasado y se acomoda
            float e = 1 + 2.2f * (k - 1) * (k - 1) * (k - 1) + 1.2f * (k - 1) * (k - 1);
            float falta = 1 - e;
            Muro.Punto w = m.punto(q.s + x.s + x.ds * falta);
            double n = 0.22 + x.dn * Math.max(0, falta);
            double ox = w.x() + w.nx() * n - cam.x;
            double oz = w.z() + w.nz() * n - cam.z;
            double oy = q.y + x.y + x.dy * falta - cam.y;
            float h = x.lado / 2 * Math.min(1, k * 1.6f);
            int frente = x.oro ? 0xFFD766 : 0xFFFFFF;
            int lado = x.oro ? 0xB8822E : mezcla(c, 0x101018, 0.25f);
            cubo(v, p, ox, oy, oz, w.nx(), w.nz(), h, frente, lado);
        }
    }

    /** El logo de Axelis arriba del letrero: llega girando como moneda, se planta y cada tanto da otra vuelta. */
    private static void logo(Letrero q, VertexConsumer v, PoseStack.Pose p, Vec3 cam, float t) {
        float k = Mth.clamp((t - 4) / 20, 0, 1);
        if (k <= 0) {
            return;
        }
        float e = 1 + 2.7f * (k - 1) * (k - 1) * (k - 1) + 1.7f * (k - 1) * (k - 1);
        double seg = net.minecraft.Util.getMillis() / 1000.0 % 7;
        double giro = (1 - k) * (1 - k) * Math.PI * 4 + (k >= 1 && seg < 1.1 ? (1 - Math.cos(seg / 1.1 * Math.PI)) * Math.PI : 0);
        Muro.Punto w = q.de.muro().punto(q.s);
        double x = w.x() + w.nx() * 0.3 - cam.x;
        double z = w.z() + w.nz() * 0.3 - cam.z;
        double y = q.y + 7.55 + (1 - k) * 1.5 - cam.y;
        double h = 0.98 * e;
        double c = Math.cos(giro);
        double s = Math.sin(giro);
        // a la derecha de quien mira, girado sobre su eje
        double rx = (w.nz() * c + w.nx() * s) * h;
        double rz = (-w.nx() * c + w.nz() * s) * h;
        // de espaldas se dibuja igual que de frente, para que nunca salga al revés
        if (c < 0) {
            rx = -rx;
            rz = -rz;
        }
        punto(v, p, x - rx, y + h, z - rz, 0, 0, 0xFFFFFF, 1);
        punto(v, p, x + rx, y + h, z + rz, 1, 0, 0xFFFFFF, 1);
        punto(v, p, x + rx, y - h, z + rz, 1, 1, 0xFFFFFF, 1);
        punto(v, p, x - rx, y - h, z - rz, 0, 1, 0xFFFFFF, 1);
    }

    private static int mezcla(int a, int b, float k) {
        return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255);
    }

    private static void cubo(VertexConsumer v, PoseStack.Pose p, double x, double y, double z, double nx, double nz, float h, int frente, int lado) {
        // a la derecha de quien mira: (nz, -nx)
        double rx = nz * h;
        double rz = -nx * h;
        double fx = nx * h;
        double fz = nz * h;
        cara(v, p, frente, x - rx + fx, y + h, z - rz + fz, x + rx + fx, y + h, z + rz + fz, x + rx + fx, y - h, z + rz + fz, x - rx + fx, y - h, z - rz + fz);
        cara(v, p, lado, x + rx + fx, y + h, z + rz + fz, x + rx - fx, y + h, z + rz - fz, x + rx - fx, y - h, z + rz - fz, x + rx + fx, y - h, z + rz + fz);
        cara(v, p, lado, x - rx - fx, y + h, z - rz - fz, x - rx + fx, y + h, z - rz + fz, x - rx + fx, y - h, z - rz + fz, x - rx - fx, y - h, z - rz - fz);
        cara(v, p, lado, x - rx - fx, y + h, z - rz - fz, x + rx - fx, y + h, z + rz - fz, x + rx + fx, y + h, z + rz + fz, x - rx + fx, y + h, z - rz + fz);
        cara(v, p, lado, x - rx + fx, y - h, z - rz + fz, x + rx + fx, y - h, z + rz + fz, x + rx - fx, y - h, z + rz - fz, x - rx - fx, y - h, z - rz - fz);
    }

    private static void cara(VertexConsumer v, PoseStack.Pose p, int color, double... q) {
        for (int i = 0; i < 4; i++) {
            punto(v, p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2], i == 0 || i == 3 ? 0 : 1, i < 2 ? 0 : 1, color, 1);
        }
    }
}
