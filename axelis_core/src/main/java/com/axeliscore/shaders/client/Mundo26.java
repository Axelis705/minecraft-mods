package com.axeliscore.shaders.client;

//#if MC >= 26.3
//$$ import com.axeliscore.AxelisCore;
//$$ import com.axeliscore.plat.Ids;
//$$ import com.mojang.blaze3d.buffers.Std140Builder;
//$$ import com.mojang.blaze3d.pipeline.RenderTarget;
//$$ import com.mojang.blaze3d.pipeline.TextureTarget;
//$$ import com.mojang.blaze3d.platform.NativeImage;
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//$$ import com.mojang.renderpearl.api.GpuFormat;
//$$ import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//$$ import com.mojang.renderpearl.api.commands.RenderPass;
//$$ import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
//$$ import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
//$$ import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//$$ import com.mojang.renderpearl.api.pipeline.CompareOp;
//$$ import com.mojang.renderpearl.api.pipeline.DepthStencilState;
//$$ import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//$$ import com.mojang.renderpearl.api.pipeline.UniformType;
//$$ import com.mojang.renderpearl.api.pipeline.ShaderType;
//$$ import com.mojang.renderpearl.api.textures.FilterMode;
//$$ import com.mojang.renderpearl.api.textures.GpuTextureView;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.renderer.MappableRingBuffer;
//$$ import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
//$$ import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
//$$ import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
//$$ import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.client.renderer.texture.TextureAtlas;
//$$ import net.minecraft.core.BlockPos;
//$$ import net.minecraft.world.level.material.FogType;
//$$ import net.minecraft.world.phys.Vec3;
//$$ import org.joml.Matrix4f;
//$$ import org.joml.Vector3f;
//$$ import org.joml.Vector4f;
//$$
//$$ import java.util.ArrayList;
//$$ import java.util.HashMap;
//$$ import java.util.IdentityHashMap;
//$$ import java.util.List;
//$$ import java.util.Map;
//$$ import java.util.Optional;
//$$ import java.util.OptionalDouble;
//$$
//$$ /**
//$$  * El dibujo de los shaders propios en 26.3, donde Minecraft ya no deja tocar OpenGL y todo pasa por sus "pipelines" (sirve igual con Vulkan
//$$  * que con OpenGL). En cada cuadro:
//$$  * <ol>
//$$  * <li>antes del mundo: los números de la luz de este momento y el mapa de sombras (el terreno cercano y las criaturas, vistos desde el sol);</li>
//$$  * <li>el mundo lo dibuja Minecraft, pero cada programa suyo de terreno, criaturas, objetos o bloques se cambia por el de aquí ({@link #cambiar});</li>
//$$  * <li>antes del agua: una copia de lo que hay detrás;</li>
//$$  * <li>al terminar el mundo: rincones, luz en el aire, neblina, rayos y lo que va a resplandecer;</li>
//$$  * <li>después de la mano y antes de la interfaz: el resplandor y el color.</li>
//$$  * </ol>
//$$  * Si algo falla se queda en paz y solo siguen el resplandor y el color de {@link Pantalla26}.
//$$  */
//$$ public final class Mundo26 {
//$$     private static final int NADIE = 0, MAPA = 1, MUNDO = 2;
//$$     /** Lo que se está dibujando es el terreno del mapa que todavía no se usa: lleva su propia matriz. */
//$$     private static boolean enObra;
//$$     /** Qué se está dibujando ahora: solo entonces se cambian los programas de Minecraft. */
//$$     private static int modo = NADIE;
//$$     /** Falló en esta tarjeta de video o en esta versión del juego: quedan los efectos de pantalla. */
//$$     static boolean roto;
//$$     /** Este cuadro ya empezó con los shaders del mundo. */
//$$     private static boolean esteCuadro;
//$$     private static long ultimoCuadro;
//$$     private static boolean enAgua;
//$$     /** (Pruebas) */
//$$     public static int cuadros, pedazos, cambiados;
//$$
//$$     private static final Matrix4f proyeccion = new Matrix4f(), vista = new Matrix4f(), pantalla = new Matrix4f(), inversa = new Matrix4f();
//$$     private static final Matrix4f mapaMat = new Matrix4f(), mapaAhora = new Matrix4f();
//$$     private static Vec3 mapaDesde = Vec3.ZERO;
//$$     private static float mapaRadio = 88;
//$$     private static final Vector3f sol = new Vector3f(0, 1, 0);
//$$     private static final float[] colorSol = new float[3], colorCielo = new float[3], brilloSol = new float[3];
//$$     private static float fuerzaSol, deDia, alSol;
//$$     private static boolean conMapa, enFluido;
//$$     private static final long INICIO = System.nanoTime();
//$$
//$$     /** El mapa de sombras que se usa: {@link #fijo} o, si hay criaturas, {@link #conCriaturas}. */
//$$     private static TextureTarget mapa, copia;
//$$     /** Solo el terreno; el que se va dibujando de a poco para reemplazarlo; y una copia del primero con las criaturas de este momento. */
//$$     private static TextureTarget fijo, obra, conCriaturas;
//$$     private static MappableRingBuffer numeros, numerosMapa;
//$$     private static final int TAMANO = 64 * 5 + 16 * 18;
//$$     private static final Map<String, TextureTarget> LIENZOS = new HashMap<>();
//$$
//$$     private Mundo26() {
//$$     }
//$$
//$$     /** ¿Los shaders del mundo están saliendo? (Si no, Pantalla26 pide los efectos de pantalla.) */
//$$     static boolean vivo() {
//$$         return !roto && System.nanoTime() - ultimoCuadro < 1_000_000_000L;
//$$     }
//$$
//$$     static void apagar() {
//$$         esteCuadro = false;
//$$         modo = NADIE;
//$$         roto = false;
//$$         ultimoCuadro = 0;
//$$         soltar();
//$$     }
//$$
//$$     private static void soltar() {
//$$         soltarMapas();
//$$         if (copia != null) {
//$$             copia.destroyBuffers();
//$$             copia = null;
//$$         }
//$$         LIENZOS.values().forEach(RenderTarget::destroyBuffers);
//$$         LIENZOS.clear();
//$$     }
//$$
//$$     private static void fallo(String que, Throwable e) {
//$$         roto = true;
//$$         esteCuadro = false;
//$$         modo = NADIE;
//$$         AxelisCore.LOGGER.warn("Shaders del Core: falló {} en 26.x; quedan el resplandor y el color", que, e);
//$$         try {
//$$             soltar();
//$$         } catch (RuntimeException ex) {
//$$             AxelisCore.LOGGER.debug("Shaders del Core: no se pudo soltar la memoria", ex);
//$$         }
//$$     }
//$$
//$$     // ---------------------------------------------------------------- los programas
//$$
//$$     /** Lo que leen los nuestros además de lo de Minecraft. */
//$$     private static final BindGroupLayout DEL_MUNDO = grupo("AxLuz", "MapaSombra", "Mascara", "Escena", "Fondo", "Ruido");
//$$     private static final BindGroupLayout SOLO_LUZ = grupo("AxLuz");
//$$     private static final BindGroupLayout DE_PANTALLA = grupo("AxLuz", "MapaSombra", "Entrada", "Fondo", "Oclusion", "Rayos", "Volumen", "Brillo", "Grande", "Ruido", "Nubarron");
//$$     private static final Map<RenderPipeline, RenderPipeline> EN_MUNDO = new IdentityHashMap<>(), EN_MAPA = new IdentityHashMap<>();
//$$     private static final Map<String, RenderPipeline> PASOS = new HashMap<>();
//$$     private static RenderPipeline sinManchita;
//$$
//$$     private static BindGroupLayout grupo(String... nombres) {
//$$         BindGroupLayout.Builder b = BindGroupLayout.builder();
//$$         for (String n : nombres) {
//$$             b.withUniform(n, n.equals("AxLuz") ? UniformType.UNIFORM_BUFFER : UniformType.COMBINED_IMAGE_SAMPLER);
//$$         }
//$$         return b.build();
//$$     }
//$$
//$$     /** (Core) Minecraft va a usar un programa: si es de los que se ven con la luz del sol, usa el nuestro. */
//$$     public static RenderPipeline cambiar(RenderPipeline p) {
//$$         if (modo == NADIE) {
//$$             return p;
//$$         }
//$$         if (modo == MAPA) {
//$$             return EN_MAPA.computeIfAbsent(p, Mundo26::paraMapa);
//$$         }
//$$         String l = p.getLocation().getPath();
//$$         if (conMapa && fuerzaSol > 0.35F && l.equals("pipeline/entity_shadow")) {
//$$             // con sombras de verdad sobra la manchita redonda bajo las criaturas
//$$             if (sinManchita == null) {
//$$                 sinManchita = igual(p, "nada", "sin_manchita", "nada", "nada", false).build();
//$$             }
//$$             return sinManchita;
//$$         }
//$$         RenderPipeline n = EN_MUNDO.get(p);
//$$         if (n == null) {
//$$             n = paraMundo(p);
//$$             if (n != p) {
//$$                 boolean bien;
//$$                 try {
//$$                     bien = RenderSystem.getCompiledPipelineNullable(n) != null;
//$$                 } catch (RuntimeException e) {
//$$                     AxelisCore.LOGGER.warn("Shaders del Core: no se pudo preparar {}", n.getLocation(), e);
//$$                     bien = false;
//$$                 }
//$$                 if (bien) {
//$$                     cambiados++;
//$$                 } else {
//$$                     AxelisCore.LOGGER.warn("Shaders del Core: {} se queda con la luz de Minecraft", p.getLocation());
//$$                     n = p;
//$$                 }
//$$             }
//$$             EN_MUNDO.put(p, n);
//$$         }
//$$         return n;
//$$     }
//$$
//$$     private static boolean usa(RenderPipeline p, String shader) {
//$$         var f = p.getShaders().get(ShaderType.FRAGMENT);
//$$         var v = p.getShaders().get(ShaderType.VERTEX);
//$$         return f != null && v != null && f.getNamespace().equals("minecraft") && f.getPath().equals("core/" + shader) && v.getPath().equals("core/" + shader);
//$$     }
//$$
//$$     private static boolean con(RenderPipeline p, String... marcas) {
//$$         for (String m : marcas) {
//$$             if (p.getShaderDefines().flags().contains(m) || p.getShaderDefines().values().containsKey(m)) {
//$$                 return true;
//$$             }
//$$         }
//$$         return false;
//$$     }
//$$
//$$     private static boolean lee(RenderPipeline p, String que) {
//$$         return BindGroupLayout.flattenUniforms(p.getBindGroupLayouts()).stream().anyMatch(u -> u.name().equals(que));
//$$     }
//$$
//$$     private static RenderPipeline paraMundo(RenderPipeline p) {
//$$         if (con(p, "OIT", "OIT_ALPHA_ONLY", "OIT_ACCUMULATE", "EMISSIVE", "DISSOLVE", "GLINT_SPECIAL") || !lee(p, "Sampler2") || !lee(p, "Sampler0")) {
//$$             return p;
//$$         }
//$$         if (usa(p, "terrain")) {
//$$             ColorTargetState c = p.getColorTargetStates().isEmpty() ? null : p.getColorTargetStates().getFirst();
//$$             boolean agua = c != null && c.blendFunction().isPresent();
//$$             return igual(p, "mundo", agua ? "agua" : "terreno", "terreno", agua ? "agua" : "terreno", true).withBindGroupLayout(DEL_MUNDO).build();
//$$         }
//$$         if (usa(p, "entity") && (lee(p, "Sampler1") || con(p, "NO_OVERLAY"))) {
//$$             return igual(p, "mundo", "criatura", "criatura", "criatura", true).withBindGroupLayout(DEL_MUNDO).build();
//$$         }
//$$         if (usa(p, "item") && lee(p, "Sampler1")) {
//$$             return igual(p, "mundo", "objeto", "criatura", "criatura", true).withBindGroupLayout(DEL_MUNDO).withShaderDefine("OBJETO").build();
//$$         }
//$$         if (usa(p, "block")) {
//$$             return igual(p, "mundo", "bloque", "bloque", "bloque", true).withBindGroupLayout(DEL_MUNDO).build();
//$$         }
//$$         return p;
//$$     }
//$$
//$$     private static RenderPipeline paraMapa(RenderPipeline p) {
//$$         boolean terreno = usa(p, "terrain"), bloque = usa(p, "block");
//$$         boolean tapa = (terreno || bloque || usa(p, "entity") || usa(p, "item")) && lee(p, "Sampler0") && !con(p, "EMISSIVE", "OIT", "OIT_ALPHA_ONLY");
//$$         RenderPipeline.Builder b = igual(p, "mapa", tapa ? "sombra" : "nada", tapa ? "sombra" : "nada", tapa ? "sombra" : "nada", null);
//$$         if (tapa) {
//$$             b.withBindGroupLayout(SOLO_LUZ);
//$$             if (terreno) {
//$$                 b.withShaderDefine("TERRENO");
//$$             } else if (bloque) {
//$$                 b.withShaderDefine("BLOQUE");
//$$             }
//$$         }
//$$         return b.withCull(false).withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, 1.5F, 3F)).build();
//$$     }
//$$
//$$     /** Una copia de un programa de Minecraft con otros shaders. (color: true = se queda como estaba; false = igual; null = sin color) */
//$$     private static RenderPipeline.Builder igual(RenderPipeline p, String grupo, String nombre, String vsh, String fsh, Boolean color) {
//$$         RenderPipeline.Builder b = RenderPipeline.builder().withLocation(Ids.core("pipeline/" + grupo + "/" + nombre + "/" + p.getLocation().getPath().replace('/', '_')))
//$$                 .withVertexShader(Ids.core("m26/" + vsh)).withFragmentShader(Ids.core("m26/" + fsh)).withCull(p.isCull()).withPolygonMode(p.getPolygonMode())
//$$                 .withPrimitiveTopology(p.getPrimitiveTopology()).withPushConstantSize(p.pushConstantSize());
//$$         if (p.getDepthStencilState() != null) {
//$$             b.withDepthStencilState(p.getDepthStencilState());
//$$         }
//$$         for (BindGroupLayout g : p.getBindGroupLayouts()) {
//$$             b.withBindGroupLayout(g);
//$$         }
//$$         for (int i = 0; i < p.getVertexFormatBindings().size(); i++) {
//$$             if (p.getVertexFormatBindings().get(i) != null) {
//$$                 b.withVertexBinding(i, p.getVertexFormatBindings().get(i));
//$$             }
//$$         }
//$$         if (color != null) {
//$$             for (int i = 0; i < p.getColorTargetStates().size(); i++) {
//$$                 if (p.getColorTargetStates().get(i) == null) {
//$$                     b.withUnusedColorTargetState(i);
//$$                 } else {
//$$                     b.withColorTargetState(i, p.getColorTargetStates().get(i));
//$$                 }
//$$             }
//$$         }
//$$         p.getShaderDefines().flags().forEach(b::withShaderDefine);
//$$         p.getShaderDefines().values().forEach((k, v) -> {
//$$             try {
//$$                 b.withShaderDefine(k, Float.parseFloat(v));
//$$             } catch (NumberFormatException e) {
//$$                 b.withShaderDefine(k);
//$$             }
//$$         });
//$$         return b;
//$$     }
//$$
//$$     /** (Core) Un paso del dibujo pide los datos de siempre: van también los nuestros. */
//$$     public static void uniformes(RenderPass r) {
//$$         if (modo == NADIE || (enObra ? numerosMapa : numeros) == null) {
//$$             return;
//$$         }
//$$         r.setUniform("AxLuz", (enObra ? numerosMapa : numeros).currentBuffer());
//$$         if (modo == MUNDO) {
//$$             var cerca = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
//$$             GpuTextureView mascara = Mascara26.vista();
//$$             r.setUniform("Mascara", mascara, cerca);
//$$             r.setUniform("MapaSombra", conMapa ? mapa.getDepthTextureView() : mascara, cerca);
//$$             boolean c = copia != null;
//$$             r.setUniform("Escena", c ? copia.getColorTextureView() : mascara, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
//$$             r.setUniform("Fondo", c ? copia.getDepthTextureView() : mascara, cerca);
//$$             r.setUniform("Ruido", ruido(), RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
//$$         }
//$$     }
//$$
//$$     // ---------------------------------------------------------------- cada cuadro
//$$
//$$     /** (Core) La proyección con la que se va a dibujar el mundo (trae el vaivén al caminar). */
//$$     public static void proyeccion(Matrix4f m) {
//$$         if (modo == NADIE) {
//$$             proyeccion.set(m);
//$$         }
//$$     }
//$$
//$$     /** (Core) Con los shaders puestos, lo transparente se dibuja en orden, no mezclado: el agua necesita ver lo que tiene detrás. */
//$$     public static boolean transparenciaSimple() {
//$$         return !roto && ShadersCore.activos();
//$$     }
//$$
//$$     /** (Core) Todo está listo para dibujar el mundo de este cuadro. */
//$$     public static void empezar(FeatureRenderDispatcher.PreparedFrame criaturas, ChunkSectionsToRender terreno) {
//$$         esteCuadro = false;
//$$         modo = NADIE;
//$$         Minecraft mc = Minecraft.getInstance();
//$$         if (roto || !ShadersCore.activos() || mc.level == null) {
//$$             return;
//$$         }
//$$         try {
//$$             var estado = mc.gameRenderer.gameRenderState().levelRenderState;
//$$             CameraRenderState cam = estado.cameraRenderState;
//$$             vista.set(cam.viewRotationMatrix);
//$$             pantalla.set(proyeccion).mul(vista);
//$$             inversa.set(pantalla).invert();
//$$             enFluido = cam.fogType != FogType.NONE;
//$$             lugarDeAhora(mc, cam);
//$$             luzDeAhora(mc);
//$$             if (aire > 0.5F && lugar == NORMAL) {
//$$                 // en ultra las nubes las hace el Core (Minecraft vuelve a leer esta opción en cada cuadro)
//$$                 var o = mc.gameRenderer.gameRenderState().optionsRenderState;
//$$                 conNubes = o.cloudStatus != net.minecraft.client.CloudStatus.OFF;
//$$                 o.cloudStatus = net.minecraft.client.CloudStatus.OFF;
//$$             }
//$$             RenderTarget p = mc.gameRenderer.mainRenderTarget();
//$$             if (ShadersCore.calidad() > ShadersCore.PATATA) {
//$$                 if (copia == null || copia.width != p.width || copia.height != p.height) {
//$$                     if (copia != null) {
//$$                         copia.destroyBuffers();
//$$                     }
//$$                     copia = new TextureTarget("Axelis: detras del agua", p.width, p.height, p.getColorTexture().getFormat(), p.getDepthTexture().getFormat());
//$$                     if (p.isStencilEnabled()) {
//$$                         copia.enableStencil();
//$$                     }
//$$                 }
//$$             }
//$$             boolean dibujar = false;
//$$             ruido();                        // se arma aquí: con un paso abierto Minecraft no deja
//$$             Mascara26.vista();
//$$             ShadersCore.sonda(pedazos);
//$$             ShadersCore.reloj(null);
//$$             conMapa = false;
//$$             if (fuerzaSol > 0.01F && ShadersCore.calidad() > ShadersCore.PATATA) {
//$$                 dibujar = mapaDeSombras(mc, cam.pos, terreno) || ShadersCore.tocaMapa();
//$$                 if (dibujar && fijo != null) {
//$$                     dibujar = !criaturas.isEmpty();
//$$                     mapa = dibujar ? conCriaturas() : fijo;
//$$                 }
//$$                 conMapa = mapa != null;
//$$                 dibujar &= conMapa;
//$$             }
//$$             mapaAhora.set(mapaMat).translate((float) (cam.pos.x - mapaDesde.x), (float) (cam.pos.y - mapaDesde.y), (float) (cam.pos.z - mapaDesde.z));
//$$             escribirNumeros(mc, cam);
//$$             if (dibujar) {
//$$                 sombrasDeCriaturas(criaturas);
//$$             }
//$$             ShadersCore.reloj("mapa");
//$$             modo = MUNDO;
//$$             esteCuadro = true;
//$$         } catch (Throwable e) {
//$$             fallo("empezar", e);
//$$         }
//$$     }
//$$
//$$     /** De qué color y qué tan fuerte es la luz del sol (o de la luna) a esta hora, con este clima. (La misma cuenta que Sombreado.) */
//$$     private static void luzDeAhora(Minecraft mc) {
//$$         var cielo = mc.gameRenderer.gameRenderState().levelRenderState.skyRenderState;
//$$         boolean conSol = cielo.skybox == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD;
//$$         float a = conSol ? cielo.sunAngle : 0;
//$$         sol.set(-(float) Math.sin(a), (float) Math.cos(a), 0);
//$$         solReal.set(sol);
//$$         boolean dia = sol.y > 0;
//$$         deDia = conSol ? suave(-0.08F, 0.25F, sol.y) : 0.7F;
//$$         if (!dia) {
//$$             sol.negate();
//$$         }
//$$         float altura = sol.y;
//$$         alSol = dia ? suave(-0.02F, 0.08F, altura) : 0;
//$$         sol.z = 0.28F;
//$$         sol.normalize();
//$$         float lluvia = mc.level.getRainLevel(1);
//$$         fuerzaSol = conSol ? suave(0.03F, 0.16F, altura) * (1 - lluvia * 0.85F) : 0;
//$$         float bajo = dia ? 1 - suave(0.05F, 0.5F, altura) : 0;
//$$         for (int i = 0; i < 3; i++) {
//$$             float naranja = i == 0 ? 0.92F : i == 1 ? 0.50F : 0.22F;
//$$             float luna = Tono.LUNA[i];
//$$             float s = dia ? Tono.SOL[i] + (naranja - Tono.SOL[i]) * bajo * 0.85F : luna;
//$$             colorSol[i] = s;
//$$             float pleno = Tono.CIELO[i] / Math.max(Tono.CIELO[0], Math.max(Tono.CIELO[1], Tono.CIELO[2])) * 0.94F;
//$$             float sombra = dia ? Tono.CIELO[i] * (1 + 0.30F * bajo) : 0.86F + (i == 2 ? 0.16F : 0);
//$$             colorCielo[i] = conSol ? pleno + (sombra - pleno) * fuerzaSol : 1;
//$$             brilloSol[i] = (dia ? Math.min(1.2F, s * 1.25F) : luna * 0.25F) * fuerzaSol;
//$$         }
//$$         if (lugar == END) {
//$$             // en el End alumbra la estrella tapada: siempre está en el mismo lugar
//$$             sol.set(Tono.ESTRELLA[0], Tono.ESTRELLA[1], Tono.ESTRELLA[2]).normalize();
//$$         }
//$$         if (lugar == END && ShadersCore.calidad() == ShadersCore.ULTRA) {
//$$             fuerzaSol = 1;
//$$             alSol = 0.55F;
//$$             deDia = 0.45F;
//$$             for (int i = 0; i < 3; i++) {
//$$                 colorSol[i] = Tono.LUZ_END[i];
//$$                 colorCielo[i] = Tono.CIELO_END[i];
//$$                 brilloSol[i] = Tono.LUZ_END[i] * 0.55F;
//$$             }
//$$         }
//$$     }
//$$
//$$     private static final int NORMAL = 0, NETHER = 1, END = 2, OTRO = 3;
//$$     private static int lugar;
//$$     /** Hacia dónde está el sol de verdad, también de noche (sol es el que alumbra: de noche, la luna). */
//$$     private static final Vector3f solReal = new Vector3f(0, 1, 0);
//$$     /** 1 = el aire lo pinta el Core; 0 = lo de Minecraft (bajo el agua, con ceguera, en dimensiones de otros mods). */
//$$     private static float aire;
//$$     /** El cielo de este cuadro lo dibuja el Core: siempre en ultra; en media, solo el del End. */
//$$     private static boolean cieloPropio;
//$$     /** Cuánto cielo ve la cámara, como el ojo que se acostumbra: 0 en una cueva, 1 afuera. */
//$$     private static float ojo = 1;
//$$     private static long ojoAntes;
//$$     private static boolean conNubes = true;
//$$     private static net.minecraft.client.renderer.texture.DynamicTexture ruido;
//$$     /** El cuadro anterior, para los reflejos: cómo miraba la cámara y desde dónde. */
//$$     private static final Matrix4f pasada = new Matrix4f(), pasadaAhora = new Matrix4f(), pasadaInversa = new Matrix4f();
//$$     private static Vec3 pasadaDesde = Vec3.ZERO;
//$$
//$$     private static void lugarDeAhora(Minecraft mc, CameraRenderState cam) {
//$$         var caja = mc.gameRenderer.gameRenderState().levelRenderState.skyRenderState.skybox;
//$$         lugar = caja == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD ? NORMAL
//$$                 : caja == net.minecraft.world.level.dimension.DimensionType.Skybox.END ? END
//$$                 : mc.level.dimension() == net.minecraft.world.level.Level.NETHER ? NETHER : OTRO;
//$$         boolean tapado = enFluido || mc.player != null && (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
//$$                 || mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS));
//$$         aire = ShadersCore.calidad() == ShadersCore.ULTRA && !tapado && lugar != OTRO ? 1 : 0;
//$$         cieloPropio = aire > 0.5F || lugar == END && !tapado && ShadersCore.calidad() == ShadersCore.MEDIA;
//$$         long ahora = System.nanoTime();
//$$         float paso = Math.min(1, (ahora - ojoAntes) / 1e9F * 1.4F);
//$$         ojoAntes = ahora;
//$$         float ve = lugar == NORMAL || lugar == OTRO ? mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, BlockPos.containing(cam.pos)) / 15F : 1;
//$$         ojo += (ve - ojo) * paso;
//$$     }
//$$
//$$     /** La textura con la que se hacen las nubes, la nebulosa, el humo y la lava (ver ax_cielo.glsl). */
//$$     private static GpuTextureView ruido() {
//$$         if (ruido == null) {
//$$             int[] n = Tono.ruido();
//$$             NativeImage im = new NativeImage(256, 256, false);
//$$             for (int i = 0; i < n.length; i++) {
//$$                 im.setPixelABGR(i & 255, i >> 8, n[i]);
//$$             }
//$$             ruido = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "Axelis: ruido", im);
//$$         }
//$$         return ruido.getTextureView();
//$$     }
//$$
//$$     private static float suave(float a, float b, float x) {
//$$         float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
//$$         return t * t * (3 - 2 * t);
//$$     }
//$$
//$$     private static void escribirNumeros(Minecraft mc, CameraRenderState cam) {
//$$         if (numeros == null) {
//$$             numeros = new MappableRingBuffer(() -> "Axelis: numeros de los shaders", 130, TAMANO);
//$$         }
//$$         numeros.rotate();
//$$         int q = ShadersCore.calidad();
//$$         boolean ultra = q == ShadersCore.ULTRA, volumen = ultra && conMapa && !enFluido;
//$$         float k = enFluido ? 0 : 1, lluvia = mc.level.getRainLevel(1);
//$$         float tiempo = (System.nanoTime() - INICIO) / 1e9F % 3600;
//$$         float cx = (float) (cam.pos.x - Math.floor(cam.pos.x / 512) * 512), cy = (float) (cam.pos.y - Math.floor(cam.pos.y / 512) * 512),
//$$                 cz = (float) (cam.pos.z - Math.floor(cam.pos.z / 512) * 512);
//$$         var c = mc.gameRenderer.gameRenderState().levelRenderState.skyRenderState.skyColor;
//$$         Vector4f niebla = cam.fogData.color;
//$$         Vector4f d = pantalla.transform(new Vector4f(sol.x, sol.y, lugar == END ? sol.z : 0, 0));
//$$         if (aire > 0.5F && lugar == NORMAL) {
//$$             float[] h = Tono.horizonte(solReal.y, lluvia);
//$$             niebla = new Vector4f(h[0], h[1], h[2], niebla.w);
//$$         }
//$$         // los reflejos del piso buscan en el cuadro anterior: de este mundo al que se veía entonces
//$$         pasadaAhora.set(pasada).translate((float) (cam.pos.x - pasadaDesde.x), (float) (cam.pos.y - pasadaDesde.y), (float) (cam.pos.z - pasadaDesde.z));
//$$         pasadaInversa.set(pasadaAhora).invert();
//$$         pasada.set(pantalla);
//$$         pasadaDesde = cam.pos;
//$$         float[] f = Tono.ultra(lugar, deDia, ojo), tinte = c == null ? new float[]{1, 1, 1} : Tono.tinte(c.x(), c.y(), c.z());
//$$         float x = d.w > 0.001F ? d.x / d.w * 0.5F + 0.5F : 0, y = d.w > 0.001F ? d.y / d.w * 0.5F + 0.5F : 0;
//$$         float ve = d.w > 0.001F && !enFluido ? suave(0, 0.35F, d.w / (float) Math.sqrt(sol.x * sol.x + sol.y * sol.y)) * fuerzaSol * alSol : 0;
//$$         boolean cielo = mc.level.dimensionType().hasSkyLight();
//$$         try (GpuBufferSlice.MappedView v = numeros.currentBuffer().map(false, true)) {
//$$             Std140Builder b = Std140Builder.intoBuffer(v.data());
//$$             b.putMat4f(mapaAhora).putMat4f(inversa).putMat4f(pantalla);
//$$             b.putVec4(sol.x, sol.y, sol.z, conMapa || q == ShadersCore.PATATA ? fuerzaSol : 0);
//$$             b.putVec4(colorSol[0], colorSol[1], colorSol[2], q);
//$$             b.putVec4(colorCielo[0], colorCielo[1], colorCielo[2], 0.5F / mapaRadio);
//$$             b.putVec4(Tono.BLOQUE[0], Tono.BLOQUE[1], Tono.BLOQUE[2], conMapa ? 1F / mapa.width : 0.001F);
//$$             b.putVec4(cx, cy, cz, tiempo);
//$$             b.putVec4(c == null ? niebla.x : c.x(), c == null ? niebla.y : c.y(), c == null ? niebla.z : c.z(), lluvia);
//$$             float ks = ultra ? 1 : k;
//$$             b.putVec4(brilloSol[0] * ks, brilloSol[1] * ks, brilloSol[2] * ks, volumen ? 0.85F * fuerzaSol : 0);
//$$             b.putVec4(x, y, ve, ultra ? k * Tono.RAYOS * 0.42F : Tono.RAYOS * 0.55F);
//$$             b.putVec4(niebla.x, niebla.y, niebla.z, k * Tono.NEBLINA * (ultra ? 0.8F : cielo ? 0.55F : 0.25F));
//$$             b.putVec4(enFluido ? 0F : ultra ? 0.62F : 0.65F, Math.max(64F, mc.gameRenderer.gameRenderState().optionsRenderState.renderDistance * 16F),
//$$                     k * deDia * (1 - lluvia), !cielo ? 0F : ultra ? 1.35F : 1F);
//$$             b.putVec4(cam.fogType == FogType.WATER ? 1 : 0, 1, 0.72F + 0.20F * deDia, ultra ? f[1] : Tono.EXPOSICION * (cielo ? 1F : Tono.SIN_CIELO));
//$$             if (ultra) {
//$$                 b.putVec4(f[0], f[2], f[3], f[4]);
//$$             } else {
//$$                 b.putVec4(Tono.RESPLANDOR[q] * (0.85F + Tono.DE_NOCHE[q] * (1 - deDia)), Tono.SATURACION[q], cielo ? Tono.CONTRASTE[q] : 1, Tono.VINETA[q] * (cielo ? 1 : 0.5F));
//$$             }
//$$             b.putVec4(Tono.SOMBRAS[0], Tono.SOMBRAS[1], Tono.SOMBRAS[2], 0);
//$$             b.putVec4(Tono.LUCES[0], Tono.LUCES[1], Tono.LUCES[2], 0);
//$$             b.putMat4f(pasadaAhora).putMat4f(pasadaInversa);
//$$             b.putVec4(solReal.x, solReal.y, solReal.z, lugar);
//$$             b.putVec4((float) (cam.pos.x - Math.floor(cam.pos.x / 65536) * 65536), (float) cam.pos.y, (float) (cam.pos.z - Math.floor(cam.pos.z / 65536) * 65536),
//$$                     conNubes && lugar == NORMAL ? 1 : 0);
//$$             b.putVec4(tinte[0], tinte[1], tinte[2], aire);
//$$             b.putVec4(mc.gameRenderer.gameRenderState().levelRenderState.skyRenderState.moonPhase.index() / 8F, ojo, Ajuste.pasos(), 0);
//$$         }
//$$     }
//$$
//$$     // ---------------------------------------------------------------- el mapa de sombras
//$$
//$$     /** Cómo se ve el mundo desde el sol en un mapa: qué tanto abarca, alrededor de qué punto y qué pedazos lleva. */
//$$     private static final class Desde {
//$$         final Matrix4f todo = new Matrix4f();
//$$         final Vector3f sol = new Vector3f();
//$$         Vec3 ancla = Vec3.ZERO;
//$$         float radio = 88;
//$$         SectionRenderDispatcher.RenderSection[] pedazos = {};
//$$         Object[] hechos = {};
//$$     }
//$$
//$$     private static Desde listo = new Desde(), haciendo = new Desde();
//$$     /** Por cuál pedazo va el que se está dibujando (-1 = no hay ninguno empezado). */
//$$     private static int va = -1;
//$$     private static long empezo, cuadroAntes;
//$$     private static float cuadroMs = 16;
//$$     private static Object deQuien;
//$$
//$$     private static void soltarMapas() {
//$$         for (TextureTarget t : new TextureTarget[]{fijo, obra, conCriaturas}) {
//$$             if (t != null) {
//$$                 t.destroyBuffers();
//$$             }
//$$         }
//$$         fijo = obra = conCriaturas = mapa = null;
//$$         copiaDe = -1;
//$$         va = -1;
//$$         listo = new Desde();
//$$         haciendo = new Desde();
//$$         deQuien = null;
//$$     }
//$$
//$$     private static TextureTarget nuevoMapa(int lado) {
//$$         return new TextureTarget("Axelis: mapa de sombras", lado, lado, null, GpuFormat.D32_FLOAT);
//$$     }
//$$
//$$     private static TextureTarget conCriaturas() {
//$$         if (conCriaturas == null) {
//$$             conCriaturas = nuevoMapa(fijo.width);
//$$         }
//$$         return conCriaturas;
//$$     }
//$$
//$$     /**
//$$      * El terreno casi nunca cambia y es lo que más pesa: se dibuja por partes, un pedacito en cada cuadro, en un mapa aparte que al terminar
//$$      * reemplaza al anterior. Las criaturas sí se mueven: van encima de una copia, seguido. true = hay un mapa nuevo.
//$$      */
//$$     private static boolean mapaDeSombras(Minecraft mc, Vec3 cam, ChunkSectionsToRender terreno) {
//$$         var area = mc.levelRenderer.viewArea();
//$$         if (area == null) {
//$$             return false;
//$$         }
//$$         long n = System.nanoTime();
//$$         cuadroMs += (Math.min(100F, (n - cuadroAntes) / 1e6F) - cuadroMs) * 0.1F;
//$$         cuadroAntes = n;
//$$         boolean ultra = ShadersCore.calidad() == ShadersCore.ULTRA;
//$$         int lado = Math.min(Ajuste.lado(ultra), RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize());
//$$         float radio = Ajuste.radio(ultra);
//$$         if (area != deQuien || fijo != null && fijo.width != lado) {
//$$             soltarMapas();
//$$             deQuien = area;
//$$         }
//$$         Vec3 ancla = Tono.ancla(cam);
//$$         boolean nuevo = false;
//$$         if (fijo == null || listo.ancla.distanceToSqr(ancla) > 30 * 30 || listo.radio != radio || listo.sol.dot(sol) < 0.9996F) {
//$$             // recién empieza, se teletransportó o cambió la hora de golpe: completo de una vez
//$$             empezarMapa(mc, cam, ancla, radio, lado, n);
//$$             seguirMapa(mc, cam, Integer.MAX_VALUE, terreno);
//$$             nuevo = true;
//$$         } else {
//$$             if (va < 0 && (n - empezo > 150_000_000L || !listo.ancla.equals(ancla) || n - empezo > Ajuste.cadaTerreno() && cambio())) {
//$$                 empezarMapa(mc, cam, ancla, radio, lado, n);
//$$             }
//$$             if (va >= 0) {
//$$                 // en unas 80 milésimas de segundo: a más cuadros por segundo, menos trabajo en cada uno
//$$                 int partes = Math.max(2, Math.min(8, Math.round(80 / Math.max(1, cuadroMs))));
//$$                 nuevo = seguirMapa(mc, cam, haciendo.pedazos.length / partes + 1, terreno);
//$$             }
//$$         }
//$$         if (nuevo) {
//$$             mapaMat.set(listo.todo);
//$$             mapaDesde = listo.ancla;
//$$             mapaRadio = listo.radio;
//$$             pedazos = listo.pedazos.length;
//$$         }
//$$         return nuevo;
//$$     }
//$$
//$$     /** ¿Cambió algo del terreno que ya está en el mapa (se puso o se quitó un bloque, o llegó un pedazo nuevo)? */
//$$     private static boolean cambio() {
//$$         for (int i = 0; i < listo.pedazos.length; i++) {
//$$             if (listo.pedazos[i].getSectionMesh() != listo.hechos[i]) {
//$$                 return true;
//$$             }
//$$         }
//$$         return false;
//$$     }
//$$
//$$     private static void empezarMapa(Minecraft mc, Vec3 cam, Vec3 ancla, float radio, int lado, long n) {
//$$         empezo = n;
//$$         va = 0;
//$$         Desde h = haciendo;
//$$         h.ancla = ancla;
//$$         h.radio = radio;
//$$         h.sol.set(sol);
//$$         Matrix4f mirada = new Matrix4f().lookAt(new Vector3f(sol).mul(160), new Vector3f(), new Vector3f(0, 0, 1));
//$$         h.todo.identity().setOrtho(-radio, radio, -radio, radio, 0.5F, 320, true).mul(mirada);
//$$         if (obra == null) {
//$$             obra = nuevoMapa(lado);
//$$         }
//$$         // los pedazos del mundo que caen dentro del mapa, aunque la cámara no los vea
//$$         var area = mc.levelRenderer.viewArea();
//$$         List<SectionRenderDispatcher.RenderSection> cerca = new ArrayList<>();
//$$         Vector4f q = new Vector4f();
//$$         int r = Math.min(area.getViewDistance(), (int) (radio / 16) + 1);
//$$         int bx = (int) Math.floor(cam.x) >> 4, by = (int) Math.floor(cam.y) >> 4, bz = (int) Math.floor(cam.z) >> 4;
//$$         float borde = 1 + 14F / radio;
//$$         BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
//$$         for (int sy = Math.max(area.minSectionY(), by - r); sy <= Math.min(area.maxSectionY(), by + r); sy++) {
//$$             for (int sx = bx - r; sx <= bx + r; sx++) {
//$$                 for (int sz = bz - r; sz <= bz + r; sz++) {
//$$                     h.todo.transform(q.set((float) (sx * 16 + 8 - ancla.x), (float) (sy * 16 + 8 - ancla.y), (float) (sz * 16 + 8 - ancla.z), 1));
//$$                     if (q.x * q.x + q.y * q.y > borde * borde || q.z < -0.05F || q.z > 1.05F || Enterrado.esta(mc.level, sx, sy, sz)) {
//$$                         continue;
//$$                     }
//$$                     var s = area.getRenderSectionAt(m.set(sx * 16, sy * 16, sz * 16));
//$$                     if (s != null) {
//$$                         cerca.add(s);
//$$                     }
//$$                 }
//$$             }
//$$         }
//$$         h.pedazos = cerca.toArray(new SectionRenderDispatcher.RenderSection[0]);
//$$         h.hechos = new Object[h.pedazos.length];
//$$     }
//$$
//$$     /** Dibuja otros tantos pedazos del mapa empezado. true = ya quedó completo (y pasa a ser el que se usa). */
//$$     private static boolean seguirMapa(Minecraft mc, Vec3 cam, int cuantos, ChunkSectionsToRender terreno) {
//$$         Desde h = haciendo;
//$$         boolean primero = va == 0;
//$$         int hasta = cuantos > h.pedazos.length - va ? h.pedazos.length : va + cuantos;
//$$         List<SectionRenderDispatcher.RenderSection> ahora = new ArrayList<>();
//$$         for (; va < hasta; va++) {
//$$             h.hechos[va] = h.pedazos[va].getSectionMesh();
//$$             ahora.add(h.pedazos[va]);
//$$         }
//$$         // Minecraft arma las órdenes de dibujo de "lo que se ve": por un momento, lo que se ve es lo que hay cerca
//$$         var lr = mc.levelRenderer;
//$$         var visibles = lr.visibleSections();
//$$         var antes = new ArrayList<>(visibles);
//$$         ChunkSectionsToRender todo;
//$$         try {
//$$             visibles.clear();
//$$             visibles.addAll(ahora);
//$$             todo = terreno instanceof ChunkSectionsToRender.DrawIndirect ? lr.prepareChunkRendersIndirect(vista, false) : lr.prepareChunkRenders(vista, false);
//$$         } finally {
//$$             visibles.clear();
//$$             visibles.addAll(antes);
//$$         }
//$$         if (numerosMapa == null) {
//$$             numerosMapa = new MappableRingBuffer(() -> "Axelis: numeros del mapa de sombras", 130, TAMANO);
//$$         }
//$$         numerosMapa.rotate();
//$$         try (GpuBufferSlice.MappedView v = numerosMapa.currentBuffer().map(false, true)) {
//$$             Std140Builder.intoBuffer(v.data()).putMat4f(new Matrix4f(h.todo).translate((float) (cam.x - h.ancla.x), (float) (cam.y - h.ancla.y), (float) (cam.z - h.ancla.z)));
//$$         }
//$$         RenderSystem.resizeAllAutoStorageIndexBuffers();
//$$         modo = MAPA;
//$$         enObra = true;
//$$         RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(RenderPassDescriptor.builder(() -> "Axelis: mapa de sombras")
//$$                 .withDepthAttachment(obra.getDepthTextureView(), primero ? OptionalDouble.of(1.0) : OptionalDouble.empty()).build());
//$$         try {
//$$             RenderSystem.bindDefaultUniforms(r);
//$$             todo.renderGroup(ChunkSectionLayerGroup.OPAQUE, r, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST),
//$$                     mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(), false);
//$$         } finally {
//$$             modo = NADIE;
//$$             enObra = false;
//$$             cerrar(r);
//$$         }
//$$         if (va < h.pedazos.length) {
//$$             return false;
//$$         }
//$$         va = -1;
//$$         haciendo = listo;
//$$         listo = h;
//$$         TextureTarget t = fijo;
//$$         fijo = obra;
//$$         obra = t;
//$$         mapaNumero++;
//$$         return true;
//$$     }
//$$
//$$     private static final Manchas MANCHAS = new Manchas();
//$$     /** Qué número de mapa del terreno va, y de cuál es la copia con criaturas. */
//$$     private static int mapaNumero, copiaDe = -1;
//$$
//$$     /** Deja la copia igual que el terreno: completa si hay un mapa nuevo; si no, solo donde había criaturas. */
//$$     private static void limpiarCriaturas() {
//$$         int lado = fijo.width;
//$$         List<int[]> cajas = copiaDe == mapaNumero ? MANCHAS.cajas(lado) : null;
//$$         if (cajas == null) {
//$$             conCriaturas.copyDepthFrom(fijo);
//$$         } else if (!cajas.isEmpty()) {
//$$             var e = RenderSystem.getDevice().createCommandEncoder();
//$$             for (int[] r : cajas) {
//$$                 // (también de cabeza: con Vulkan el mapa puede quedar guardado al revés)
//$$                 for (int y : new int[]{r[1], lado - r[3]}) {
//$$                     e.copyTextureToTexture(fijo.getDepthTexture(), conCriaturas.getDepthTexture(), 0, r[0], y, r[0], y, r[2] - r[0], r[3] - r[1]);
//$$                 }
//$$             }
//$$         }
//$$         copiaDe = mapaNumero;
//$$         MANCHAS.olvidar();
//$$         Minecraft mc = Minecraft.getInstance();
//$$         for (var e : mc.level.entitiesForRendering()) {
//$$             if (e.position().distanceToSqr(listo.ancla) < 130 * 130) {
//$$                 MANCHAS.agregar(listo.todo, listo.ancla, e, lado);
//$$             }
//$$         }
//$$     }
//$$
//$$     /** Las criaturas que se ven, encima de una copia del terreno. */
//$$     private static void sombrasDeCriaturas(FeatureRenderDispatcher.PreparedFrame criaturas) {
//$$         limpiarCriaturas();
//$$         RenderSystem.resizeAllAutoStorageIndexBuffers();
//$$         modo = MAPA;
//$$         RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(RenderPassDescriptor.builder(() -> "Axelis: sombras de criaturas")
//$$                 .withDepthAttachment(conCriaturas.getDepthTextureView(), OptionalDouble.empty()).build());
//$$         try {
//$$             RenderSystem.bindDefaultUniforms(r);
//$$             criaturas.executeSolid(r);
//$$         } finally {
//$$             modo = NADIE;
//$$             cerrar(r);
//$$         }
//$$     }
//$$
//$$     /** Cierra un paso aunque se haya quedado a medias (si no, Minecraft ya no podría abrir otro). */
//$$     private static void cerrar(RenderPass r) {
//$$         for (int i = 0; i < 16; i++) {
//$$             try {
//$$                 r.popDebugGroup();
//$$             } catch (IllegalStateException e) {
//$$                 break;
//$$             }
//$$         }
//$$         r.close();
//$$     }
//$$
//$$     /**
//$$      * (Core) Ya está el cielo y va a empezar el terreno. En la transparencia de la pantalla se escribe cuánto brilla cada cosa (1 = nada) y
//$$      * Minecraft la deja en 0: se llena de unos, para que las nubes no resplandezcan.
//$$      */
//$$     public static void despuesDelCielo() {
//$$         if (!esteCuadro) {
//$$             return;
//$$         }
//$$         try {
//$$             RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget();
//$$             if (cieloPropio) {
//$$                 TextureTarget n = lienzo("nubes", 2);
//$$                 if (lugar == NORMAL) {
//$$                     paso("unubes", "", "", n);
//$$                 }
//$$                 paso("ucielo", "", "", p, "Nubarron", n);
//$$             } else {
//$$                 paso("opaco", "", "", p);
//$$             }
//$$             ShadersCore.reloj("cielo");
//$$         } catch (Throwable e) {
//$$             fallo("preparar la pantalla", e);
//$$         }
//$$     }
//$$
//$$     // ---------------------------------------------------------------- el agua
//$$
//$$     /** (Core) Va a empezar lo transparente. true = ya se dibujó aquí, en un paso nuevo que puede ver una copia de lo que hay detrás. */
//$$     public static boolean antesDelAgua(RenderPass r, java.util.function.Consumer<RenderPass> resto) {
//$$         if (enAgua || !esteCuadro || modo != MUNDO || ShadersCore.calidad() == ShadersCore.PATATA || copia == null) {
//$$             return false;
//$$         }
//$$         enAgua = true;
//$$         try {
//$$             RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget();
//$$             r.close();
//$$             copia.copyColorFrom(p);
//$$             copia.copyDepthFrom(p);
//$$             try (RenderPass n = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Axelis: agua", p.getColorTextureView(), Optional.empty(),
//$$                     p.getDepthTextureView(), OptionalDouble.empty())) {
//$$                 RenderSystem.bindDefaultUniforms(n);
//$$                 resto.accept(n);
//$$             }
//$$         } finally {
//$$             enAgua = false;
//$$         }
//$$         return true;
//$$     }
//$$
//$$     // ---------------------------------------------------------------- efectos de pantalla
//$$
//$$     private static TextureTarget lienzo(String nombre, int partes) {
//$$         RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget();
//$$         int w = Math.max(1, p.width / partes), h = Math.max(1, p.height / partes);
//$$         TextureTarget t = LIENZOS.get(nombre);
//$$         if (t == null || t.width != w || t.height != h) {
//$$             if (t != null) {
//$$                 t.destroyBuffers();
//$$             }
//$$             t = new TextureTarget("Axelis: " + nombre, w, h, GpuFormat.RGBA8_UNORM, null);
//$$             LIENZOS.put(nombre, t);
//$$         }
//$$         return t;
//$$     }
//$$
//$$     /** Un paso de pantalla: el programa y de dónde lee ("nombre", lienzo...; Fondo y MapaSombra leen la distancia). */
//$$     private static void paso(String programa, String marca, String valor, RenderTarget a, Object... entradas) {
//$$         RenderPipeline p = PASOS.computeIfAbsent(programa + marca + valor, k -> {
//$$             RenderPipeline.Builder b = RenderPipeline.builder().withLocation(Ids.core("pipeline/pantalla/" + programa + PASOS.size()))
//$$                     .withVertexShader("core/screenquad").withFragmentShader(Ids.core("m26/p_" + programa)).withBindGroupLayout(DE_PANTALLA)
//$$                     .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, programa.equals("opaco") ? 8 : 15));
//$$             if (marca.equals("MEZCLA")) {
//$$                 b.withShaderDefine(marca, Float.parseFloat(valor));
//$$             } else if (!marca.isEmpty()) {
//$$                 b.withShaderDefine(marca + "_" + valor);
//$$             }
//$$             return b.build();
//$$         });
//$$         try (RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Axelis: " + programa, a.getColorTextureView(), Optional.empty())) {
//$$             r.setPipeline(RenderSystem.getCompiledPipeline(p));
//$$             r.setUniform("AxLuz", numeros.currentBuffer());
//$$             if (programa.startsWith("u")) {
//$$                 r.setUniform("Ruido", ruido(), RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
//$$             }
//$$             for (int i = 0; i < entradas.length; i += 2) {
//$$                 String n = (String) entradas[i];
//$$                 RenderTarget t = (RenderTarget) entradas[i + 1];
//$$                 boolean distancia = n.equals("Fondo") || n.equals("MapaSombra");
//$$                 r.setUniform(n, distancia ? t.getDepthTextureView() : t.getColorTextureView(),
//$$                         RenderSystem.getSamplerCache().getClampToEdge(distancia ? FilterMode.NEAREST : FilterMode.LINEAR));
//$$             }
//$$             r.draw(3, 1, 0, 0);
//$$         }
//$$     }
//$$
//$$     /** (Core) Terminó el mundo (la mano todavía no): lo que necesita saber a qué distancia está cada cosa. */
//$$     public static void terminar() {
//$$         modo = NADIE;
//$$         if (!esteCuadro) {
//$$             return;
//$$         }
//$$         try {
//$$             ShadersCore.reloj("mundo");
//$$             RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget(), t = p;
//$$             int q = ShadersCore.calidad();
//$$             boolean ultra = q == ShadersCore.ULTRA;
//$$             if (q > ShadersCore.PATATA) {
//$$                 TextureTarget o1 = lienzo("oclusion", Ajuste.rinconesChicos(ultra) ? 2 : 1), o2 = lienzo("oclusion2", Ajuste.rinconesChicos(ultra) ? 2 : 1);
//$$                 paso("oclusion", "", "", o1, "Fondo", p);
//$$                 paso("suave", "LADO", "X", o2, "Entrada", o1);
//$$                 paso("suave", "LADO", "Y", o1, "Entrada", o2);
//$$                 TextureTarget r = lienzo("rayos", 4), v1 = r;
//$$                 paso("rayos", "", "", r, "Fondo", p);
//$$                 t = lienzo("junto", 1);
//$$                 if (ultra) {
//$$                     v1 = lienzo("aire", 2);
//$$                     paso("uaire", "", "", v1, "Fondo", p, "MapaSombra", conMapa ? mapa : p);
//$$                     paso("uescena", "", "", t, "Entrada", p, "Fondo", p, "Oclusion", o1, "Rayos", r, "Volumen", v1);
//$$                 } else {
//$$                     paso("escena", "", "", t, "Entrada", p, "Fondo", p, "Oclusion", o1, "Rayos", r, "Volumen", v1);
//$$                 }
//$$             }
//$$             TextureTarget b1 = lienzo("b1", 4), b2 = lienzo("b2", 8), b3 = lienzo("b3", 16), b4 = lienzo("b4", 32), b5 = lienzo("b5", 64);
//$$             paso("brillo", "", "", b1, "Entrada", t, "Fondo", p);
//$$             paso("baja", "", "", b2, "Entrada", b1);
//$$             paso("baja", "", "", b3, "Entrada", b2);
//$$             paso("baja", "", "", b4, "Entrada", b3);
//$$             paso("baja", "", "", b5, "Entrada", b4);
//$$             TextureTarget c4 = lienzo("c4", 32), c3 = lienzo("c3", 16), c2 = lienzo("c2", 8), c1 = lienzo("c1", 4);
//$$             paso("sube", "MEZCLA", "0.75", c4, "Entrada", b5, "Grande", b4);
//$$             paso("sube", "MEZCLA", "0.78", c3, "Entrada", c4, "Grande", b3);
//$$             paso("sube", "MEZCLA", "0.74", c2, "Entrada", c3, "Grande", b2);
//$$             paso("sube", "MEZCLA", "0.70", c1, "Entrada", c2, "Grande", b1);
//$$             if (t != p) {
//$$                 p.copyColorFrom(t);
//$$             }
//$$             ShadersCore.reloj("efectos");
//$$         } catch (Throwable e) {
//$$             fallo("terminar el mundo", e);
//$$         }
//$$     }
//$$
//$$     /** (Core) Después de la mano y antes de la interfaz: el resplandor y el color. */
//$$     public static void acabado() {
//$$         modo = NADIE;
//$$         if (!esteCuadro) {
//$$             return;
//$$         }
//$$         esteCuadro = false;
//$$         try {
//$$             RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget();
//$$             TextureTarget t = lienzo("junto", 1);
//$$             if (ShadersCore.calidad() == ShadersCore.ULTRA) {
//$$                 paso("ufinal", "", "", t, "Entrada", p, "Brillo", lienzo("c1", 4), "Rayos", lienzo("rayos", 4), "Fondo", p);
//$$             } else {
//$$                 paso("final", "", "", t, "Entrada", p, "Brillo", lienzo("c1", 4), "Fondo", p);
//$$             }
//$$             p.copyColorFrom(t);
//$$             cuadros++;
//$$             ultimoCuadro = System.nanoTime();
//$$         } catch (Throwable e) {
//$$             fallo("dar el acabado", e);
//$$         }
//$$     }
//$$ }
//#endif
