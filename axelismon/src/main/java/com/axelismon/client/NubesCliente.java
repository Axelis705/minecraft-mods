package com.axelismon.client;

import com.axelismon.Aviso;
import com.axelismon.Orilla;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** El muro de nubes que rodea la isla: cubos como los de las nubes del juego, apilados, que avanzan despacio. Tapa todo lo que hay del otro lado. */
final class NubesCliente {
    private NubesCliente() {
    }

    private static final ResourceLocation LISO = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** Cubos en toda la vuelta: múltiplo de 48 para que el dibujo cierre sin costura. */
    private static final int K = (int) Math.round(Orilla.LARGO / 6 / 48) * 48;
    private static final double ANCHO = Orilla.LARGO / K;
    private static final double ALTO = 4.6;
    private static final double SALE = 2;
    private static final int NIVELES = 7;
    /** Qué tanto sale cada cubo, calculado una sola vez. */
    private static byte[][] relieve;
    private static final int BASE = 50;
    private static long aviso;
    private static boolean toca;

    static void registrar() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(NubesCliente::dibujar);
        ClientTickEvents.END_WORLD_TICK.register(w -> {
            Minecraft mc = Minecraft.getInstance();
            if (!hay() || mc.player == null) {
                return;
            }
            boolean t = Orilla.distancia(mc.player.getX(), mc.player.getZ()) > -Orilla.MARGEN - 0.4;
            if (t && !toca && w.getGameTime() - aviso > 200) {
                aviso = w.getGameTime();
                Avisos.poner(Aviso.Icono.PLUMA, Aviso.AZUL, "Fin de la isla", "Más allá solo hay nubes", "");
                Sonidos.tocar("cupula_choca", 0.6f, 0.35f);
            }
            toca = t;
        });
    }

    static boolean hay() {
        Minecraft mc = Minecraft.getInstance();
        return MapaCliente.hay && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    private static float azar(int a, int b, int semilla) {
        int h = a * 374761393 + b * 668265263 + semilla * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
    }

    private static float ruido(int k, int f, int celda, int celdaY, int semilla) {
        int a = Math.floorDiv(k, celda);
        int b = Math.floorDiv(f, celdaY);
        float x = Math.floorMod(k, celda) / (float) celda;
        float y = Math.floorMod(f, celdaY) / (float) celdaY;
        x = x * x * (3 - 2 * x);
        y = y * y * (3 - 2 * y);
        int n = K / celda;
        int a0 = Math.floorMod(a, n);
        int a1 = Math.floorMod(a + 1, n);
        return Mth.lerp(y, Mth.lerp(x, azar(a0, b, semilla), azar(a1, b, semilla)), Mth.lerp(x, azar(a0, b + 1, semilla), azar(a1, b + 1, semilla)));
    }

    /** Cuánto sale hacia la isla ese cubo: de 0 a NIVELES escalones. Son bolas de nube encimadas: grandes, medianas y los pedacitos sueltos. */
    private static int sale(int k, int f) {
        if (relieve == null) {
            float[] v = new float[K * 80];
            for (int i = 0; i < K; i++) {
                for (int j = 0; j < 80; j++) {
                    float b = bola(i, j, 8, 5, 2);
                    v[i * 80 + j] = Math.max(bola(i, j, 16, 9, 1), b * 0.8f) * 0.72f + b * 0.2f + bola(i, j, 4, 3, 3) * 0.16f;
                }
            }
            // la misma cantidad de cubos en cada escalón: así nunca queda liso
            float[] orden = v.clone();
            java.util.Arrays.sort(orden);
            byte[][] r = new byte[K][80];
            for (int i = 0; i < v.length; i++) {
                int q = java.util.Arrays.binarySearch(orden, v[i]);
                r[i / 80][i % 80] = (byte) Math.min(NIVELES, Math.abs(q) * (long) (NIVELES + 1) / v.length);
            }
            relieve = r;
        }
        return relieve[Math.floorMod(k, K)][Mth.clamp(f, 0, 79)];
    }

    /** Una bola por celda, en un lugar al azar: 1 en su centro, 0 en su orilla. */
    private static float bola(int k, int f, int celda, int celdaY, int semilla) {
        int n = K / celda;
        int a = Math.floorDiv(k, celda);
        int b = Math.floorDiv(f, celdaY);
        float m = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int q = Math.floorMod(a + i, n);
                float x = (a + i + 0.2f + 0.6f * azar(q, b + j, semilla)) * celda;
                float y = (b + j + 0.2f + 0.6f * azar(q, b + j, semilla + 40)) * celdaY;
                float r = 0.75f + 0.35f * azar(q, b + j, semilla + 80);
                float dx = (k + 0.5f - x) / (celda * r);
                float dy = (f + 0.5f - y) / (celdaY * r);
                m = Math.max(m, 1 - dx * dx - dy * dy);
            }
        }
        return (float) Math.pow(m, 0.8);
    }

    private static void dibujar(WorldRenderContext c) {
        if (!hay()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = c.camera().getPosition();
        double vista = Math.min(512, mc.options.getEffectiveRenderDistance() * 16 + 40);
        double d = -Orilla.distancia(cam.x, cam.z);
        if (d > vista) {
            return;
        }
        float pt = c.tickCounter().getGameTimeDeltaPartialTick(false);
        Vec3 color = c.world().getCloudColor(pt);
        float alfa = (float) Mth.clamp((vista - d) / 24, 0, 1);
        RenderType tipo = alfa >= 1 ? RenderType.entityCutoutNoCull(LISO) : RenderType.entityTranslucent(LISO);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer v = buf.getBuffer(tipo);
        PoseStack.Pose p = new PoseStack().last();

        // el dibujo camina a lo largo de la orilla, como las nubes
        double corre = ((c.world().getGameTime() % 1_000_000L) + pt) * 0.018 / ANCHO;
        double s0 = Orilla.donde(cam.x, cam.z) / ANCHO + corre;
        int lados = (int) Math.ceil(Math.sqrt(Math.max(0, vista * vista - d * d)) / ANCHO) + 2;
        int k0 = Mth.floor(s0) - lados;
        int n = lados * 2 + 1;
        int f0 = Math.max(0, Mth.floor((cam.y - BASE - 150) / ALTO));
        int f1 = Mth.ceil((Math.max(cam.y + 46, 165) - BASE) / ALTO) + 7;
        double[][] pts = new double[n + 1][];
        for (int i = 0; i <= n; i++) {
            pts[i] = Orilla.punto((k0 + i - corre) * ANCHO);
        }
        int[][] m = new int[n + 2][f1 - f0 + 2];
        for (int i = 0; i < n + 2; i++) {
            for (int j = 0; j < f1 - f0 + 2; j++) {
                int k = k0 + i - 1;
                int f = f0 + j - 1;
                // arriba termina desigual, como nube de verdad
                m[i][j] = f >= f1 - 7 + (int) (ruido(k, 0, 12, 6, 5) * 7) ? -1 : sale(k, f);
            }
        }
        for (int i = 0; i < n; i++) {
            double[] a = pts[i];
            double[] b = pts[i + 1];
            for (int j = 0; j < f1 - f0; j++) {
                int s = m[i + 1][j + 1];
                if (s < 0) {
                    continue;
                }
                double y0 = BASE + (f0 + j) * ALTO;
                double y1 = y0 + ALTO;
                double e = s * SALE;
                // más claro lo que sobresale, y abajo un poco más oscuro, como las nubes con sol arriba
                float luz = (0.76f + 0.24f * (float) Math.pow(s / (float) NIVELES, 0.8)) * (0.93f + 0.07f * Math.min(1, (f0 + j) / 24f));
                cuadro(v, p, cam, color, alfa, luz, a, b, e, e, y0, y1);
                int arr = m[i + 1][j + 2];
                if (arr < s) {
                    tapa(v, p, cam, color, alfa, 1.03f, a, b, Math.max(arr, -1) * SALE, e, y1);
                }
                int aba = m[i + 1][j];
                if (aba < s) {
                    tapa(v, p, cam, color, alfa, 0.70f, a, b, aba * SALE, e, y0);
                }
                if (m[i][j + 1] < s) {
                    lado(v, p, cam, color, alfa, 0.84f, a, m[i][j + 1] * SALE, e, y0, y1);
                }
                if (m[i + 2][j + 1] < s) {
                    lado(v, p, cam, color, alfa, 0.84f, b, m[i + 2][j + 1] * SALE, e, y0, y1);
                }
            }
        }
        buf.endBatch(tipo);
    }

    private static void punto(VertexConsumer v, PoseStack.Pose p, Vec3 cam, Vec3 c, float alfa, float luz, double[] q, double e, double y, float ny) {
        v.addVertex(p, (float) (q[0] - q[2] * e - cam.x), (float) (y - cam.y), (float) (q[1] - q[3] * e - cam.z))
                .setColor((int) Math.min(255, c.x * luz * 255), (int) Math.min(255, c.y * luz * 255), (int) Math.min(255, c.z * luz * 255), (int) (alfa * 255))
                .setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    private static void cuadro(VertexConsumer v, PoseStack.Pose p, Vec3 cam, Vec3 c, float alfa, float luz, double[] a, double[] b, double ea, double eb, double y0, double y1) {
        punto(v, p, cam, c, alfa, luz, a, ea, y1, 0);
        punto(v, p, cam, c, alfa, luz, b, eb, y1, 0);
        punto(v, p, cam, c, alfa, luz, b, eb, y0, 0);
        punto(v, p, cam, c, alfa, luz, a, ea, y0, 0);
    }

    private static void tapa(VertexConsumer v, PoseStack.Pose p, Vec3 cam, Vec3 c, float alfa, float luz, double[] a, double[] b, double e0, double e1, double y) {
        punto(v, p, cam, c, alfa, luz, a, e0, y, 1);
        punto(v, p, cam, c, alfa, luz, b, e0, y, 1);
        punto(v, p, cam, c, alfa, luz, b, e1, y, 1);
        punto(v, p, cam, c, alfa, luz, a, e1, y, 1);
    }

    private static void lado(VertexConsumer v, PoseStack.Pose p, Vec3 cam, Vec3 c, float alfa, float luz, double[] a, double e0, double e1, double y0, double y1) {
        punto(v, p, cam, c, alfa, luz, a, e0, y1, 0);
        punto(v, p, cam, c, alfa, luz, a, e1, y1, 0);
        punto(v, p, cam, c, alfa, luz, a, e1, y0, 0);
        punto(v, p, cam, c, alfa, luz, a, e0, y0, 0);
    }
}
