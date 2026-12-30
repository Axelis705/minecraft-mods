package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * El fondo de los menús: una isla al amanecer pintada por capas (herramientas/fondo.py). Las nubes pasan, el agua brilla, caen pétalos y las
 * capas se mueven un poco con el mouse. En la config, fondoMenu puede ser "isla", "imagen" (config/axelismon/fondo.png) o "minecraft".
 */
public final class Fondo {
    private Fondo() {
    }

    private static final int W = 480;
    private static final int H = 270;
    private static final int HORIZONTE = 176;
    private static final int SOL_X = 230;
    private static final ResourceLocation CIELO = capa("cielo");
    private static final ResourceLocation SOL = capa("sol");
    private static final ResourceLocation LEJOS = capa("nubes_lejos");
    private static final ResourceLocation CERCA = capa("nubes_cerca");
    private static final ResourceLocation ISLA = capa("isla");
    private static final ResourceLocation MAR = capa("mar");
    private static final ResourceLocation LOMA = capa("loma");
    private static final ResourceLocation IMAGEN = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "fondo_propio");

    private static boolean imagenBuscada;
    private static int imagenW;
    private static int imagenH;
    private static float ratonX;
    private static float ratonY;
    private static long antes;

    private static ResourceLocation capa(String n) {
        return ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/fondo/" + n + ".png");
    }

    /** ¿Se usa un fondo nuestro (o la imagen del usuario) en lugar del panorama de Minecraft? */
    public static boolean propio() {
        return Config.actual.menuPropio && !"minecraft".equalsIgnoreCase(Config.actual.fondoMenu);
    }

    /** ¿Hay una imagen del usuario y se pudo leer? Se busca una sola vez por sesión. */
    public static boolean conImagen() {
        if (!"imagen".equalsIgnoreCase(Config.actual.fondoMenu)) {
            return false;
        }
        if (!imagenBuscada) {
            imagenBuscada = true;
            Path p = FabricLoader.getInstance().getConfigDir().resolve("axelismon").resolve("fondo.png");
            if (!Files.isRegularFile(p)) {
                Axelismon.LOG.warn("[Axelismon] No está {}: se usa la isla de fondo", p);
                return false;
            }
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage im = NativeImage.read(in);
                Minecraft.getInstance().getTextureManager().register(IMAGEN, new DynamicTexture(im));
                imagenW = im.getWidth();
                imagenH = im.getHeight();
            } catch (Exception e) {
                Axelismon.LOG.warn("[Axelismon] No se pudo leer la imagen de fondo: se usa la isla", e);
            }
        }
        return imagenW > 0;
    }

    /** dia: 0 = el sol todavía no sale, 1 = ya amaneció. */
    public static void dibujar(GuiGraphics g, int ancho, int alto, float dia) {
        mirarRaton();
        if (conImagen()) {
            float s = Math.max(ancho / (float) imagenW, alto / (float) imagenH) * 1.03f;
            g.pose().pushPose();
            g.pose().translate((ancho - imagenW * s) / 2 - ratonX * ancho * 0.012f, (alto - imagenH * s) / 2 - ratonY * alto * 0.012f, 0);
            g.pose().scale(s, s, 1);
            RenderSystem.disableBlend();
            g.blit(IMAGEN, 0, 0, 0, 0, imagenW, imagenH, imagenW, imagenH);
            g.pose().popPose();
            g.fillGradient(0, 0, ancho, alto, 0x3007030F, 0x70160A2A);
            return;
        }
        float t = (Util.getMillis() % 3_600_000L) / 1000f;
        float s = Math.max(ancho / (float) W, alto / (float) H) * 1.05f;
        g.pose().pushPose();
        g.pose().translate((ancho - W * s) / 2, (alto - H * s) / 2, 0);
        g.pose().scale(s, s, 1);

        poner(g, CIELO, 0, 0, W, H);
        estrellas(g, t, dia);
        nubes(g, CERCA, t * 1.1f, 0.6f);
        poner(g, SOL, SOL_X - 80 - ratonX * 0.8f, 58 + 62 * (1 - dia), 160, 160);
        nubes(g, LEJOS, t * 0.55f, 1f);
        aves(g, t);
        poner(g, ISLA, -9 - ratonX * 2f, -ratonY * 0.4f, W, H);
        poner(g, MAR, 0, 0, W, H);
        reflejo(g, t, dia);
        // la loma va un poco más ancha para que al moverse no se vea la orilla
        g.pose().pushPose();
        g.pose().translate(-7 - ratonX * 5.5f, -4 - ratonY * 1.4f, 0);
        g.pose().scale(1.03f, 1.03f, 1);
        poner(g, LOMA, 0, 0, W, H);
        petalos(g, t);
        luciernagas(g, t);
        g.pose().popPose();
        g.pose().popPose();
        g.flush();
    }

    /** De -1 a 1 según dónde está el mouse, con retraso para que se sienta suave. */
    private static void mirarRaton() {
        Minecraft mc = Minecraft.getInstance();
        long ahora = Util.getMillis();
        float dt = Math.min(0.1f, (ahora - antes) / 1000f);
        antes = ahora;
        boolean quieto = !Config.actual.animaciones || !mc.isWindowActive();
        float x = quieto ? 0 : Mth.clamp((float) (mc.mouseHandler.xpos() / Math.max(1, mc.getWindow().getScreenWidth())) * 2 - 1, -1, 1);
        float y = quieto ? 0 : Mth.clamp((float) (mc.mouseHandler.ypos() / Math.max(1, mc.getWindow().getScreenHeight())) * 2 - 1, -1, 1);
        float k = 1 - (float) Math.exp(-dt * 4);
        ratonX += (x - ratonX) * k;
        ratonY += (y - ratonY) * k;
    }

    private static void poner(GuiGraphics g, ResourceLocation r, float x, float y, int w, int h) {
        // fill() apaga la transparencia al terminar: se prende antes de cada capa
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.blit(r, 0, 0, 0, 0, w, h, w, h);
        g.pose().popPose();
    }

    private static void nubes(GuiGraphics g, ResourceLocation r, float avance, float prof) {
        float x = -(avance % W) - ratonX * prof;
        for (int i = -1; i <= 1; i++) {
            poner(g, r, x + i * W, 0, W, H);
        }
    }

    /** Un punto en coordenadas del dibujo, sin redondear, para que se mueva suave. */
    private static void punto(GuiGraphics g, float x, float y, int w, int h, int color) {
        if ((color >>> 24) < 6) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.fill(0, 0, w, h, color);
        g.pose().popPose();
    }

    static float azar(int n) {
        int h = n * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535f;
    }

    private static void estrellas(GuiGraphics g, float t, float dia) {
        for (int i = 0; i < 80; i++) {
            float y = azar(i + 500) * 112;
            float a = (1 - y / 125f) * (1 - dia * 0.35f) * (0.35f + 0.65f * Math.abs(Mth.sin(t * (0.5f + azar(i + 900)) + i)));
            punto(g, (int) (azar(i) * W), (int) y, 1, 1, ((int) (230 * a) << 24) | 0xF1E6FF);
        }
        // de vez en cuando, una estrella fugaz
        float ciclo = t % 17f;
        if (ciclo < 0.7f) {
            int n = (int) (t / 17f);
            float x0 = 60 + azar(n + 77) * 300;
            float y0 = 12 + azar(n + 78) * 30;
            for (int k = 0; k < 14; k++) {
                float p = ciclo / 0.7f * 70 - k * 1.6f;
                if (p > 0) {
                    punto(g, x0 + p, y0 + p * 0.42f, 1, 1, ((int) (220 * (1 - k / 14f) * (1 - ciclo / 0.7f)) << 24) | 0xFFFFFF);
                }
            }
        }
    }

    private static void aves(GuiGraphics g, float t) {
        float p = (t % 48f) / 34f;
        if (p > 1) {
            return;
        }
        float x = -30 + p * (W + 60);
        float y = 92 + Mth.sin(p * 9) * 7;
        for (int i = 0; i < 5; i++) {
            float ax = x - Math.abs(i - 2) * 9;
            float ay = y + (i - 2) * 5;
            int ala = Mth.sin(t * 7 + i) > 0 ? -1 : 1;
            punto(g, ax, ay, 1, 1, 0xE0301450);
            punto(g, ax - 1, ay + ala * 0.6f, 1, 1, 0xE0301450);
            punto(g, ax + 1, ay + ala * 0.6f, 1, 1, 0xE0301450);
            punto(g, ax - 2, ay + ala, 1, 1, 0xC0301450);
            punto(g, ax + 2, ay + ala, 1, 1, 0xC0301450);
        }
    }

    /** El camino de luz del sol en el agua: rayitas que se encienden y se apagan. */
    private static void reflejo(GuiGraphics g, float t, float dia) {
        if (dia <= 0.02f) {
            return;
        }
        for (int fila = 0; fila < 30; fila++) {
            float f = fila / 30f;
            int y = HORIZONTE + 1 + (int) (f * 66);
            float medio = 13 + f * 30;
            for (int k = 0; k < 3; k++) {
                int n = fila * 3 + k;
                float x = SOL_X - ratonX * 0.8f + (azar(n) * 2 - 1) * medio + Mth.sin(t * 0.8f + n) * 2;
                int largo = 3 + (int) (azar(n + 200) * (6 + f * 8));
                float a = Math.max(0, Mth.sin(t * (0.9f + azar(n + 400)) + n * 1.7f)) * (1 - f * 0.75f) * dia;
                punto(g, x - largo / 2f, y, largo, 1, ((int) (215 * a) << 24) | (f < 0.4f ? 0xFFE2A0 : 0xFFB68C));
            }
        }
    }

    private static void petalos(GuiGraphics g, float t) {
        for (int i = 0; i < 34; i++) {
            float dura = 9 + azar(i + 40) * 8;
            float p = (t / dura + azar(i)) % 1f;
            boolean derecha = i % 3 != 0;
            float x0 = derecha ? 400 + azar(i + 80) * 90 : -10 + azar(i + 80) * 65;
            float x = x0 - p * (50 + azar(i + 120) * 90) * (derecha ? 1 : -0.7f) + Mth.sin(t * 1.4f + i) * 5;
            float y = 158 + azar(i + 160) * 30 + p * 85;
            float a = Math.min(1, Math.min(p * 8, (1 - p) * 5));
            boolean plano = Mth.sin(t * 3 + i * 2) > 0;
            punto(g, x, y, plano ? 2 : 1, 1, ((int) (235 * a) << 24) | (i % 2 == 0 ? 0xFFB6D0 : 0xF58AB4));
        }
    }

    private static void luciernagas(GuiGraphics g, float t) {
        for (int i = 0; i < 18; i++) {
            float x = 20 + azar(i + 300) * 440 + Mth.sin(t * (0.3f + azar(i + 320) * 0.3f) + i) * 16;
            float y = 214 + azar(i + 340) * 34 + Mth.sin(t * (0.5f + azar(i + 360) * 0.4f) + i * 2) * 7;
            float a = Math.max(0, Mth.sin(t * (0.8f + azar(i + 380) * 0.8f) + i * 3));
            punto(g, x - 1, y - 1, 3, 3, ((int) (60 * a) << 24) | 0xFFD873);
            punto(g, x, y, 1, 1, ((int) (255 * a) << 24) | 0xFFF3B8);
        }
    }
}
