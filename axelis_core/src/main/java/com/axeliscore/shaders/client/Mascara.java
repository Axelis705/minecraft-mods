package com.axeliscore.shaders.client;

//#if MC < 1.21.2
import com.axeliscore.AxelisCore;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
//#endif

/**
 * Un mapa chiquito del dibujo grande donde Minecraft junta todas las texturas de los bloques: dice qué es cada una (hojas, planta, agua,
 * algo que da luz). Se arma solo mirando los modelos de todos los bloques, también los de otros mods, y con él los shaders saben qué se
 * mueve con el viento, qué refleja y qué resplandece.
 */
final class Mascara {
    static final int HOJAS = 1, PLANTA = 2, AGUA = 3, LUZ = 4, PLANTA_ALTA = 5, PULIDO = 6, LAVA = 7;

    /** (Ultra) Qué tan pulido es un bloque, de 0 (áspero) a 255; de 204 en adelante es metal. Se decide por su nombre: sirve con otros mods. */
    static int pulido(String id) {
        if (id.contains("raw_") || id.contains("_ore") || id.contains("cobble") || id.contains("rail") || id.contains("sand") || id.contains("wool")) {
            return 0;
        }
        for (String m : new String[]{"iron_block", "gold_block", "copper_block", "netherite_block", "cut_copper", "exposed_copper", "weathered_copper",
                "oxidized_copper", "steel_block", "silver_block", "bronze_block"}) {
            if (id.endsWith(m)) {
                return 225;
            }
        }
        for (String m : new String[]{"diamond_block", "emerald_block", "lapis_block", "amethyst", "ice", "glass", "obsidian"}) {
            if (id.contains(m) && !id.contains("slice")) {
                return 190;
            }
        }
        for (String m : new String[]{"polished", "quartz", "glazed", "prismarine", "purpur", "smooth_stone", "marble", "tiles"}) {
            if (id.contains(m)) {
                return 130;
            }
        }
        return 0;
    }
    /** Cada punto del mapa vale por este cuadro de pixeles. */
    private static final int CELDA = 16;

    private Mascara() {
    }

    //#if MC < 1.21.2
    private static DynamicTexture textura;

    static void olvidar() {
        if (textura != null) {
            textura.close();
            textura = null;
        }
    }

    /** El número de la textura del mapa (la primera vez se arma: tarda un instante). */
    static int id() {
        if (textura == null) {
            textura = armar();
        }
        return textura.getId();
    }

    private static DynamicTexture armar() {
        long t0 = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        var formas = mc.getBlockRenderer().getBlockModelShaper();
        TextureAtlas atlas = mc.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        Map<TextureAtlasSprite, Integer> que = new HashMap<>();
        Map<TextureAtlasSprite, Integer> nivel = new HashMap<>();
        Set<TextureAtlasSprite> apagadas = new HashSet<>();
        Map<TextureAtlasSprite, Integer> pulidos = new HashMap<>();
        RandomSource azar = RandomSource.create(42);
        for (Block b : BuiltInRegistries.BLOCK) {
            BlockState base = b.defaultBlockState();
            boolean planta = b instanceof BushBlock && !(b instanceof net.minecraft.world.level.block.WaterlilyBlock);
            boolean varios = planta;
            int luz = base.getLightEmission(), brilla = pulido(BuiltInRegistries.BLOCK.getKey(b).getPath());
            for (BlockState e : b.getStateDefinition().getPossibleStates()) {
                varios |= e.getLightEmission() != luz || e.getLightEmission() > 0;
            }
            for (BlockState e : b.getStateDefinition().getPossibleStates()) {
                if (!varios && e != base) {
                    continue;
                }
                Set<TextureAtlasSprite> dibujos = new HashSet<>();
                try {
                    BakedModel m = formas.getBlockModel(e);
                    juntar(m, e, null, azar, dibujos);
                    for (Direction d : Direction.values()) {
                        juntar(m, e, d, azar, dibujos);
                    }
                } catch (RuntimeException ex) {
                    continue;               // un modelo de otro mod que solo sabe dibujarse dentro del mundo
                }
                int l = e.getLightEmission();
                for (TextureAtlasSprite s : dibujos) {
                    if (l > 0) {
                        nivel.merge(s, l, Math::max);
                    } else {
                        apagadas.add(s);
                    }
                    if (brilla > 0) {
                        pulidos.merge(s, brilla, Math::max);
                    }
                    if (b instanceof LeavesBlock) {
                        que.put(s, HOJAS);
                    } else if (planta) {
                        boolean arriba = e.hasProperty(DoublePlantBlock.HALF) && e.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
                        que.merge(s, arriba ? PLANTA_ALTA : PLANTA, Math::min);
                    }
                }
            }
        }
        // lo que da luz: solo los dibujos que nunca lleva un bloque apagado (el costado de un horno no brilla; su boca encendida sí)
        nivel.forEach((s, l) -> {
            if (!apagadas.contains(s) && l >= 4) {
                que.put(s, LUZ);
            }
        });
        fluido(atlas, Fluids.WATER, AGUA, que, nivel);
        fluido(atlas, Fluids.LAVA, LAVA, que, nivel);
        pulidos.forEach((s, p) -> {
            if (que.putIfAbsent(s, PULIDO) == null) {
                nivel.put(s, p);
            }
        });
        TextureAtlasSprite uno = que.keySet().iterator().next();
        int ancho = Math.round(uno.contents().width() / (uno.getU1() - uno.getU0())), alto = Math.round(uno.contents().height() / (uno.getV1() - uno.getV0()));
        NativeImage im = new NativeImage(Math.max(1, ancho / CELDA), Math.max(1, alto / CELDA), true);
        que.forEach((s, q) -> {
            int x0 = s.getX() / CELDA, y0 = s.getY() / CELDA, nx = Math.max(1, s.contents().width() / CELDA), ny = Math.max(1, s.contents().height() / CELDA);
            for (int y = 0; y < ny; y++) {
                for (int x = 0; x < nx; x++) {
                    if (x0 + x < im.getWidth() && y0 + y < im.getHeight()) {
                        // rojo: qué es; verde: cuánta luz da; azul: en qué renglón del dibujo va; transparencia: cuántos renglones tiene
                        im.setPixelRGBA(x0 + x, y0 + y, Math.min(255, ny) << 24 | Math.min(255, y) << 16 | nivel.getOrDefault(s, 0) << 8 | q);
                    }
                }
            }
        });
        DynamicTexture t = new DynamicTexture(im);
        AxelisCore.LOGGER.info("Shaders del Core: {} dibujos de bloques reconocidos ({} dan luz) de un atlas de {}x{} en {} ms", que.size(),
                que.values().stream().filter(q -> q == LUZ).count(), ancho, alto, (System.nanoTime() - t0) / 1_000_000);
        return t;
    }

    private static void juntar(BakedModel m, BlockState e, Direction d, RandomSource azar, Set<TextureAtlasSprite> dibujos) {
        azar.setSeed(42);
        for (BakedQuad q : m.getQuads(e, d, azar)) {
            if (q.getSprite() != null) {
                dibujos.add(q.getSprite());
            }
        }
    }

    private static void fluido(TextureAtlas atlas, Fluid f, int tipo, Map<TextureAtlasSprite, Integer> que, Map<TextureAtlasSprite, Integer> nivel) {
        IClientFluidTypeExtensions x = IClientFluidTypeExtensions.of(f);
        for (ResourceLocation r : new ResourceLocation[]{x.getStillTexture(), x.getFlowingTexture(), x.getOverlayTexture()}) {
            if (r != null) {
                que.put(atlas.getSprite(r), tipo);
                nivel.put(atlas.getSprite(r), tipo == LAVA ? 15 : 0);
            }
        }
    }
    //#endif
}
