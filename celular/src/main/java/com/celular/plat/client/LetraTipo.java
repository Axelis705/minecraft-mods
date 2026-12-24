package com.celular.plat.client;

//#if MC >= 26.1
//$$ import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//$$ import com.mojang.renderpearl.api.pipeline.CompareOp;
//$$ import com.mojang.renderpearl.api.pipeline.DepthStencilState;
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//$$ import net.minecraft.client.renderer.RenderPipelines;
//$$ import net.minecraft.client.renderer.rendertype.RenderSetup;
//$$ import net.minecraft.client.renderer.rendertype.RenderType;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//$$ import net.minecraft.resources.ResourceLocation;
//#else
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
//#endif
//#if MC >= 1.21.2 && MC < 26.1
//$$ import net.minecraft.util.TriState;
//#endif

/**
 * Los dos pinceles de las letras de las canciones (imagen con transparencia y luz propia, de los dos lados). A diferencia del pincel de
 * Minecraft, <b>escriben profundidad</b>: las nubes, la lluvia y el agua se dibujan después y, si no, se pintaban encima de las letras.
 * <ul>
 *   <li>normal: un cerro o una criatura que esté delante sí las tapa (las letras de los demás);</li>
 *   <li>encima: no las tapa nada del mundo, ni un árbol ni un animal (las mías; la mano y el menú sí quedan delante).</li>
 * </ul>
 */
//#if MC >= 26.1
//$$ final class LetraTipo {
//$$     private static final java.util.Map<ResourceLocation, RenderType> NORMAL = new java.util.HashMap<>(), ENCIMA = new java.util.HashMap<>();
//$$     private static RenderPipeline normal, encima;
//$$     private static boolean listo;
//$$
//$$     private LetraTipo() {
//$$     }
//$$
//$$     /** Una copia del pincel translúcido con luz propia, cambiando solo cómo usa la profundidad. */
//$$     private static RenderPipeline copia(String nombre, boolean arriba) {
//$$         RenderPipeline base = RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE;
//$$         RenderPipeline.Builder b = RenderPipeline.builder().withLocation(com.celular.plat.Ids.mod("pipeline/" + nombre)).withCull(false)
//$$                 .withPolygonMode(base.getPolygonMode()).withPrimitiveTopology(base.getPrimitiveTopology()).withPushConstantSize(base.pushConstantSize());
//$$         base.getShaders().forEach((tipo, id) -> {
//$$             if (tipo.name().equalsIgnoreCase("VERTEX")) {
//$$                 b.withVertexShader(id);
//$$             } else if (tipo.name().equalsIgnoreCase("FRAGMENT")) {
//$$                 b.withFragmentShader(id);
//$$             }
//$$         });
//$$         base.getShaderDefines().flags().forEach(b::withShaderDefine);
//$$         base.getShaderDefines().values().forEach((k, v) -> {
//$$             if (v.matches("-?[0-9]+")) {
//$$                 b.withShaderDefine(k, Integer.parseInt(v));
//$$             } else {
//$$                 b.withShaderDefine(k, Float.parseFloat(v));
//$$             }
//$$         });
//$$         base.getBindGroupLayouts().forEach(b::withBindGroupLayout);
//$$         java.util.List<ColorTargetState> cs = base.getColorTargetStates();
//$$         for (int i = 0; i < cs.size(); i++) {
//$$             if (cs.get(i) != null) {
//$$                 b.withColorTargetState(i, cs.get(i));
//$$             }
//$$         }
//$$         for (int i = 0; i < base.getVertexFormatBindings().size(); i++) {
//$$             b.withVertexBinding(i, base.getVertexFormatBinding(i));
//$$         }
//$$         DepthStencilState d = base.getDepthStencilState();
//$$         b.withDepthStencilState(new DepthStencilState(arriba ? CompareOp.ALWAYS_PASS : d != null ? d.depthTest() : DepthStencilState.DEFAULT.depthTest(), true));
//$$         return b.build();
//$$     }
//$$
//$$     static RenderType get(ResourceLocation tex, boolean arriba, boolean neon) {
//$$         if (!listo) {
//$$             listo = true;
//$$             try {
//$$                 normal = copia("letra", false);
//$$                 encima = copia("letra_encima", true);
//$$             } catch (Throwable e) {
//$$                 normal = encima = null;
//$$                 com.celular.Celular.LOGGER.warn("Letras: se usa el pincel de Minecraft", e);
//$$             }
//$$         }
//$$         if (normal == null || encima == null) {
//$$             return RenderTypes.entityTranslucentEmissive(tex);
//$$         }
//$$         return (arriba ? ENCIMA : NORMAL).computeIfAbsent(tex, t -> RenderType.create(arriba ? "celular_letra_encima" : "celular_letra",
//$$                 RenderSetup.builder(arriba ? encima : normal).withTexture("Sampler0", t).useLightmap().useOverlay().createRenderSetup()));
//$$     }
//$$
//$$     static void olvidar(ResourceLocation tex) {
//$$         NORMAL.remove(tex);
//$$         ENCIMA.remove(tex);
//$$     }
//$$ }
//#else
final class LetraTipo extends RenderType {
    private static final java.util.Map<ResourceLocation, RenderType> NORMAL = new java.util.HashMap<>(), ENCIMA = new java.util.HashMap<>(),
            NORMAL_SH = new java.util.HashMap<>(), ENCIMA_SH = new java.util.HashMap<>();

    private LetraTipo() {
        super("celular_letra_dummy", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true, () -> {
        }, () -> {
        });
    }

    private static boolean conShaders;
    /**
     * Todo lo que se dibuje queda a la distancia más corta posible: gana siempre, y lo que venga después queda detrás. Con shaders eso no
     * se puede (creerían que las letras son la mano, pegadas a la cara): se dibujan sin preguntar qué hay delante, pero a su distancia real.
     */
    private static final LayeringStateShard AL_FRENTE = new LayeringStateShard("celular_al_frente", () -> {
        conShaders = Shaders.enUso();
        if (conShaders) {
            com.mojang.blaze3d.systems.RenderSystem.depthFunc(GL11.GL_ALWAYS);
        } else {
            GL11.glDepthRange(0.0, 0.0);
        }
    }, () -> {
        if (conShaders) {
            com.mojang.blaze3d.systems.RenderSystem.depthFunc(GL11.GL_LEQUAL);
        } else {
            GL11.glDepthRange(0.0, 1.0);
        }
    });

    static RenderType get(ResourceLocation tex, boolean arriba, boolean neon) {
        // con shaders, lo que tiene luz propia brilla muchísimo: perfecto para el neón; lo demás va como algo normal muy bien alumbrado
        boolean sh = Shaders.enUso() && (!neon || Shaders.quema());
        return (sh ? arriba ? ENCIMA_SH : NORMAL_SH : arriba ? ENCIMA : NORMAL).computeIfAbsent(tex, t -> create((arriba ? "celular_letra_encima" : "celular_letra") + (sh ? "_sh" : ""),
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
                CompositeState.builder().setShaderState(sh ? RENDERTYPE_ENTITY_TRANSLUCENT_SHADER : RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setLightmapState(sh ? LIGHTMAP : NO_LIGHTMAP)
                        //#if MC >= 1.21.2
                        //$$ .setTextureState(new TextureStateShard(t, TriState.TRUE, false))
                        //#else
                        .setTextureState(new TextureStateShard(t, true, false))
                        //#endif
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_DEPTH_WRITE).setOverlayState(OVERLAY)
                        .setLayeringState(arriba ? AL_FRENTE : NO_LAYERING).createCompositeState(false)));
    }

    static void olvidar(ResourceLocation tex) {
        NORMAL.remove(tex);
        ENCIMA.remove(tex);
        NORMAL_SH.remove(tex);
        ENCIMA_SH.remove(tex);
    }
}
//#endif
