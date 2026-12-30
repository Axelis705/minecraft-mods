package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * El fondo de los menús: un paisaje de Minecraft (una captura del juego) y, encima, los Pokémon de Cobblemon vivos: respiran, parpadean,
 * uno cruza caminando y otro volando. En la config, fondoMenu puede ser "pokemon", "imagen" (config/axelismon/fondo.png) o "minecraft".
 */
public final class Fondo {
    private Fondo() {
    }

    private static final ResourceLocation PAISAJE = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/paisaje.png");
    private static final ResourceLocation IMAGEN = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "fondo_propio");
    /** Tamaño del paisaje en su propia medida; todo lo demás se coloca con estas coordenadas. */
    private static final int W = 1920;
    private static final int H = 1080;

    /** Dónde se para cada uno: x, y de los pies, cuántos píxeles mide un bloque ahí, hacia dónde mira y su altura en bloques. Del más lejano al más cercano. */
    private record Lugar(String especie, float x, float y, float px, float giro, float alto) {
    }

    private static final Lugar[] LUGARES = {
            new Lugar("wooloo", 1005, 668, 140, 34, 1f),
            new Lugar("mareep", 1150, 700, 150, -24, 1f),
            new Lugar("snorlax", 1745, 800, 176, -30, 2.9f),
            new Lugar("charizard", 1440, 838, 215, -12, 2.4f),
            new Lugar("bulbasaur", 900, 900, 285, 34, 0.8f),
            new Lugar("eevee", 1690, 985, 330, -30, 0.7f),
            new Lugar("squirtle", 1385, 1000, 330, -10, 0.8f),
            new Lugar("pikachu", 1120, 1005, 350, 16, 0.85f),
    };
    /** Cuándo empezó el salto de cada uno (al hacerle clic). */
    private static final long[] SALTO = new long[LUGARES.length];
    private static final float[] PANTALLA = new float[LUGARES.length * 4];
    private static int aparecidos;

    private static boolean imagenBuscada;
    private static int imagenW;
    private static int imagenH;
    private static float ratonX;
    private static float ratonY;
    private static long antes;
    /** Cuenta para la foto de /fondomenu tomar: primero se esconde la interfaz y luego se toma. */
    private static int cuenta;
    private static boolean ocultaAntes;

    /** ¿Se usa un fondo nuestro (o la imagen del usuario) en lugar del panorama de Minecraft? */
    public static boolean propio() {
        return Config.actual.menuPropio && !"minecraft".equalsIgnoreCase(Config.actual.fondoMenu);
    }

    public static void elegir(String cual) {
        Config.actual.fondoMenu = cual;
        Config.guardar();
        imagenBuscada = false;
        imagenW = 0;
    }

    // ------------------------------------------------------------------ /fondomenu tomar

    private static Path archivo() {
        return FabricLoader.getInstance().getConfigDir().resolve("axelismon").resolve("fondo.png");
    }

    public static void tomar() {
        cuenta = 8;
    }

    static void tic(Minecraft mc) {
        if (cuenta <= 0) {
            return;
        }
        if (mc.level == null || mc.player == null) {
            cuenta = 0;
            return;
        }
        cuenta--;
        if (cuenta == 6) {
            ocultaAntes = mc.options.hideGui;
            mc.options.hideGui = true;
        } else if (cuenta == 0) {
            String aviso;
            try (NativeImage im = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Files.createDirectories(archivo().getParent());
                im.writeToFile(archivo());
                elegir("imagen");
                aviso = "¡Listo! Este lugar es ahora el fondo de tu menú. Para quitarlo: /fondomenu pokemon";
            } catch (Exception e) {
                Axelismon.LOG.warn("[Axelismon] No se pudo guardar el fondo", e);
                aviso = "No se pudo guardar la foto del fondo.";
            }
            mc.options.hideGui = ocultaAntes;
            mc.player.displayClientMessage(Component.literal(aviso).withStyle(ChatFormatting.YELLOW), false);
        }
    }

    /** ¿Hay una imagen del usuario y se pudo leer? */
    private static boolean conImagen() {
        if (!"imagen".equalsIgnoreCase(Config.actual.fondoMenu)) {
            return false;
        }
        if (!imagenBuscada) {
            imagenBuscada = true;
            Path p = archivo();
            if (!Files.isRegularFile(p)) {
                Axelismon.LOG.warn("[Axelismon] No está {}: se usa el paisaje de siempre", p);
                return false;
            }
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage im = NativeImage.read(in);
                imagenW = im.getWidth();
                imagenH = im.getHeight();
                DynamicTexture tex = new DynamicTexture(im);
                tex.setFilter(true, false);
                Minecraft.getInstance().getTextureManager().register(IMAGEN, tex);
            } catch (Exception e) {
                imagenW = 0;
                Axelismon.LOG.warn("[Axelismon] No se pudo leer la imagen de fondo", e);
            }
        }
        return imagenW > 0;
    }

    // ------------------------------------------------------------------ dibujo

    /** t: segundos desde que empezó la entrada (los Pokémon van apareciendo). Negativo = sin Pokémon, para los menús borrosos. */
    public static void dibujar(GuiGraphics g, int ancho, int alto, float entrada) {
        mirarRaton();
        RenderSystem.disableBlend();
        if (conImagen()) {
            float s = Math.max(ancho / (float) imagenW, alto / (float) imagenH) * 1.03f;
            g.pose().pushPose();
            g.pose().translate((ancho - imagenW * s) / 2 - ratonX * ancho * 0.012f, (alto - imagenH * s) / 2 - ratonY * alto * 0.012f, 0);
            g.pose().scale(s, s, 1);
            g.blit(IMAGEN, 0, 0, 0, 0, imagenW, imagenH, imagenW, imagenH);
            g.pose().popPose();
            return;
        }
        float t = (Util.getMillis() % 3_600_000L) / 1000f;
        float s = Math.max(ancho / (float) W, alto / (float) H) * 1.03f;
        float ox = (ancho - W * s) / 2 - ratonX * ancho * 0.010f;
        // si la pantalla es más ancha que el dibujo, se recorta de arriba y no de abajo, donde están los Pokémon
        float oy = (alto - H * s) * 0.65f - ratonY * alto * 0.010f;
        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(s, s, 1);
        Minecraft.getInstance().getTextureManager().getTexture(PAISAJE).setFilter(true, false);
        g.blit(PAISAJE, 0, 0, 0, 0, W, H, W, H);
        g.pose().popPose();
        float desde = PantallaInicio.APARECEN;
        if (entrada < desde || !Temas.hayCobblemon()) {
            aparecidos = 0;
            petalos(g, ancho, alto, t);
            return;
        }
        // uno cruza volando a lo lejos
        float v = (t % 40f) / 24f;
        if (v < 1) {
            float x = -150 + v * (W + 300);
            float y = 200 + Mth.sin(v * 11) * 26;
            PokemonVivo.dibujar(g, "vuela", t % 80f < 40f ? "pidgeot" : "butterfree", ox + x * s, oy + y * s, 78 * s, 78, "FLY", 0, 0);
        }
        long ahora = Util.getMillis();
        float mx = (ratonX + 1) / 2 * ancho;
        float my = (ratonY + 1) / 2 * alto;
        for (int i = 0; i < LUGARES.length; i++) {
            Lugar l = LUGARES[i];
            float a = (entrada - desde - i * 0.13f) / 0.45f;
            if (a <= 0) {
                continue;
            }
            if (aparecidos == i) {
                aparecidos++;
                if (a < 1) {
                    Sonidos.tocar("salto", 0.8f + i * 0.09f, 0.45f);
                }
            }
            a = Math.min(1, a);
            // crece pasándose un poquito, y cae de un saltito
            float crece = a < 1 ? (float) (1 + 2.2 * Math.pow(a - 1, 3) + 1.2 * Math.pow(a - 1, 2)) : 1;
            float brinca = Mth.sin(a * Mth.PI) * 0.35f;
            float sal = (ahora - SALTO[i]) / 1000f;
            if (sal < 0.9f) {
                float q = (sal % 0.45f) / 0.45f;
                brinca = 4 * q * (1 - q) * (sal < 0.45f ? 0.5f : 0.22f);
            }
            float px = l.px * s;
            float fx = ox + l.x * s;
            float fy = oy + l.y * s;
            sombra(g, fx, fy, px * 0.34f * Math.max(0.6f, l.alto * 0.62f) * crece * (1 - brinca * 0.4f));
            float cabX = Mth.clamp((mx - fx) / (ancho * 0.35f), -1, 1) * 38 - l.giro * 0.5f;
            float cabY = Mth.clamp((my - (fy - l.alto * px)) / (alto * 0.5f), -1, 1) * 22;
            PokemonVivo.dibujar(g, "menu", l.especie, fx, fy - brinca * px, px * Math.max(0.05f, crece), l.giro, "STAND", Config.actual.animaciones ? -cabX : 0,
                    Config.actual.animaciones ? cabY : 0);
            PANTALLA[i * 4] = fx;
            PANTALLA[i * 4 + 1] = fy;
            PANTALLA[i * 4 + 2] = Math.max(l.alto * px * 0.42f, 10);
            PANTALLA[i * 4 + 3] = l.alto * px;
            if (a < 1) {
                estallido(g, fx, fy - l.alto * px * 0.4f, a, px * l.alto * 0.7f, 0xFFFFFF, i);
            }
            if (sal < 0.9f) {
                estallido(g, fx, fy - l.alto * px * 0.7f, sal / 0.9f, px * l.alto * 0.7f, 0xFF8AB5, i + 40);
            }
        }
        petalos(g, ancho, alto, t);
    }

    /** Clic en un Pokémon del menú: grita y brinca. */
    public static boolean clic(double x, double y) {
        if (aparecidos == 0) {
            return false;
        }
        for (int i = LUGARES.length - 1; i >= 0; i--) {
            float fx = PANTALLA[i * 4];
            float fy = PANTALLA[i * 4 + 1];
            if (Math.abs(x - fx) <= PANTALLA[i * 4 + 2] && y <= fy + 2 && y >= fy - PANTALLA[i * 4 + 3]) {
                SALTO[i] = Util.getMillis();
                Sonidos.grito(LUGARES[i].especie);
                return true;
            }
        }
        return false;
    }

    private static void estallido(GuiGraphics g, float x, float y, float p, float radio, int color, int semilla) {
        for (int i = 0; i < 16; i++) {
            float ang = (i + azar(semilla * 31 + i)) / 16f * Mth.TWO_PI;
            float r = radio * (0.3f + p) * (0.6f + 0.6f * azar(semilla * 17 + i));
            punto(g, x + Mth.cos(ang) * r, y + Mth.sin(ang) * r * 0.8f - p * 6, i % 3 == 0 ? 2 : 1, (int) (240 * (1 - p)) << 24 | (i % 2 == 0 ? color : 0xFFF1B0));
        }
    }

    /** Pétalos de cerezo que pasan por delante, con el viento. */
    private static void petalos(GuiGraphics g, int ancho, int alto, float t) {
        if (!Config.actual.animaciones) {
            return;
        }
        for (int i = 0; i < 46; i++) {
            float cerca = 0.5f + azar(i + 11) * 1.1f;
            float p = (t * (0.045f + 0.05f * cerca) + azar(i)) % 1f;
            float x = (1.15f - 1.35f * p) * ancho + (azar(i + 60) - 0.3f) * ancho * 0.8f + Mth.sin(t * 1.3f + i) * 9 * cerca;
            float y = -10 + (alto + 20) * p * (0.7f + 0.5f * azar(i + 90)) + Mth.sin(t * 2.1f + i * 2) * 4;
            int a = (int) (225 * Math.min(1, Math.min(p * 8, (1 - p) * 6)));
            int col = a << 24 | (i % 3 == 0 ? 0xFFD6E6 : i % 3 == 1 ? 0xF9A3C4 : 0xF27FAE);
            if (a < 6) {
                continue;
            }
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(t * (40 + 60 * azar(i + 30)) + i * 50));
            g.pose().scale(cerca, cerca * (0.45f + 0.55f * Math.abs(Mth.sin(t * 2.4f + i))), 1);
            g.fill(-1, -1, 2, 1, col);
            g.fill(0, -2, 1, 2, col);
            g.pose().popPose();
        }
    }

    private static void punto(GuiGraphics g, float x, float y, int l, int color) {
        if ((color >>> 24) < 6) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.fill(0, 0, l, l, color);
        g.pose().popPose();
    }

    private static float azar(int n) {
        int h = n * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535f;
    }

    /** Sombra redonda en el pasto, para que se vean parados y no pegados. */
    private static void sombra(GuiGraphics g, float x, float y, float r) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        for (int i = 0; i < 4; i++) {
            float k = r * (1 - i * 0.18f);
            int pasos = Math.max(3, (int) (k / 2));
            for (int j = -pasos; j < pasos; j++) {
                float yy = j * 0.3f * k / pasos;
                float an = k * Mth.sqrt(Math.max(0, 1 - (j / (float) pasos) * (j / (float) pasos)));
                g.pose().pushPose();
                g.pose().translate(-an, yy, 0);
                g.pose().scale(an * 2, 0.32f * k / pasos, 1);
                g.fill(0, 0, 1, 1, 0x1C0A1408);
                g.pose().popPose();
            }
        }
        g.pose().popPose();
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
}
