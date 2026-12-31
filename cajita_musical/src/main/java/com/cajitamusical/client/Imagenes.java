package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Regalo;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Las skins y la foto que están junto a regalo.txt. Si falta alguna, se usa la de ejemplo que trae el mod. */
final class Imagenes {
    private Imagenes() {
    }

    /** {@code ojo[i]}: en qué columnas de la cara están los ojos (para que parpadee). */
    record Skin(ResourceLocation rl, boolean[] ojo) {
    }

    record Foto(ResourceLocation rl, float proporcion) {
    }

    private static final Map<String, Skin> SKINS = new HashMap<>();
    private static final Map<String, Foto> FOTOS = new HashMap<>();
    private static int n;

    /** Se cerró o se volvió a abrir la cajita: se vuelven a leer los archivos. */
    static void olvidar() {
        SKINS.values().forEach(s -> Minecraft.getInstance().getTextureManager().release(s.rl()));
        FOTOS.values().forEach(s -> Minecraft.getInstance().getTextureManager().release(s.rl()));
        SKINS.clear();
        FOTOS.clear();
        munecos[0] = munecos[1] = null;
    }

    private static NativeImage leer(String archivo, String ejemplo) {
        try {
            Path f = Regalo.carpeta().resolve(archivo).normalize();
            if (f.startsWith(Regalo.carpeta()) && Files.exists(f)) {
                try (InputStream in = Files.newInputStream(f)) {
                    return NativeImage.read(in);
                }
            }
            CajitaMusical.LOG.warn("Cajita musical: no está la imagen {} en {}", archivo, Regalo.carpeta());
        } catch (Exception e) {
            CajitaMusical.LOG.warn("Cajita musical: no se pudo leer {} (tiene que ser un .png): {}", archivo, e.toString());
        }
        try (InputStream in = Imagenes.class.getResourceAsStream("/ejemplo/" + ejemplo)) {
            return NativeImage.read(in);
        } catch (Exception e) {
            return new NativeImage(64, 64, true);
        }
    }

    private static final Muneco[] munecos = new Muneco[2];

    /** La persona 0 o 1 de la pareja. */
    static Muneco persona(int i) {
        if (munecos[i] == null) {
            munecos[i] = new Muneco(skin(Regalo.skin(i), i == 0 ? "ella.png" : "el.png"), Regalo.delgados(i));
        }
        return munecos[i];
    }

    private static Skin skin(String archivo, String ejemplo) {
        return SKINS.computeIfAbsent(archivo, a -> {
            NativeImage m = leer(a, ejemplo);
            if (m.getWidth() != 64 || m.getHeight() != 64) {
                CajitaMusical.LOG.warn("Cajita musical: la skin {} tiene que medir 64 x 64", a);
                m.close();
                m = leer("no-esta", ejemplo);
            }
            boolean[] ojo = new boolean[8];
            for (int x = 0; x < 8; x++) {
                // el blanco del ojo y lo que tiene al lado
                ojo[x] = blanco(m.getPixelRGBA(8 + x, 12)) || blanco(m.getPixelRGBA(8 + x, 13)) || x > 0 && x < 7 && (x == 2 || x == 5);
            }
            return new Skin(registrar(m), ojo);
        });
    }

    private static boolean blanco(int c) {
        return (c & 255) > 215 && (c >> 8 & 255) > 215 && (c >> 16 & 255) > 215;
    }

    static Foto foto() {
        return FOTOS.computeIfAbsent(Regalo.foto(), a -> {
            NativeImage m = leer(a, "foto.png");
            float p = m.getWidth() / (float) m.getHeight();
            return new Foto(registrar(m), p);
        });
    }

    private static ResourceLocation registrar(NativeImage m) {
        ResourceLocation r = CajitaMusical.rl("dinamica/" + n++);
        Minecraft.getInstance().getTextureManager().register(r, new DynamicTexture(m));
        return r;
    }
}
