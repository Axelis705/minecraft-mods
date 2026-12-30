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

    /** Dónde se para cada uno: x, y de los pies, cuántos píxeles mide un bloque ahí y hacia dónde mira. Del más lejano al más cercano. */
    private record Lugar(String especie, float x, float y, float px, float giro) {
    }

    private static final Lugar[] LUGARES = {
            new Lugar("mareep", 1130, 700, 70, 40),
            new Lugar("wooloo", 1235, 715, 72, -30),
            new Lugar("snorlax", 1640, 850, 125, -28),
            new Lugar("bulbasaur", 250, 900, 190, 32),
            new Lugar("eevee", 880, 930, 200, 18),
            new Lugar("squirtle", 1120, 985, 225, -14),
            new Lugar("pikachu", 985, 1010, 250, 6),
    };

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

    /** pokemon: si se dibujan los Pokémon (en opciones y listas el fondo va borroso y solo estorbarían). */
    public static void dibujar(GuiGraphics g, int ancho, int alto, boolean pokemon) {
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
        if (!pokemon || !Temas.hayCobblemon()) {
            return;
        }
        // uno cruza volando a lo lejos
        float v = (t % 46f) / 26f;
        if (v < 1) {
            float x = -150 + v * (W + 300);
            float y = 250 + Mth.sin(v * 11) * 26;
            uno(g, "vuela", t % 92f < 46f ? "pidgeot" : "butterfree", ox, oy, s, x, y, 66, 78, "FLY");
        }
        for (Lugar l : LUGARES) {
            sombra(g, ox + l.x * s, oy + l.y * s, l.px * s * 0.42f);
            uno(g, "menu", l.especie, ox, oy, s, l.x, l.y, l.px, l.giro, "STAND");
        }
    }

    private static void uno(GuiGraphics g, String clave, String especie, float ox, float oy, float s, float x, float y, float px, float giro, String pose) {
        PokemonVivo.dibujar(g, clave, especie, ox + x * s, oy + y * s, px * s, giro, pose);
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
