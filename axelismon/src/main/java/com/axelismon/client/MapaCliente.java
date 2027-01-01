package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import com.axelismon.MapaPayload;
import com.axelismon.RespuestaPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.InflaterInputStream;

/** El mapa de la isla en el cliente: qué zonas están descubiertas, su dibujo (con los colores de las texturas del juego) y la tecla M. */
public final class MapaCliente {
    private MapaCliente() {
    }

    /** Una zona ya pintada: completa y a la cuarta parte, para verla de lejos sin que parpadee. */
    static final class Lamina {
        int x;
        int z;
        int ancho;
        int alto;
        ResourceLocation cerca;
        ResourceLocation lejos;
    }

    static final Set<Integer> DESCUBIERTAS = new TreeSet<>();
    static final Set<Integer> ABIERTAS = new TreeSet<>();
    /** Por qué no puede entrar todavía: "z3" la ciudad 3, "g3" su gimnasio. */
    static final Map<String, String> FALTA = new HashMap<>();
    static final Map<Integer, Lamina> LAMINAS = new HashMap<>();
    private static final Map<Integer, byte[][]> TROZOS = new HashMap<>();
    private static final Map<Integer, Integer> PEDIR = new HashMap<>();
    /** La que se acaba de descubrir y todavía no se ha visto abrirse. */
    static int nueva;
    static boolean hay;
    private static int espera;
    static KeyMapping tecla;

    static void registrar() {
        tecla = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.axelismon.mapa", InputConstants.Type.KEYSYM, 77, "key.categories.axelismon"));
        ClientPlayNetworking.registerGlobalReceiver(MapaPayload.TYPE, (p, c) -> recibir(p));
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(MapaCliente::vaciar));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (tecla.consumeClick()) {
                if (mc.screen == null) {
                    if (hay) {
                        mc.setScreen(new PantallaMapa());
                    } else {
                        Avisos.poner(com.axelismon.Aviso.Icono.CANDADO, com.axelismon.Aviso.AZUL, "Mapa", "Aquí no hay mapa de la isla", "");
                    }
                }
            }
            if (mc.level == null) {
                return;
            }
            // lo que falta por recibir: si el servidor todavía lo está dibujando, se vuelve a pedir
            for (Map.Entry<Integer, Integer> e : PEDIR.entrySet()) {
                if (e.getValue() > 0) {
                    e.setValue(e.getValue() - 1);
                    if (e.getValue() == 0) {
                        ClientPlayNetworking.send(new RespuestaPayload("mapa", String.valueOf(e.getKey())));
                    }
                }
            }
            // al terminar de hablar con el vigía, el mapa se abre solo para ver cómo se descubre
            if (nueva > 0 && mc.screen == null && LAMINAS.containsKey(nueva) && !EnBatalla.si()) {
                if (++espera > 12) {
                    espera = 0;
                    mc.setScreen(new PantallaMapa());
                }
            } else {
                espera = 0;
            }
        });
    }

    private static void vaciar() {
        LAMINAS.values().forEach(l -> {
            Minecraft.getInstance().getTextureManager().release(l.cerca);
            Minecraft.getInstance().getTextureManager().release(l.lejos);
        });
        LAMINAS.clear();
        TROZOS.clear();
        PEDIR.clear();
        DESCUBIERTAS.clear();
        ABIERTAS.clear();
        FALTA.clear();
        nueva = 0;
        hay = false;
    }

    private static void numeros(String s, Set<Integer> d) {
        d.clear();
        for (String q : s.split(",")) {
            if (!q.isEmpty()) {
                d.add(Integer.parseInt(q));
            }
        }
    }

    private static void recibir(MapaPayload p) {
        if (p.zona() == 0) {
            String[] q = p.texto().split("\\|", 4);
            FALTA.clear();
            for (String f : q.length > 3 ? q[3].split(";") : new String[0]) {
                if (f.indexOf('=') > 0) {
                    FALTA.put(f.substring(0, f.indexOf('=')), f.substring(f.indexOf('=') + 1));
                }
            }
            hay = true;
            numeros(q[0], DESCUBIERTAS);
            numeros(q[1], ABIERTAS);
            if (!q[2].equals("0")) {
                nueva = Integer.parseInt(q[2]);
            }
            for (int z : DESCUBIERTAS) {
                if (!LAMINAS.containsKey(z) && !PEDIR.containsKey(z)) {
                    PEDIR.put(z, z == nueva ? 1 : 20 + z * 10);
                }
            }
            return;
        }
        if (p.partes() == 0) {
            PEDIR.put(p.zona(), 20);
            return;
        }
        byte[][] t = TROZOS.computeIfAbsent(p.zona(), k -> new byte[p.partes()][]);
        if (t.length != p.partes()) {
            TROZOS.put(p.zona(), t = new byte[p.partes()][]);
        }
        t[p.parte()] = p.datos();
        if (Arrays.stream(t).allMatch(java.util.Objects::nonNull)) {
            TROZOS.remove(p.zona());
            PEDIR.put(p.zona(), 0);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            for (byte[] b : t) {
                o.writeBytes(b);
            }
            abrir(p.zona(), o.toByteArray());
        }
    }

    // ------------------------------------------------------------------ pintar

    private static void abrir(int zona, byte[] b) {
        try (DataInputStream r = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(b)))) {
            int[] c = {r.readInt(), r.readInt(), r.readInt(), r.readInt()};
            int w = c[2] - c[0];
            int h = c[3] - c[1];
            String[] bloques = new String[r.readUnsignedShort()];
            for (int i = 0; i < bloques.length; i++) {
                bloques[i] = r.readUTF();
            }
            String[] biomas = new String[r.readUnsignedShort()];
            for (int i = 0; i < biomas.length; i++) {
                biomas[i] = r.readUTF();
            }
            byte[] alta = r.readNBytes(w * h);
            byte[] baja = r.readNBytes(w * h);
            byte[] altura = r.readNBytes(w * h);
            byte[] agua = r.readNBytes(w * h);
            byte[] bioma = r.readNBytes(w * h);
            // los colores de cada bloque se sacan aquí (hacen falta los modelos); pintar millones de puntos va aparte
            int[] color = new int[bloques.length];
            int[] tinta = new int[bloques.length];
            for (int i = 1; i < bloques.length; i++) {
                int[] q = color(bloques[i]);
                color[i] = q[0];
                tinta[i] = q[1];
            }
            int[][] tb = new int[biomas.length][];
            var reg = Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.BIOME);
            for (int i = 0; i < biomas.length; i++) {
                Biome q = reg.get(ResourceLocation.parse(biomas[i]));
                tb[i] = q == null ? new int[]{0x7CBD6B, 0x59AE30, 0x3F76E4} : new int[]{q.getGrassColor(0, 0), q.getFoliageColor(), q.getWaterColor()};
            }
            Util.backgroundExecutor().execute(() -> {
                byte a = 0;
                for (int i = 0; i < altura.length; i++) {
                    a = altura[i] += a;
                }
                NativeImage n = new NativeImage(w, h, true);
                for (int z = 0; z < h; z++) {
                    for (int x = 0; x < w; x++) {
                        int i = z * w + x;
                        int q = (alta[i] & 255) << 8 | baja[i] & 255;
                        if (q == 0) {
                            if (MapaIsla.toca(c[0] + x, c[1] + z, zona)) {
                                n.setPixelRGBA(x, z, abgr(0x2A4F9E));
                            }
                            continue;
                        }
                        int[] t = tb[Math.min(tb.length - 1, bioma[i] & 255)];
                        int k = color[q];
                        k = tinta[q] == 1 ? por(k, t[0]) : tinta[q] == 2 ? por(k, t[1]) : k;
                        int y = altura[i] & 255;
                        int prof = agua[i] & 255;
                        float luz;
                        if (prof > 0) {
                            k = mezcla(k, por(0xC8D4E8, t[2]), Math.min(0.94f, 0.55f + prof * 0.035f));
                            luz = 1 - Math.min(prof, 26) * 0.017f;
                        } else {
                            int norte = z > 0 && (alta[i - w] | baja[i - w]) != 0 ? altura[i - w] & 255 : y;
                            int oeste = x > 0 && (alta[i - 1] | baja[i - 1]) != 0 ? altura[i - 1] & 255 : y;
                            luz = 1 + Mth.clamp((y - norte) * 0.09f, -0.26f, 0.16f) + Mth.clamp((y - oeste) * 0.05f, -0.13f, 0.09f) + (y - 40) * 0.0011f;
                        }
                        n.setPixelRGBA(x, z, abgr(brillo(k, luz)));
                    }
                }
                NativeImage m = new NativeImage(w / 4, h / 4, true);
                for (int z = 0; z < h / 4; z++) {
                    for (int x = 0; x < w / 4; x++) {
                        int s0 = 0;
                        int s1 = 0;
                        int s2 = 0;
                        int hay = 0;
                        for (int j = 0; j < 16; j++) {
                            int v = n.getPixelRGBA(x * 4 + (j & 3), z * 4 + (j >> 2));
                            if (v >>> 24 != 0) {
                                s0 += v & 255;
                                s1 += v >> 8 & 255;
                                s2 += v >> 16 & 255;
                                hay++;
                            }
                        }
                        if (hay > 0) {
                            m.setPixelRGBA(x, z, Math.min(255, hay * 16) << 24 | s2 / hay << 16 | s1 / hay << 8 | s0 / hay);
                        }
                    }
                }
                // los puntos vacíos de la orilla llevan el color de su vecino (invisible): si no, al suavizar sale una raya oscura entre dos zonas
                int mw = w / 4;
                int mh = h / 4;
                for (int z = 0; z < mh; z++) {
                    for (int x = 0; x < mw; x++) {
                        if (m.getPixelRGBA(x, z) != 0) {
                            continue;
                        }
                        for (int j = 0; j < 9; j++) {
                            int vx = x + j % 3 - 1;
                            int vz = z + j / 3 - 1;
                            int v = vx < 0 || vz < 0 || vx >= mw || vz >= mh ? 0 : m.getPixelRGBA(vx, vz);
                            if (v >>> 24 != 0) {
                                m.setPixelRGBA(x, z, v & 0xFFFFFF);
                                break;
                            }
                        }
                    }
                }
                Minecraft.getInstance().execute(() -> {
                    if (!DESCUBIERTAS.contains(zona)) {
                        n.close();
                        m.close();
                        return;
                    }
                    Lamina l = new Lamina();
                    l.x = c[0];
                    l.z = c[1];
                    l.ancho = w;
                    l.alto = h;
                    l.cerca = textura("zona" + zona, n, false);
                    l.lejos = textura("zona" + zona + "_lejos", m, true);
                    LAMINAS.put(zona, l);
                    Axelismon.LOG.info("[Axelismon] Mapa de {} listo ({} x {})", MapaIsla.NOMBRE[zona], w, h);
                });
            });
        } catch (Exception e) {
            Axelismon.LOG.error("[Axelismon] No se pudo abrir el mapa de la zona {}", zona, e);
        }
    }

    static ResourceLocation textura(String n, NativeImage i, boolean suave) {
        ResourceLocation r = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "mapa/" + n);
        DynamicTexture t = new DynamicTexture(i);
        t.setFilter(suave, false);
        // que la orilla no se mezcle con la del lado contrario
        t.bind();
        com.mojang.blaze3d.systems.RenderSystem.texParameter(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_S, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
        com.mojang.blaze3d.systems.RenderSystem.texParameter(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_WRAP_T, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
        Minecraft.getInstance().getTextureManager().register(r, t);
        return r;
    }

    private static int abgr(int c) {
        return 0xFF000000 | (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255;
    }

    private static int por(int a, int b) {
        return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
    }

    static int mezcla(int a, int b, float k) {
        return (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255) << 16 | (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255) << 8 | (int) Mth.lerp(k, a & 255, b & 255);
    }

    private static int brillo(int c, float k) {
        return Math.min(255, (int) ((c >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((c & 255) * k));
    }

    private static final Map<String, int[]> COLORES = new HashMap<>();
    private static final Set<String> HOJAS = Set.of("oak_leaves", "jungle_leaves", "acacia_leaves", "dark_oak_leaves", "mangrove_leaves", "vine");
    private static final Set<String> PASTO = Set.of("grass_block", "short_grass", "tall_grass", "fern", "large_fern", "sugar_cane");

    /** {color promedio de su cara de arriba, 0 nada / 1 pasto / 2 hojas según el bioma}. */
    private static int[] color(String bloque) {
        return COLORES.computeIfAbsent(bloque, k -> {
            ResourceLocation r = ResourceLocation.parse(k);
            Block b = BuiltInRegistries.BLOCK.get(r);
            BlockState s = b.defaultBlockState();
            int tinta = HOJAS.contains(r.getPath()) ? 2 : PASTO.contains(r.getPath()) ? 1 : 0;
            if (r.getPath().equals("water")) {
                return new int[]{0x3F76E4, 0};
            }
            try {
                Minecraft mc = Minecraft.getInstance();
                var m = mc.getBlockRenderer().getBlockModel(s);
                List<BakedQuad> q = m.getQuads(s, Direction.UP, RandomSource.create(1));
                if (q.isEmpty()) {
                    q = m.getQuads(s, null, RandomSource.create(1)).stream().filter(x -> x.getDirection() == Direction.UP).toList();
                }
                TextureAtlasSprite t = q.isEmpty() ? m.getParticleIcon() : q.get(0).getSprite();
                int c = promedio(mc, t);
                if (tinta == 0 && !q.isEmpty() && q.get(0).isTinted()) {
                    int v = mc.getBlockColors().getColor(s, null, null, q.get(0).getTintIndex());
                    c = v == -1 ? c : por(c, v);
                }
                return new int[]{c, tinta};
            } catch (Exception e) {
                return new int[]{s.getMapColor(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).col, 0};
            }
        });
    }

    private static int promedio(Minecraft mc, TextureAtlasSprite t) throws java.io.IOException {
        ResourceLocation n = t.contents().name();
        try (var in = mc.getResourceManager().open(n.withPath("textures/" + n.getPath() + ".png")); NativeImage i = NativeImage.read(in)) {
            long r = 0;
            long g = 0;
            long b = 0;
            int hay = 0;
            for (int y = 0; y < Math.min(i.getWidth(), i.getHeight()); y++) {
                for (int x = 0; x < i.getWidth(); x++) {
                    int v = i.getPixelRGBA(x, y);
                    if (v >>> 24 > 60) {
                        r += v & 255;
                        g += v >> 8 & 255;
                        b += v >> 16 & 255;
                        hay++;
                    }
                }
            }
            return hay == 0 ? 0x808080 : (int) (r / hay) << 16 | (int) (g / hay) << 8 | (int) (b / hay);
        }
    }
}
