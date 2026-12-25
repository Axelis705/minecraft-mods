package com.axeliscore.shaders.client;

//#if MC >= 26.3
//$$ import com.axeliscore.AxelisCore;
//$$ import com.mojang.blaze3d.platform.NativeImage;
//$$ import com.mojang.renderpearl.api.textures.GpuTextureView;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//$$ import net.minecraft.client.renderer.texture.DynamicTexture;
//$$ import net.minecraft.client.renderer.texture.TextureAtlas;
//$$ import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//$$ import net.minecraft.client.resources.model.geometry.BakedQuad;
//$$ import net.minecraft.core.Direction;
//$$ import net.minecraft.core.registries.BuiltInRegistries;
//$$ import net.minecraft.util.RandomSource;
//$$ import net.minecraft.world.level.block.Block;
//$$ import net.minecraft.world.level.block.DoublePlantBlock;
//$$ import net.minecraft.world.level.block.LeavesBlock;
//$$ import net.minecraft.world.level.block.VegetationBlock;
//$$ import net.minecraft.world.level.block.state.BlockState;
//$$ import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
//$$ import net.minecraft.world.level.material.Fluid;
//$$ import net.minecraft.world.level.material.Fluids;
//$$
//$$ import java.util.ArrayList;
//$$ import java.util.HashMap;
//$$ import java.util.HashSet;
//$$ import java.util.List;
//$$ import java.util.Map;
//$$ import java.util.Set;
//$$
//$$ /**
//$$  * Lo mismo que Mascara, para 26.x: dice qué es cada textura de bloque (hojas, planta, agua, algo que da luz). Aquí el mapa mide lo mismo que
//$$  * el dibujo grande de Minecraft, porque en 26.x las texturas llevan un margen y ya no caen en cuadros de 16.
//$$  */
//$$ final class Mascara26 {
//$$     private static DynamicTexture textura;
//$$     private static GpuTextureView de;
//$$
//$$     private Mascara26() {
//$$     }
//$$
//$$     static GpuTextureView vista() {
//$$         Minecraft mc = Minecraft.getInstance();
//$$         GpuTextureView atlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
//$$         if (textura == null || de != atlas) {       // al recargar los recursos el dibujo grande es otro
//$$             if (textura != null) {
//$$                 textura.close();
//$$             }
//$$             de = atlas;
//$$             textura = armar(mc, atlas.getWidth(0), atlas.getHeight(0));
//$$         }
//$$         return textura.getTextureView();
//$$     }
//$$
//$$     private static DynamicTexture armar(Minecraft mc, int ancho, int alto) {
//$$         long t0 = System.nanoTime();
//$$         var modelos = mc.getModelManager().getBlockStateModelSet();
//$$         Map<TextureAtlasSprite, Integer> que = new HashMap<>(), nivel = new HashMap<>();
//$$         Set<TextureAtlasSprite> apagadas = new HashSet<>();
//$$         Map<TextureAtlasSprite, Integer> pulidos = new HashMap<>();
//$$         RandomSource azar = RandomSource.create(42);
//$$         List<BlockStateModelPart> partes = new ArrayList<>();
//$$         for (Block b : BuiltInRegistries.BLOCK) {
//$$             BlockState base = b.defaultBlockState();
//$$             int brilla = Mascara.pulido(BuiltInRegistries.BLOCK.getKey(b).getPath());
//$$             boolean planta = b instanceof VegetationBlock && b != net.minecraft.world.level.block.Blocks.LILY_PAD, varios = planta;
//$$             for (BlockState e : b.getStateDefinition().getPossibleStates()) {
//$$                 varios |= e.getLightEmission() != base.getLightEmission() || e.getLightEmission() > 0;
//$$             }
//$$             for (BlockState e : b.getStateDefinition().getPossibleStates()) {
//$$                 if (!varios && e != base) {
//$$                     continue;
//$$                 }
//$$                 Set<TextureAtlasSprite> dibujos = new HashSet<>();
//$$                 try {
//$$                     partes.clear();
//$$                     azar.setSeed(42);
//$$                     modelos.get(e).collectParts(azar, partes);
//$$                     for (BlockStateModelPart p : partes) {
//$$                         juntar(p.getQuads(null), dibujos);
//$$                         for (Direction d : Direction.values()) {
//$$                             juntar(p.getQuads(d), dibujos);
//$$                         }
//$$                     }
//$$                 } catch (RuntimeException ex) {
//$$                     continue;               // un modelo de otro mod que solo sabe dibujarse dentro del mundo
//$$                 }
//$$                 int l = e.getLightEmission();
//$$                 for (TextureAtlasSprite s : dibujos) {
//$$                     if (l > 0) {
//$$                         nivel.merge(s, l, Math::max);
//$$                     } else {
//$$                         apagadas.add(s);
//$$                     }
//$$                     if (brilla > 0) {
//$$                         pulidos.merge(s, brilla, Math::max);
//$$                     }
//$$                     if (b instanceof LeavesBlock) {
//$$                         que.put(s, Mascara.HOJAS);
//$$                     } else if (planta) {
//$$                         boolean arriba = e.hasProperty(DoublePlantBlock.HALF) && e.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
//$$                         que.merge(s, arriba ? Mascara.PLANTA_ALTA : Mascara.PLANTA, Math::min);
//$$                     }
//$$                 }
//$$             }
//$$         }
//$$         // lo que da luz: solo los dibujos que nunca lleva un bloque apagado
//$$         nivel.forEach((s, l) -> {
//$$             if (!apagadas.contains(s) && l >= 4) {
//$$                 que.put(s, Mascara.LUZ);
//$$             }
//$$         });
//$$         fluido(mc, Fluids.WATER, Mascara.AGUA, que, nivel);
//$$         fluido(mc, Fluids.LAVA, Mascara.LAVA, que, nivel);
//$$         pulidos.forEach((s, p) -> {
//$$             if (que.putIfAbsent(s, Mascara.PULIDO) == null) {
//$$                 nivel.put(s, p);
//$$             }
//$$         });
//$$         NativeImage im = new NativeImage(ancho, alto, true);
//$$         // primero con un punto de margen (la orilla de una cara cae justo en el punto siguiente) y luego cada dibujo en su lugar
//$$         for (int margen = 1; margen >= 0; margen--) {
//$$             for (var par : que.entrySet()) {
//$$                 TextureAtlasSprite s = par.getKey();
//$$                 int x0 = Math.round(s.getU0() * ancho), y0 = Math.round(s.getV0() * alto), w = s.contents().width(), h = s.contents().height();
//$$                 for (int y = -margen; y < h + margen; y++) {
//$$                     // rojo: qué es; verde: cuánta luz da; azul: qué tan arriba queda en el dibujo
//$$                     int altura = Math.max(0, Math.min(255, Math.round(255F * (h - y) / h)));
//$$                     int color = 255 << 24 | altura << 16 | nivel.getOrDefault(s, 0) << 8 | par.getValue();
//$$                     for (int x = -margen; x < w + margen; x++) {
//$$                         if (x0 + x >= 0 && x0 + x < ancho && y0 + y >= 0 && y0 + y < alto) {
//$$                             im.setPixelABGR(x0 + x, y0 + y, color);
//$$                         }
//$$                     }
//$$                 }
//$$             }
//$$         }
//$$         DynamicTexture t = new DynamicTexture(() -> "Axelis: que es cada textura", im);
//$$         AxelisCore.LOGGER.info("Shaders del Core: {} dibujos de bloques reconocidos ({} dan luz) de un atlas de {}x{} en {} ms", que.size(),
//$$                 que.values().stream().filter(q -> q == Mascara.LUZ).count(), ancho, alto, (System.nanoTime() - t0) / 1_000_000);
//$$         return t;
//$$     }
//$$
//$$     private static void juntar(List<BakedQuad> caras, Set<TextureAtlasSprite> dibujos) {
//$$         for (BakedQuad q : caras) {
//$$             TextureAtlasSprite s = q.materialInfo().sprite();
//$$             if (s != null && s.atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS)) {
//$$                 dibujos.add(s);
//$$             }
//$$         }
//$$     }
//$$
//$$     private static void fluido(Minecraft mc, Fluid f, int tipo, Map<TextureAtlasSprite, Integer> que, Map<TextureAtlasSprite, Integer> nivel) {
//$$         var m = mc.getModelManager().getFluidStateModelSet().get(f.defaultFluidState());
//$$         for (var x : new net.minecraft.client.resources.model.sprite.Material.Baked[]{m.stillMaterial(), m.flowingMaterial(), m.overlayMaterial()}) {
//$$             if (x != null) {
//$$                 que.put(x.sprite(), tipo);
//$$                 nivel.put(x.sprite(), tipo == Mascara.LAVA ? 15 : 0);
//$$             }
//$$         }
//$$     }
//$$ }
//#endif
