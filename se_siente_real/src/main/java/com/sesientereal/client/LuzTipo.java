package com.sesientereal.client;

//#if MC >= 26.1
//$$ import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//$$ import com.mojang.renderpearl.api.pipeline.DepthStencilState;
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//$$ import net.minecraft.client.renderer.RenderPipelines;
//$$ import net.minecraft.client.renderer.rendertype.RenderSetup;
//$$ import net.minecraft.client.renderer.rendertype.RenderType;
//$$ import net.minecraft.resources.ResourceLocation;
//#elif MC >= 1.21.2
//$$ import com.mojang.blaze3d.vertex.DefaultVertexFormat;
//$$ import com.mojang.blaze3d.vertex.VertexFormat;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import net.minecraft.util.TriState;
//#endif

/**
 * Pincel de luz que se suma y **no escribe profundidad** (como los "ojos" hasta 1.21.1). Desde 1.21.2 los ojos ya no suman y el brillo
 * del creeper cargado sí suma pero escribe profundidad: un cuadrito de luz tapaba lo que estaba detrás (el círculo de la linterna salía
 * como media luna, cuadros oscuros en las partículas). Hasta 1.21.1 no se usa (los ojos sirven).
 */
//#if MC >= 26.1
//$$ final class LuzTipo {
//$$     private static final java.util.Map<ResourceLocation, RenderType> CACHE = new java.util.HashMap<>();
//$$     private static RenderPipeline pipeline;
//$$
//$$     private LuzTipo() {
//$$     }
//$$
//$$     /** Una copia del de creeper cargado (mismos sombreadores, suma, sin tapar caras) que no escribe profundidad. */
//$$     private static RenderPipeline pipeline() {
//$$         if (pipeline == null) {
//$$             RenderPipeline base = RenderPipelines.ENERGY_SWIRL;
//$$             RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.ENERGY_SWIRL_SNIPPET).withLocation(com.sesientereal.plat.Ids.rl("se_siente_real", "pipeline/luz"))
//$$                     .withCull(false).withPolygonMode(base.getPolygonMode()).withPrimitiveTopology(base.getPrimitiveTopology())
//$$                     .withPushConstantSize(base.pushConstantSize());
//$$             java.util.List<ColorTargetState> cs = base.getColorTargetStates();
//$$             for (int i = 0; i < cs.size(); i++) {
//$$                 if (cs.get(i) != null) {
//$$                     b.withColorTargetState(i, cs.get(i));
//$$                 }
//$$             }
//$$             for (int i = 0; i < base.getVertexFormatBindings().size(); i++) {
//$$                 b.withVertexBinding(i, base.getVertexFormatBinding(i));
//$$             }
//$$             DepthStencilState d = base.getDepthStencilState();
//$$             b.withDepthStencilState(new DepthStencilState(d != null ? d.depthTest() : DepthStencilState.DEFAULT.depthTest(), false));
//$$             pipeline = b.build();
//$$         }
//$$         return pipeline;
//$$     }
//$$
//$$     static RenderType get(ResourceLocation tex) {
//$$         return CACHE.computeIfAbsent(tex, t -> RenderType.create("axelis_core_luz",
//$$                 RenderSetup.builder(pipeline()).withTexture("Sampler0", t).useLightmap().useOverlay().createRenderSetup()));
//$$     }
//$$ }
//#elif MC >= 1.21.2
//$$ final class LuzTipo extends RenderType {
//$$     private static final java.util.Map<ResourceLocation, RenderType> CACHE = new java.util.HashMap<>();
//$$
//$$     private LuzTipo() {
//$$         super("axelis_core_luz_dummy", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true, () -> {
//$$         }, () -> {
//$$         });
//$$     }
//$$
//$$     /** El sombreador de los ojos, sumando, solo color (sin profundidad) y sin tapar caras. */
//$$     static RenderType get(ResourceLocation tex) {
//$$         return CACHE.computeIfAbsent(tex, t -> create("axelis_core_luz", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
//$$                 CompositeState.builder().setShaderState(RENDERTYPE_EYES_SHADER).setTextureState(new TextureStateShard(t, TriState.FALSE, false))
//$$                         .setTransparencyState(ADDITIVE_TRANSPARENCY).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL)
//$$                         .createCompositeState(false)));
//$$     }
//$$ }
//#else
final class LuzTipo {
    private LuzTipo() {
    }
}
//#endif
