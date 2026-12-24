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
//$$     private static int vuelta;
//$$     private static final long INICIO = System.nanoTime();
//$$
//$$     private static TextureTarget mapa, copia;
//$$     private static MappableRingBuffer numeros;
//$$     private static final int TAMANO = 64 * 3 + 16 * 14;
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
//$$         if (mapa != null) {
//$$             mapa.destroyBuffers();
//$$             mapa = null;
//$$         }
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
//$$     private static final BindGroupLayout DEL_MUNDO = grupo("AxLuz", "MapaSombra", "Mascara", "Escena", "Fondo");
//$$     private static final BindGroupLayout SOLO_LUZ = grupo("AxLuz");
//$$     private static final BindGroupLayout DE_PANTALLA = grupo("AxLuz", "MapaSombra", "Entrada", "Fondo", "Oclusion", "Rayos", "Volumen", "Brillo", "Grande");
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
//$$         if (modo == NADIE || numeros == null) {
//$$             return;
//$$         }
//$$         r.setUniform("AxLuz", numeros.currentBuffer());
//$$         if (modo == MUNDO) {
//$$             var cerca = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
//$$             GpuTextureView mascara = Mascara26.vista();
//$$             r.setUniform("Mascara", mascara, cerca);
//$$             r.setUniform("MapaSombra", conMapa ? mapa.getDepthTextureView() : mascara, cerca);
//$$             boolean c = copia != null;
//$$             r.setUniform("Escena", c ? copia.getColorTextureView() : mascara, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
//$$             r.setUniform("Fondo", c ? copia.getDepthTextureView() : mascara, cerca);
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
//$$             luzDeAhora(mc);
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
//$$             conMapa = false;
//$$             if (fuerzaSol > 0.01F && ShadersCore.calidad() > ShadersCore.PATATA) {
//$$                 vuelta++;
//$$                 int cada = ShadersCore.calidad() == ShadersCore.ULTRA ? 1 : 2;
//$$                 dibujar = mapa == null || vuelta % cada == 0 || mapaDesde.distanceToSqr(cam.pos) > 4;
//$$                 if (dibujar) {
//$$                     prepararMapa(cam.pos);
//$$                 }
//$$                 conMapa = true;
//$$             }
//$$             mapaAhora.set(mapaMat).translate((float) (cam.pos.x - mapaDesde.x), (float) (cam.pos.y - mapaDesde.y), (float) (cam.pos.z - mapaDesde.z));
//$$             Mascara26.vista();
//$$             escribirNumeros(mc, cam);
//$$             if (dibujar) {
//$$                 dibujarMapa(mc, cam.pos, criaturas, terreno);
//$$             }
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
//$$         Vector4f d = pantalla.transform(new Vector4f(sol.x, sol.y, 0, 0));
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
//$$             b.putVec4(brilloSol[0] * k, brilloSol[1] * k, brilloSol[2] * k, volumen ? 0.85F * fuerzaSol : 0);
//$$             b.putVec4(x, y, ve, Tono.RAYOS * (volumen ? 0.38F : 0.55F));
//$$             b.putVec4(niebla.x, niebla.y, niebla.z, k * Tono.NEBLINA * (cielo ? 0.55F : 0.25F));
//$$             b.putVec4(enFluido ? 0F : ultra ? 0.75F : 0.65F, Math.max(64F, mc.gameRenderer.gameRenderState().optionsRenderState.renderDistance * 16F),
//$$                     k * deDia * (1 - lluvia), ultra ? 1.35F : 1F);
//$$             b.putVec4(cam.fogType == FogType.WATER ? 1 : 0, 1, 0.72F + 0.20F * deDia, Tono.EXPOSICION * (cielo ? 1F : Tono.SIN_CIELO));
//$$             b.putVec4(Tono.RESPLANDOR[q] * (0.85F + Tono.DE_NOCHE[q] * (1 - deDia)), Tono.SATURACION[q], cielo ? Tono.CONTRASTE[q] : 1, Tono.VINETA[q] * (cielo ? 1 : 0.5F));
//$$             b.putVec4(Tono.SOMBRAS[0], Tono.SOMBRAS[1], Tono.SOMBRAS[2], 0);
//$$             b.putVec4(Tono.LUCES[0], Tono.LUCES[1], Tono.LUCES[2], 0);
//$$         }
//$$     }
//$$
//$$     // ---------------------------------------------------------------- el mapa de sombras
//$$
//$$     private static void prepararMapa(Vec3 cam) {
//$$         boolean ultra = ShadersCore.calidad() == ShadersCore.ULTRA;
//$$         int lado = Math.min(ultra ? 4096 : 2048, RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize());
//$$         mapaRadio = ultra ? 128 : 88;
//$$         if (mapa == null || mapa.width != lado) {
//$$             if (mapa != null) {
//$$                 mapa.destroyBuffers();
//$$             }
//$$             mapa = new TextureTarget("Axelis: mapa de sombras", lado, lado, null, GpuFormat.D32_FLOAT);
//$$         }
//$$         mapaDesde = cam;
//$$         Matrix4f mirada = new Matrix4f().lookAt(new Vector3f(sol).mul(160), new Vector3f(), new Vector3f(0, 0, 1));
//$$         mapaMat.identity().setOrtho(-mapaRadio, mapaRadio, -mapaRadio, mapaRadio, 0.5F, 320, true).mul(mirada);
//$$     }
//$$
//$$     private static void dibujarMapa(Minecraft mc, Vec3 cam, FeatureRenderDispatcher.PreparedFrame criaturas, ChunkSectionsToRender terreno) {
//$$         var lr = mc.levelRenderer;
//$$         var area = lr.viewArea();
//$$         if (area == null) {
//$$             return;
//$$         }
//$$         // los pedazos del mundo que caen dentro del mapa, aunque la cámara no los vea
//$$         List<SectionRenderDispatcher.RenderSection> cerca = new ArrayList<>();
//$$         Vector4f q = new Vector4f();
//$$         int radio = Math.min(area.getViewDistance(), (int) (mapaRadio / 16) + 1);
//$$         int bx = (int) Math.floor(cam.x) >> 4, by = (int) Math.floor(cam.y) >> 4, bz = (int) Math.floor(cam.z) >> 4;
//$$         float borde = 1 + 14F / mapaRadio;
//$$         BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
//$$         for (int sy = Math.max(area.minSectionY(), by - radio); sy <= Math.min(area.maxSectionY(), by + radio); sy++) {
//$$             for (int sx = bx - radio; sx <= bx + radio; sx++) {
//$$                 for (int sz = bz - radio; sz <= bz + radio; sz++) {
//$$                     mapaMat.transform(q.set((float) (sx * 16 + 8 - cam.x), (float) (sy * 16 + 8 - cam.y), (float) (sz * 16 + 8 - cam.z), 1));
//$$                     if (Math.abs(q.x) > borde || Math.abs(q.y) > borde || q.z < -0.05F || q.z > 1.05F) {
//$$                         continue;
//$$                     }
//$$                     var s = area.getRenderSectionAt(m.set(sx * 16, sy * 16, sz * 16));
//$$                     if (s != null) {
//$$                         cerca.add(s);
//$$                     }
//$$                 }
//$$             }
//$$         }
//$$         pedazos = cerca.size();
//$$         // Minecraft arma las órdenes de dibujo de "lo que se ve": por un momento, lo que se ve es lo que hay cerca
//$$         var visibles = lr.visibleSections();
//$$         var antes = new ArrayList<>(visibles);
//$$         ChunkSectionsToRender todo;
//$$         try {
//$$             visibles.clear();
//$$             visibles.addAll(cerca);
//$$             todo = terreno instanceof ChunkSectionsToRender.DrawIndirect ? lr.prepareChunkRendersIndirect(vista, false) : lr.prepareChunkRenders(vista, false);
//$$         } finally {
//$$             visibles.clear();
//$$             visibles.addAll(antes);
//$$         }
//$$         RenderSystem.resizeAllAutoStorageIndexBuffers();
//$$         modo = MAPA;
//$$         RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(RenderPassDescriptor.builder(() -> "Axelis: mapa de sombras")
//$$                 .withDepthAttachment(mapa.getDepthTextureView(), OptionalDouble.of(1.0)).build());
//$$         try {
//$$             RenderSystem.bindDefaultUniforms(r);
//$$             todo.renderGroup(ChunkSectionLayerGroup.OPAQUE, r, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST),
//$$                     mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(), false);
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
//$$             paso("opaco", "", "", Minecraft.getInstance().gameRenderer.mainRenderTarget());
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
//$$             RenderTarget p = Minecraft.getInstance().gameRenderer.mainRenderTarget(), t = p;
//$$             int q = ShadersCore.calidad();
//$$             boolean ultra = q == ShadersCore.ULTRA;
//$$             if (q > ShadersCore.PATATA) {
//$$                 TextureTarget o1 = lienzo("oclusion", ultra ? 1 : 2), o2 = lienzo("oclusion2", ultra ? 1 : 2);
//$$                 paso("oclusion", "", "", o1, "Fondo", p);
//$$                 paso("suave", "LADO", "X", o2, "Entrada", o1);
//$$                 paso("suave", "LADO", "Y", o1, "Entrada", o2);
//$$                 TextureTarget r = lienzo("rayos", 4), v1 = r;
//$$                 paso("rayos", "", "", r, "Fondo", p);
//$$                 if (ultra && conMapa && !enFluido) {
//$$                     v1 = lienzo("volumen", 2);
//$$                     TextureTarget v2 = lienzo("volumen2", 2);
//$$                     paso("volumen", "", "", v1, "Fondo", p, "MapaSombra", mapa);
//$$                     paso("suave", "LADO", "X", v2, "Entrada", v1);
//$$                     paso("suave", "LADO", "Y", v1, "Entrada", v2);
//$$                 }
//$$                 t = lienzo("junto", 1);
//$$                 paso("escena", "", "", t, "Entrada", p, "Fondo", p, "Oclusion", o1, "Rayos", r, "Volumen", v1);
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
//$$             paso("final", "", "", t, "Entrada", p, "Brillo", lienzo("c1", 4));
//$$             p.copyColorFrom(t);
//$$             cuadros++;
//$$             ultimoCuadro = System.nanoTime();
//$$         } catch (Throwable e) {
//$$             fallo("dar el acabado", e);
//$$         }
//$$     }
//$$ }
//#endif
