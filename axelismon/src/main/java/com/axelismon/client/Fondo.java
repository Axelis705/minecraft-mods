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
 * El fondo de los menús: un paisaje de Minecraft (una captura del juego) y, encima, un Pokémon de Cobblemon vivo: llega
 * volando, aterriza, ruge, sigue al mouse con la cabeza y ataca al hacerle clic (pokemonDelMenu en la config). En la config, fondoMenu puede ser "pokemon", "imagen" (config/axelismon/fondo.png) o "minecraft".
 */
public final class Fondo {
    private Fondo() {
    }

    private static final ResourceLocation PAISAJE = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/paisaje.png");
    private static final ResourceLocation MANO = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/mano.png");
    private static final ResourceLocation IMAGEN = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "fondo_propio");
    /** Tamaño del paisaje en su propia medida; todo lo demás se coloca con estas coordenadas. */
    private static final int W = 1920;
    private static final int H = 1080;

    /** Dónde se para el protagonista (los pies) y hacia dónde mira. */
    private static final float PX = 1345;
    private static final float PY = 985;
    private static final float GIRO = -16;
    /** Lo que tarda en llegar volando y aterrizar. */
    private static final float LLEGA = 1.1f;

    private static boolean enVuelo;
    private static long aterrizo = -100000;
    private static long clic = -100000;
    private static int clics;
    /** Su recuadro en la pantalla, para el clic: centro, pies, medio ancho y alto. */
    private static final float[] CAJA = new float[4];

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

    /** t: segundos desde que empezó la entrada (el Pokémon llega volando). Negativo = sin Pokémon, para los menús borrosos. */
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
        float a = (entrada - PantallaInicio.APARECE) / LLEGA;
        String especie = Config.actual.pokemonDelMenu;
        CAJA[3] = 0;
        if (a <= 0 || especie == null || especie.isBlank() || !Temas.hayCobblemon()) {
            enVuelo = a <= 0 && entrada >= 0;
            petalos(g, ancho, alto, t);
            return;
        }
        PokemonVivo.Datos d = PokemonVivo.datos(especie);
        long ahora = Util.getMillis();
        // los grandes llenan la pantalla; los chicos se ven grandes, pero no gigantes
        float mide = Mth.clamp(330 + d.alto() * 150, 420, 700) * s;
        float px = mide / d.alto();
        float fx = ox + PX * s;
        float fy = oy + PY * s;
        float x = fx;
        float y = fy;
        String pose = "STAND";
        float giro = GIRO;
        float crece = 1;
        if (a < 1) {
            float q = 1 - a;
            if (d.vuela()) {
                // entra por arriba a la derecha, frena aleteando y se posa
                x += q * q * ancho * 0.55f;
                y -= (float) Math.pow(q, 1.5) * alto * 0.95f;
                giro = GIRO - 50 * q;
                crece = 0.55f + 0.45f * a;
                pose = a < 0.6f ? "FLY" : "HOVER";
            } else {
                y -= q * q * alto * 1.1f;
            }
        } else if (enVuelo) {
            enVuelo = false;
            aterrizo = ahora;
            Sonidos.tocar("aterriza", 1f, 0.9f);
            Sonidos.grito(especie);
            PokemonVivo.animar("menu", especie, "cry");
        }
        float at = (ahora - aterrizo) / 1000f;
        float ck = (ahora - clic) / 1000f;
        float bw = px * Math.max(0.55f, d.alto() * 0.42f);
        sombra(g, fx, fy, bw * (a < 1 ? 0.35f + 0.65f * a : 1));
        polvo(g, fx, fy, at, bw * 2.1f);
        float mx = (ratonX + 1) / 2 * ancho;
        float my = (ratonY + 1) / 2 * alto;
        float cabX = 0;
        float cabY = 0;
        if (Config.actual.animaciones && a >= 1) {
            cabX = -(Mth.clamp((mx - fx) / (ancho * 0.4f), -1, 1) * 42 - GIRO * 0.5f);
            cabY = Mth.clamp((my - (fy - mide * 0.8f)) / (alto * 0.5f), -1, 1) * 20;
        }
        PokemonVivo.dibujar(g, "menu", especie, x, y, px * crece, giro, pose, cabX, cabY);
        if (a >= 1) {
            CAJA[0] = fx;
            CAJA[1] = fy;
            CAJA[2] = bw * 1.25f;
            CAJA[3] = mide * 1.05f;
        }
        int color = color(d.tipo());
        brasas(g, x, y, bw * 1.5f, mide, t, color, a < 1 ? 0.4f : 1f);
        if (ck < 0.8f) {
            estallido(g, fx, fy - mide * 0.55f, ck / 0.8f, mide * 0.6f, color, clics);
        }
        petalos(g, ancho, alto, t);
        if (a >= 1) {
            manita(g, Math.min(fx + bw * 1.2f, ancho - 26), fy - mide * 0.13f, t, (entrada - PantallaInicio.APARECE - LLEGA - 1.2f) / 0.6f, ck);
        }
    }

    /** Una mano que hace clic junto al Pokémon, para que se entienda que se puede tocar. Se esconde un rato después de cada clic. */
    private static void manita(GuiGraphics g, float x, float y, float t, float sale, float desdeClic) {
        float a = Mth.clamp(sale, 0, 1) * (clics == 0 ? 1 : Mth.clamp((desdeClic - 14) / 0.6f, 0, 1));
        if (a <= 0.02f) {
            return;
        }
        float f = t % 1.7f / 1.7f;
        // baja, toca y vuelve a subir
        float toca = f < 0.3f ? f / 0.3f : f < 0.45f ? 1 : Math.max(0, 1 - (f - 0.45f) / 0.25f);
        toca = toca * toca * (3 - 2 * toca);
        float p = (f - 0.32f) / 0.5f;
        if (p > 0 && p < 1) {
            for (int i = 0; i < 8; i++) {
                float ang = i / 8f * Mth.TWO_PI + 0.39f;
                float r = 4 + 8 * p;
                punto(g, x + Mth.cos(ang) * r - 1, y + Mth.sin(ang) * r - 1, 2, (int) (230 * a * (1 - p)) << 24 | 0xFFF1B0);
            }
        }
        g.pose().pushPose();
        g.pose().translate(x - 4, y + 4 - 5 * toca + 2, 0);
        float s = 1.12f - 0.12f * toca;
        g.pose().scale(s, s, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1f, 1f, 1f, a);
        g.blit(MANO, 0, 0, 0, 0, 14, 17, 14, 17);
        g.setColor(1f, 1f, 1f, 1f);
        g.pose().popPose();
    }

    /** Cuánto tiembla la pantalla por el aterrizaje o el rugido (0 = nada). */
    static float golpe() {
        long ahora = Util.getMillis();
        float a = 1 - (ahora - aterrizo) / 450f;
        float b = 1 - (ahora - clic) / 350f;
        return a > 0 && a <= 1 ? 4f * a * a : b > 0 && b <= 1 ? 1.4f * b * b : 0;
    }

    /** Clic en el Pokémon del menú: ruge o hace un ataque. */
    public static boolean clic(double x, double y) {
        if (CAJA[3] <= 0 || Math.abs(x - CAJA[0]) > CAJA[2] || y > CAJA[1] + 2 || y < CAJA[1] - CAJA[3] || Util.getMillis() - clic < 900) {
            return false;
        }
        clic = Util.getMillis();
        String especie = Config.actual.pokemonDelMenu;
        String[] orden = {"cry", "special", "physical", "status"};
        PokemonVivo.animar("menu", especie, orden[clics++ % orden.length], "cry");
        Sonidos.grito(especie);
        Sonidos.tocar("ataque", 0.95f + 0.05f * (clics % 3), 0.7f);
        return true;
    }

    /** El color de las chispas, según su tipo. */
    private static int color(String tipo) {
        return switch (tipo) {
            case "fire" -> 0xFF9A3D;
            case "water", "ice" -> 0x7CCBFF;
            case "grass", "bug" -> 0x9BE36A;
            case "electric" -> 0xFFE45A;
            case "psychic", "fairy" -> 0xFF9AD8;
            case "ghost", "poison", "dragon" -> 0xB58CFF;
            case "dark" -> 0x8C7AA8;
            case "ground", "rock", "fighting" -> 0xE0B070;
            case "steel", "flying" -> 0xD8E4F4;
            default -> 0xFFF1C8;
        };
    }

    /** Chispas del color de su tipo que suben a su alrededor. */
    private static void brasas(GuiGraphics g, float x, float y, float medio, float alto, float t, int color, float fuerza) {
        if (!Config.actual.animaciones) {
            return;
        }
        for (int i = 0; i < 44; i++) {
            float vida = (t * (0.16f + 0.22f * azar(i + 700)) + azar(i + 740)) % 1f;
            float bx = x + (azar(i + 780) * 2 - 1) * medio + Mth.sin(t * 1.7f + i) * 6;
            float by = y - vida * alto * (0.6f + 0.6f * azar(i + 820));
            float f = fuerza * Math.min(1, Math.min(vida * 6, (1 - vida) * 2.2f)) * (0.6f + 0.4f * Mth.sin(t * 9 + i * 2));
            int l = i % 4 == 0 ? 2 : 1;
            punto(g, bx - 1, by - 1, l + 2, (int) (70 * f) << 24 | color);
            punto(g, bx, by, l, (int) (255 * f) << 24 | (i % 3 == 0 ? 0xFFF6D8 : color));
        }
    }

    /** El polvo y los pétalos que levanta al aterrizar. */
    private static void polvo(GuiGraphics g, float x, float y, float t, float radio) {
        if (t < 0 || t > 1.1f) {
            return;
        }
        float p = t / 1.1f;
        float abre = 1 - (1 - p) * (1 - p) * (1 - p);
        for (int i = 0; i < 90; i++) {
            float ang = i / 90f * Mth.TWO_PI;
            float r = radio * abre * (0.55f + 0.6f * azar(i + 500));
            float px = x + Mth.cos(ang) * r;
            float py = y + Mth.sin(ang) * r * 0.26f - azar(i + 540) * 34 * Mth.sin(p * Mth.PI);
            int l = 1 + (int) (azar(i + 580) * 4 * (1 - p * 0.5f));
            int c = i % 3 == 0 ? 0xF9A3C4 : i % 3 == 1 ? 0xE8DCC0 : 0xBFD98A;
            punto(g, px, py, l, (int) (210 * (1 - p)) << 24 | c);
        }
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
