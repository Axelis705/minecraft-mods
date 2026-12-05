//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.AxelisCore;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * (Cliente; para grabar videos, 1.20.1) Skins de jugador desde archivos: {@code <juego>/axelis_estudio/pieles/<Nombre>.png} (64x64,
 * como las de Minecraft; se nota sola si es de brazos delgados). Sirven para el jugador propio ({@link #ponerJugador}: en la grabación
 * de la nube el jugador se llama "Dev" y saldría con una skin de Minecraft) y para los {@link Actor}es. El repositorio es público: las
 * skins de personas de verdad no se suben, la nube las recibe aparte. Con {@code -Daxcore.piel=Nombre} el jugador se viste solo al
 * entrar al mundo.
 */
public final class Pieles {
    /** Una skin lista: su textura y si es de brazos delgados (tipo "Alex"). */
    public record Piel(ResourceLocation textura, boolean delgada) {
    }

    private static final Map<String, Piel> CARGADAS = new ConcurrentHashMap<>();
    private static final Map<UUID, Piel> PUESTAS = new ConcurrentHashMap<>();
    private static final String PROPIA = System.getProperty("axcore.piel", "").trim();
    private static boolean propiaPuesta;
    private static Field mapa, pendiente, modelo;
    private static boolean sinReflexion;

    private Pieles() {
    }

    /** La carpeta de las skins. */
    public static Path carpeta() {
        return net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("axelis_estudio").resolve("pieles");
    }

    /**
     * Carga una skin por su nombre: un archivo de la carpeta ({@code "Odette"} → {@code Odette.png}, sin importar mayúsculas) o una
     * textura de un mod ({@code "mimod:textures/entity/pieles/nilo.png"}). Null si no está.
     */
    public static Piel cargar(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return null;
        }
        Piel ya = CARGADAS.get(nombre);
        if (ya != null) {
            return ya;
        }
        Minecraft mc = Minecraft.getInstance();
        try {
            if (nombre.contains(":")) {
                ResourceLocation rl = ResourceLocation.tryParse(nombre);
                if (rl == null) {
                    return null;
                }
                var r = mc.getResourceManager().getResource(rl);
                if (r.isEmpty()) {
                    return null;
                }
                boolean delgada;
                try (InputStream in = r.get().open(); NativeImage img = NativeImage.read(in)) {
                    delgada = delgada(img);
                }
                Piel p = new Piel(rl, delgada);
                CARGADAS.put(nombre, p);
                return p;
            }
            Path f = buscar(nombre);
            if (f == null) {
                AxelisCore.LOGGER.warn("AXCORE_GRABAR no está la skin {} en {}", nombre, carpeta());
                return null;
            }
            NativeImage img;
            try (InputStream in = Files.newInputStream(f)) {
                img = NativeImage.read(in);
            }
            if (img.getWidth() != img.getHeight()) {
                AxelisCore.LOGGER.warn("AXCORE_GRABAR la skin {} no es cuadrada ({}x{}): usar una de 64x64", nombre, img.getWidth(), img.getHeight());
            }
            boolean delgada = delgada(img);
            ResourceLocation rl = new ResourceLocation(AxelisCore.MODID, "pieles/" + nombre.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"));
            mc.getTextureManager().register(rl, new DynamicTexture(img));
            Piel p = new Piel(rl, delgada);
            CARGADAS.put(nombre, p);
            AxelisCore.LOGGER.info("AXCORE_GRABAR skin {} ({})", nombre, delgada ? "brazos delgados" : "brazos normales");
            return p;
        } catch (Exception e) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo cargar la skin {}: {}", nombre, e.toString());
            return null;
        }
    }

    private static Path buscar(String nombre) throws java.io.IOException {
        Path d = carpeta();
        if (!Files.isDirectory(d)) {
            return null;
        }
        String quiero = nombre.toLowerCase(Locale.ROOT).endsWith(".png") ? nombre : nombre + ".png";
        try (Stream<Path> s = Files.list(d)) {
            return s.filter(p -> p.getFileName().toString().equalsIgnoreCase(quiero)).findFirst().orElse(null);
        }
    }

    /** ¿Brazos delgados? En las skins de 64x64 de brazos delgados la columna 54 del brazo derecho está vacía. */
    static boolean delgada(NativeImage img) {
        int k = img.getWidth() / 64;
        if (k < 1 || img.getHeight() < img.getWidth()) {
            return false;
        }
        int vacios = 0;
        for (int y = 20; y < 32; y++) {
            if ((img.getPixelRGBA(54 * k, y * k) >>> 24) == 0) {
                vacios++;
            }
        }
        return vacios >= 10;
    }

    /** Le pone esa skin al jugador propio (true si se pudo). */
    public static boolean ponerJugador(String nombre) {
        Minecraft mc = Minecraft.getInstance();
        Piel p = cargar(nombre);
        if (p == null || mc.player == null) {
            return false;
        }
        poner(mc.player, p);
        return true;
    }

    /** Le pone una skin a un jugador (solo se ve en esta computadora). */
    public static void poner(AbstractClientPlayer jugador, Piel piel) {
        PUESTAS.put(jugador.getUUID(), piel);
        aplicar(jugador.getUUID(), piel);
    }

    /** Le quita la skin puesta (vuelve la suya en cuanto Minecraft la vuelva a pedir). */
    public static void quitar(UUID jugador) {
        PUESTAS.remove(jugador);
    }

    /** (Cada tick del cliente) Que las skins puestas sigan puestas; la del jugador propio al entrar al mundo. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            propiaPuesta = false;
            return;
        }
        if (!propiaPuesta && !PROPIA.isEmpty()) {
            propiaPuesta = true;
            ponerJugador(PROPIA);
        }
        PUESTAS.forEach(Pieles::aplicar);
    }

    /** Mete la skin en los datos del jugador que tiene la lista de jugadores (de ahí la saca Minecraft para dibujarlo). */
    private static void aplicar(UUID id, Piel piel) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        if (info == null || sinReflexion) {
            return;
        }
        try {
            if (mapa == null) {
                // por tipo (en el juego de verdad los nombres no son estos): el único Map, el único boolean y el único String
                for (Field f : PlayerInfo.class.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers())) {
                        continue;
                    }
                    if (Map.class.isAssignableFrom(f.getType())) {
                        mapa = f;
                    } else if (f.getType() == boolean.class) {
                        pendiente = f;
                    } else if (f.getType() == String.class) {
                        modelo = f;
                    }
                }
                if (mapa == null || pendiente == null || modelo == null) {
                    throw new NoSuchFieldException("PlayerInfo cambió");
                }
                mapa.setAccessible(true);
                pendiente.setAccessible(true);
                modelo.setAccessible(true);
            }
            // ya "pedidas" (que Minecraft no las vuelva a buscar), con la nuestra
            pendiente.setBoolean(info, true);
            @SuppressWarnings("unchecked")
            Map<MinecraftProfileTexture.Type, ResourceLocation> m = (Map<MinecraftProfileTexture.Type, ResourceLocation>) mapa.get(info);
            m.put(MinecraftProfileTexture.Type.SKIN, piel.textura());
            modelo.set(info, piel.delgada() ? "slim" : "default");
        } catch (ReflectiveOperationException | RuntimeException e) {
            sinReflexion = true;
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo poner la skin del jugador: {}", e.toString());
        }
    }
}
//#endif
