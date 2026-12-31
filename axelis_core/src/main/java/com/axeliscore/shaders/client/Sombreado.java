package com.axeliscore.shaders.client;

//#if MC < 1.21.2
import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Ids;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
//#endif

/**
 * El dibujo de los shaders propios (hasta 1.21.1). En cada cuadro:
 * <ol>
 * <li>antes del terreno: el mundo visto desde el sol (el mapa de sombras) y los colores de la luz de este momento;</li>
 * <li>el terreno lo dibuja Minecraft, pero con los shaders de aquí en lugar de los suyos (se cambian y se devuelven en el mismo cuadro);</li>
 * <li>antes del agua: una copia de lo que hay detrás, para verlo a través de ella y reflejado;</li>
 * <li>al terminar el mundo: rincones, neblina, rayos y lo que va a resplandecer;</li>
 * <li>después de la mano y antes de la interfaz: el resplandor y el color.</li>
 * </ol>
 */
public final class Sombreado {
    private Sombreado() {
    }

    //#if MC < 1.21.2
    /** Los del Core y a cuál de Minecraft reemplaza cada uno. */
    private static final String[][] CAMBIOS = {{"ax_solido", "rendertype_solid"}, {"ax_recorte_mip", "rendertype_cutout_mipped"},
            {"ax_recorte", "rendertype_cutout"}, {"ax_agua", "rendertype_translucent"},
            // las criaturas y lo que se dibuja como ellas (cofres, objetos, armaduras)
            {"ax_cosa_solida", "rendertype_entity_solid"}, {"ax_cosa_recorte", "rendertype_entity_cutout"},
            {"ax_cosa_recorte", "rendertype_entity_cutout_no_cull"}, {"ax_cosa_recorte", "rendertype_entity_cutout_no_cull_z_offset"},
            {"ax_cosa_recorte", "rendertype_entity_smooth_cutout"}, {"ax_cosa_recorte", "rendertype_entity_translucent"},
            {"ax_cosa_recorte", "rendertype_entity_translucent_cull"}, {"ax_cosa_recorte", "rendertype_item_entity_translucent_cull"},
            {"ax_cosa_armadura", "rendertype_armor_cutout_no_cull"}};
    /** (Ultra) Los pasos de pantalla propios. */
    private static final String[] PASES = {"ax_u_nubes", "ax_u_cielo", "ax_u_aire", "ax_u_escena", "ax_u_final"};
    private static final Map<String, ShaderInstance> NUESTROS = new HashMap<>();
    /** De Minecraft: cada shader y la puerta para cambiarlo. */
    private static final Map<String, Pair<ShaderInstance, Consumer<ShaderInstance>>> SUYOS = new HashMap<>();
    private static ShaderInstance sombra;
    private static boolean puestos;
    /** Embeddium/Rubidium dibujan el terreno con sus propios shaders: aquí solo quedan los efectos de pantalla. */
    static final boolean TERRENO_AJENO = hayMod("embeddium") || hayMod("rubidium");

    private static final Matrix4f vista = new Matrix4f(), proyeccion = new Matrix4f(), inversa = new Matrix4f(), vistaInversa = new Matrix4f();
    private static final Matrix4f mapaMat = new Matrix4f();
    private static Vec3 mapaDesde = Vec3.ZERO;
    private static float mapaRadio = 88;
    /** Del mundo (visto desde la cámara) al mapa de sombras, corregido para este cuadro. */
    private static final Matrix4f mapaAhora = new Matrix4f();
    private static final Vector3f sol = new Vector3f(0, 1, 0);
    private static final float[] colorSol = new float[3], colorCielo = new float[3], brilloSol = new float[3], colorNeblina = new float[3];
    private static float fuerzaSol, deDia, alSol;
    private static boolean esteCuadro, conMapa;
    private static int vuelta;
    private static final long INICIO = com.axeliscore.plat.Reloj.nanos();
    /** Hacia dónde queda el sol, en radianes (0 = como en Minecraft). Lo usan los mods que arman una escena mirando a cierto lado. */
    public static float giroSol;

    /** El mapa de sombras que se usa: {@link #fijo} o, si hay criaturas cerca, {@link #conCriaturas}. */
    private static TextureTarget mapa, copia;
    /** Solo el terreno; el que se va dibujando de a poco para reemplazarlo; y una copia del primero con las criaturas de este momento. */
    private static TextureTarget fijo, obra, conCriaturas;
    private static Field campoVista;
    /** (Pruebas) Pedazos del mundo dibujados en el último mapa de sombras. */
    public static int pedazos;
    /** (Pruebas) Cuadros que ya salieron completos con los shaders. */
    public static int cuadros;

    private static boolean hayMod(String id) {
        return net.minecraftforge.fml.ModList.get() != null && net.minecraftforge.fml.ModList.get().isLoaded(id);
    }

    // ---------------------------------------------------------------- cargar

    /** (Core) El juego está cargando sus shaders (al abrir y al recargar los recursos): se cargan los nuestros. */
    @SuppressWarnings("unchecked")
    public static void alRegistrar(RegisterShadersEvent e) {
        NUESTROS.clear();
        SUYOS.clear();
        sombra = null;
        puestos = false;
        mezcladas = false;
        ShadersCore.rotos = false;
        sinCriaturas = false;
        soltarTodo();
        Mascara.olvidar();
        List<ShaderInstance> hechos = new ArrayList<>();
        try {
            List<Pair<ShaderInstance, Consumer<ShaderInstance>>> lista = null;
            for (Field f : RegisterShadersEvent.class.getDeclaredFields()) {
                if (List.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    lista = (List<Pair<ShaderInstance, Consumer<ShaderInstance>>>) f.get(e);
                }
            }
            if (lista == null) {
                throw new IllegalStateException("no se encontró la lista de shaders");
            }
            List<String> nombres = new ArrayList<>();
            for (String[] c : CAMBIOS) {
                if (!nombres.contains(c[0])) {
                    nombres.add(c[0]);
                    hechos.add(new ShaderInstance(e.getResourceProvider(), Ids.core(c[0]),
                            c[0].startsWith("ax_cosa") ? DefaultVertexFormat.NEW_ENTITY : DefaultVertexFormat.BLOCK));
                }
            }
            for (String n : PASES) {
                nombres.add(n);
                hechos.add(new ShaderInstance(e.getResourceProvider(), Ids.core(n), DefaultVertexFormat.POSITION));
            }
            nombres.add("ax_sombra");
            hechos.add(new ShaderInstance(e.getResourceProvider(), Ids.core("ax_sombra"), DefaultVertexFormat.BLOCK));
            for (Pair<ShaderInstance, Consumer<ShaderInstance>> p : lista) {
                for (String[] c : CAMBIOS) {
                    if (p.getFirst().getName().equals(c[1]) || p.getFirst().getName().equals("minecraft:" + c[1])) {
                        SUYOS.put(c[1], p);
                    }
                }
            }
            for (int i = 0; i < hechos.size(); i++) {
                String n = nombres.get(i);
                e.registerShader(hechos.get(i), s -> {
                    if (n.equals("ax_sombra")) {
                        sombra = s;
                    } else {
                        NUESTROS.put(n, s);
                    }
                });
            }
            AxelisCore.LOGGER.info("Shaders del Core: listos ({} propios, {} de Minecraft que se pueden cambiar{})", hechos.size(), SUYOS.size(),
                    TERRENO_AJENO ? "; el terreno lo dibuja otro mod: solo efectos de pantalla" : "");
        } catch (Throwable ex) {
            for (ShaderInstance s : hechos) {
                s.close();
            }
            ShadersCore.fallo("cargar los shaders", ex);
        }
    }

    /** Se apagaron: Minecraft recupera los suyos y se suelta la memoria de video. */
    static void apagar() {
        RenderSystem.recordRenderCall(() -> {
            quitar();
            esteCuadro = false;
            soltarTodo();
        });
    }

    private static void soltarTodo() {
        soltarMapas();
        if (copia != null) {
            copia.destroyBuffers();
            copia = null;
        }
        PASOS.values().forEach(PostPass::close);
        PASOS.clear();
        LIENZOS.values().forEach(RenderTarget::destroyBuffers);
        LIENZOS.clear();
    }

    private static void poner() {
        if (!puestos && !TERRENO_AJENO) {
            puestos = true;
            copiarMezclas();
            for (String[] c : CAMBIOS) {
                if (SUYOS.containsKey(c[1]) && NUESTROS.containsKey(c[0])) {
                    SUYOS.get(c[1]).getSecond().accept(NUESTROS.get(c[0]));
                }
            }
        }
    }

    private static void quitar() {
        if (puestos) {
            puestos = false;
            for (String[] c : CAMBIOS) {
                if (SUYOS.containsKey(c[1])) {
                    SUYOS.get(c[1]).getSecond().accept(SUYOS.get(c[1]).getFirst());
                }
            }
        }
    }

    // ---------------------------------------------------------------- cada cuadro

    /** (Core) Los momentos del dibujo del mundo. */
    public static void alDibujar(RenderLevelStageEvent e) {
        RenderLevelStageEvent.Stage s = e.getStage();
        try {
            if (s == RenderLevelStageEvent.Stage.AFTER_SKY) {
                esteCuadro = ShadersCore.activos() && Minecraft.getInstance().level != null;
                if (esteCuadro) {
                    empezar(e);
                }
            } else if (!esteCuadro) {
                return;
            } else if (s == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
                copiarFondo();
            } else if (s == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
                quitar();
            } else if (s == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                quitar();
                nubesDeMinecraft(true);
                Minecraft.getInstance().getEntityRenderDispatcher().setRenderShadow(true);
                ShadersCore.reloj("mundo");
                escena();
                ShadersCore.reloj("efectos");
            }
        } catch (Throwable ex) {
            quitar();
            nubesDeMinecraft(true);
            esteCuadro = false;
            Minecraft.getInstance().getEntityRenderDispatcher().setRenderShadow(true);
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
            ShadersCore.fallo("dibujar", ex);
        }
    }

    private static void empezar(RenderLevelStageEvent e) throws ReflectiveOperationException {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel w = mc.level;
        float parcial = e.getPartialTick();
        //#if MC >= 1.20.5
        //$$ vista.set(e.getPoseStack());
        //#else
        vista.set(e.getPoseStack().last().pose());
        //#endif
        // (en 1.21.1 el evento trae la de la mirada en las dos: se toma la que está puesta)
        proyeccion.set(RenderSystem.getProjectionMatrix());
        inversa.set(proyeccion).mul(vista).invert();
        vistaInversa.set(vista).invert();
        Vec3 cam = e.getCamera().getPosition();
        luzDeAhora(w, cam, parcial);
        ShadersCore.sonda(pedazos);
        ShadersCore.reloj(null);
        conMapa = false;
        if (!TERRENO_AJENO && fuerzaSol > 0.01F && ShadersCore.calidad() > ShadersCore.PATATA) {
            mapaDeSombras(mc.levelRenderer, cam, parcial);
            conMapa = mapa != null;
        }
        ShadersCore.reloj("mapa");
        ponerValores(w, cam, parcial);
        if (!TERRENO_AJENO) {
            poner();
        }
        // con sombras de verdad sobra la manchita redonda que Minecraft pone debajo de las criaturas
        mc.getEntityRenderDispatcher().setRenderShadow(!(conMapa && fuerzaSol > 0.35F && ShadersCore.calidad() > 0 && !sinCriaturas));
        mc.getMainRenderTarget().bindWrite(true);
        // en la transparencia se escribe cuánto brilla cada cosa (1 = nada) y Minecraft la deja en 0: sin esto resplandecen las nubes
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(16384, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        if (ShadersCore.calidad() > ShadersCore.PATATA) {
            cieloUltra(mc, w);
        }
        ShadersCore.reloj("cielo");
    }

    /** De qué color y qué tan fuerte es la luz del sol (o de la luna) a esta hora, con este clima. */
    private static void luzDeAhora(ClientLevel w, Vec3 cam, float parcial) {
        boolean conSol = w.dimensionType().hasSkyLight() && !w.dimensionType().hasCeiling() && !w.dimensionType().hasFixedTime();
        float a = w.getTimeOfDay(parcial) * (float) (Math.PI * 2);
        sol.set(-(float) Math.sin(a), (float) Math.cos(a), 0);
        if (giroSol != 0) {
            sol.rotateY(giroSol);
        }
        solReal.set(sol);
        lugarDeAhora(w, cam, parcial);
        boolean dia = sol.y > 0;
        deDia = conSol ? suave(-0.08F, 0.25F, sol.y) : 0.7F;
        if (!dia) {
            sol.negate();
        }
        float altura = sol.y;
        alSol = dia ? suave(-0.02F, 0.08F, altura) : 0;
        // un poco inclinado: las sombras no caen justo sobre las líneas de los bloques
        if (giroSol == 0) {
            sol.z = 0.28F;
        } else {
            sol.add(0.28F * (float) Math.sin(giroSol), 0, 0.28F * (float) Math.cos(giroSol));
        }
        sol.normalize();
        float lluvia = w.getRainLevel(parcial);
        fuerzaSol = conSol ? suave(0.03F, 0.16F, altura) * (1 - lluvia * 0.85F) : 0;
        float bajo = dia ? 1 - suave(0.05F, 0.5F, altura) : 0;
        for (int i = 0; i < 3; i++) {
            float naranja = i == 0 ? 0.92F : i == 1 ? 0.50F : 0.22F;
            float luna = Tono.LUNA[i];
            float s = dia ? Tono.SOL[i] + (naranja - Tono.SOL[i]) * bajo * 0.85F : luna;
            colorSol[i] = s;
            // sin sol (lluvia, o a la hora en que cambia) el cielo alumbra solo, como en el juego normal
            float pleno = Tono.CIELO[i] / Math.max(Tono.CIELO[0], Math.max(Tono.CIELO[1], Tono.CIELO[2])) * 0.94F;
            // con el sol bajo hay menos diferencia entre la luz y la sombra
            float sombra = dia ? Tono.CIELO[i] * (1 + 0.30F * bajo) : 0.86F + (i == 2 ? 0.16F : 0);
            colorCielo[i] = conSol ? pleno + (sombra - pleno) * fuerzaSol : 1;
            brilloSol[i] = (dia ? Math.min(1.2F, s * 1.25F) : luna * 0.25F) * fuerzaSol;
        }
        if (lugar == END) {
            // en el End alumbra la estrella tapada: siempre está en el mismo lugar
            sol.set(Tono.ESTRELLA[0], Tono.ESTRELLA[1], Tono.ESTRELLA[2]).normalize();
        }
        if (lugar == END && ShadersCore.calidad() == ShadersCore.ULTRA) {
            fuerzaSol = 1;
            alSol = 0.55F;
            deDia = 0.45F;
            for (int i = 0; i < 3; i++) {
                colorSol[i] = Tono.LUZ_END[i];
                colorCielo[i] = Tono.CIELO_END[i];
                brilloSol[i] = Tono.LUZ_END[i] * 0.55F;
            }
        }
        if (aire > 0.5F && lugar == NORMAL) {
            // lo que no dibujan estos shaders (partículas, otros mods) se pierde en el mismo color que el cielo nuevo
            float[] h = Tono.horizonte(solReal.y, w.getRainLevel(parcial));
            RenderSystem.setShaderFogColor(h[0], h[1], h[2]);
        }
        float[] niebla = RenderSystem.getShaderFogColor();
        for (int i = 0; i < 3; i++) {
            colorNeblina[i] = niebla[i];
        }
    }

    // ---------------------------------------------------------------- (ultra) el cielo, y en dónde está el jugador

    private static final int NORMAL = 0, NETHER = 1, END = 2, OTRO = 3;
    private static int lugar;
    /** Hacia dónde está el sol de verdad, también de noche (sol es el que alumbra: de noche, la luna). */
    private static final Vector3f solReal = new Vector3f(0, 1, 0);
    /** 1 = el aire lo pinta el Core; 0 = lo de Minecraft (bajo el agua, con ceguera, en dimensiones de otros mods). */
    private static float aire;
    /** El cielo de este cuadro lo dibuja el Core: siempre en ultra; en media, solo el del End. */
    private static boolean cieloPropio;
    /** Cuánto cielo ve la cámara, como el ojo que se acostumbra: 0 en una cueva, 1 afuera. */
    private static float ojo = 1;
    private static long ojoAntes;
    private static net.minecraft.client.renderer.texture.DynamicTexture ruido;
    private static VertexBuffer cuadro;
    /** El cuadro anterior, para los reflejos: cómo miraba la cámara y desde dónde. */
    private static final Matrix4f pasada = new Matrix4f(), pasadaAhora = new Matrix4f(), pasadaInversa = new Matrix4f();
    private static Vec3 pasadaDesde = Vec3.ZERO;

    private static void lugarDeAhora(ClientLevel w, Vec3 cam, float parcial) {
        String efectos = w.dimensionType().effectsLocation().toString();
        lugar = switch (efectos) {
            case "minecraft:overworld" -> w.dimensionType().hasSkyLight() ? NORMAL : OTRO;
            case "minecraft:the_nether" -> NETHER;
            case "minecraft:the_end" -> END;
            default -> OTRO;
        };
        Minecraft mc = Minecraft.getInstance();
        boolean tapado = mc.gameRenderer.getMainCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE
                || mc.player != null && (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) || mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS));
        aire = ShadersCore.calidad() == ShadersCore.ULTRA && !tapado && lugar != OTRO ? 1 : 0;
        cieloPropio = aire > 0.5F || lugar == END && !tapado && ShadersCore.calidad() == ShadersCore.MEDIA;
        long ahora = System.nanoTime();
        float paso = Math.min(1, (ahora - ojoAntes) / 1e9F * 1.4F);
        ojoAntes = ahora;
        float ve = lugar == NORMAL || lugar == OTRO ? w.getBrightness(net.minecraft.world.level.LightLayer.SKY, BlockPos.containing(cam)) / 15F : 1;
        ojo += (ve - ojo) * paso;
    }

    /** La textura con la que se hacen las nubes, la nebulosa, el humo y la lava: dos rebanadas seguidas del mismo ruido (ver ax_cielo.glsl). */
    private static int ruido() {
        if (ruido == null) {
            int[] n = Tono.ruido();
            com.mojang.blaze3d.platform.NativeImage im = new com.mojang.blaze3d.platform.NativeImage(256, 256, false);
            for (int i = 0; i < n.length; i++) {
                im.setPixelRGBA(i & 255, i >> 8, n[i]);
            }
            ruido = new net.minecraft.client.renderer.texture.DynamicTexture(im);
            ruido.setFilter(true, false);
        }
        return ruido.getId();
    }

    /** Un paso de pantalla con un shader propio: de dónde lee ("nombre", textura...) y en dónde dibuja. */
    private static void pase(String nombre, RenderTarget a, Object... texturas) {
        ShaderInstance s = NUESTROS.get(nombre);
        for (int i = 0; i < texturas.length; i += 2) {
            s.setSampler((String) texturas[i], texturas[i + 1]);
        }
        if (cuadro == null) {
            cuadro = new VertexBuffer(VertexBuffer.Usage.STATIC);
            cuadro.bind();
            //#if MC >= 1.21
            //$$ var memoria = new com.mojang.blaze3d.vertex.ByteBufferBuilder(256);
            //$$ var b = new com.mojang.blaze3d.vertex.BufferBuilder(memoria, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            //$$ b.addVertex(-1, -1, 0).addVertex(1, -1, 0).addVertex(1, 1, 0).addVertex(-1, 1, 0);
            //$$ cuadro.upload(b.buildOrThrow());
            //$$ memoria.close();
            //#else
            var b = new com.mojang.blaze3d.vertex.BufferBuilder(256);
            b.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            b.vertex(-1, -1, 0).endVertex();
            b.vertex(1, -1, 0).endVertex();
            b.vertex(1, 1, 0).endVertex();
            b.vertex(-1, 1, 0).endVertex();
            cuadro.upload(b.end());
            //#endif
        }
        a.bindWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        s.apply();
        cuadro.bind();
        cuadro.draw();
        VertexBuffer.unbind();
        s.clear();
        RenderSystem.enableCull();
        mezclaDeSiempre();
        RenderSystem.disableBlend();
    }

    /**
     * Minecraft recuerda con qué mezcla se dibujó lo último y solo la cambia si la del shader que sigue es distinta. Nuestros pasos de
     * pantalla no mezclan, así que lo primero que se dibujara después volvía a prenderla o la cambiaba: el suelo salía mezclado con el cielo
     * (lo que da luz se veía transparente: en su transparencia va escrito cuánto brilla) y los resplandores salían como cuadros negros.
     * Aquí se le deja la mezcla que traen los shaders de Minecraft en esta versión.
     */
    private static void mezclaDeSiempre() {
        if (deSiempre == null) {
            deSiempre = new com.mojang.blaze3d.shaders.BlendMode(770, 771, 32774);
        }
        deSiempre.apply();
    }

    private static com.mojang.blaze3d.shaders.BlendMode deSiempre;
    private static boolean mezcladas;

    /** Los nuestros se dibujan con la misma mezcla que el de Minecraft al que reemplazan (cambia de una versión a otra). */
    private static void copiarMezclas() {
        if (mezcladas) {
            return;
        }
        mezcladas = true;
        try {
            Field campo = null;
            for (Field f : ShaderInstance.class.getDeclaredFields()) {
                if (f.getType() == com.mojang.blaze3d.shaders.BlendMode.class) {
                    f.setAccessible(true);
                    campo = f;
                }
            }
            if (campo == null) {
                return;
            }
            for (String[] c : CAMBIOS) {
                if (SUYOS.containsKey(c[1]) && NUESTROS.containsKey(c[0])) {
                    com.mojang.blaze3d.shaders.BlendMode m = (com.mojang.blaze3d.shaders.BlendMode) campo.get(SUYOS.get(c[1]).getFirst());
                    campo.set(NUESTROS.get(c[0]), m);
                    if (c[0].equals("ax_solido")) {
                        deSiempre = m;
                        if (sombra != null) {
                            campo.set(sombra, m);
                        }
                        AxelisCore.LOGGER.info("Shaders del Core: Minecraft {} mezcla en sus shaders", m.isOpaque() ? "no declara" : "declara");
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            AxelisCore.LOGGER.warn("Shaders del Core: no se pudo copiar la mezcla de Minecraft", ex);
        }
    }

    private static boolean conNubes = true;
    private static Field campoOpcion;
    private static Object nubesAntes;

    /** Mientras se dibuja el mundo se esconden las nubes planas de Minecraft: en ultra las hace el Core. (true = se devuelven) */
    private static void nubesDeMinecraft(boolean devolver) {
        try {
            var o = Minecraft.getInstance().options.cloudStatus();
            if (campoOpcion == null) {
                for (Field f : net.minecraft.client.OptionInstance.class.getDeclaredFields()) {
                    if (f.getType() == Object.class && !java.lang.reflect.Modifier.isFinal(f.getModifiers())) {
                        f.setAccessible(true);
                        campoOpcion = f;
                    }
                }
            }
            if (devolver) {
                if (nubesAntes != null) {
                    campoOpcion.set(o, nubesAntes);
                    nubesAntes = null;
                }
            } else if (nubesAntes == null) {
                nubesAntes = o.get();
                campoOpcion.set(o, net.minecraft.client.CloudStatus.OFF);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            AxelisCore.LOGGER.debug("Shaders del Core: no se pudieron esconder las nubes de Minecraft", ex);
        }
    }

    /** El cielo de la calidad ultra, encima del de Minecraft y antes de todo lo demás. */
    private static void cieloUltra(Minecraft mc, ClientLevel w) {
        if (!cieloPropio || NUESTROS.get("ax_u_cielo") == null) {
            return;
        }
        RenderTarget p = mc.getMainRenderTarget();
        prepararPantalla();
        TextureTarget n = lienzo("nubes", 2);
        if (lugar == NORMAL) {
            pase("ax_u_nubes", n, "Ruido", ruido());
            nubesDeMinecraft(false);
        }
        pase("ax_u_cielo", p, "Ruido", ruido(), "Nubarron", n.getColorTextureId());
        terminarPantalla();
        RenderSystem.depthFunc(515);
    }

    private static float suave(float a, float b, float x) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------- el mapa de sombras

    /** Cómo se ve el mundo desde el sol en un mapa: hacia dónde mira, qué tanto abarca y alrededor de qué punto. */
    private static final class Desde {
        final Matrix4f mirada = new Matrix4f(), caja = new Matrix4f(), todo = new Matrix4f();
        final Vector3f sol = new Vector3f();
        Vec3 ancla = Vec3.ZERO;
        float radio = 88;
        List<net.minecraft.world.level.block.entity.BlockEntity> cofres = List.of();
        //#if MC >= 1.20.2
        //$$ net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection[] pedazos = {};
        //$$ net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection[] hechos = {};
        //#else
        net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk[] pedazos = {};
        net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.CompiledChunk[] hechos = {};
        //#endif
    }

    private static Desde listo = new Desde(), haciendo = new Desde();
    /** Por cuál pedazo va el que se está dibujando (-1 = no hay ninguno empezado). */
    private static int va = -1;
    private static long empezo, cuadroAntes;
    private static float cuadroMs = 16;
    private static ViewArea deQuien;

    private static void soltarMapas() {
        for (TextureTarget t : new TextureTarget[]{fijo, obra, conCriaturas}) {
            if (t != null) {
                t.destroyBuffers();
            }
        }
        fijo = obra = conCriaturas = mapa = null;
        copiaDe = -1;
        va = -1;
        listo = new Desde();
        haciendo = new Desde();
        deQuien = null;
    }

    private static TextureTarget nuevoMapa(int lado) {
        TextureTarget t = new TextureTarget(lado, lado, true, Minecraft.ON_OSX);
        // la tarjeta de video compara y suaviza sola los bordes de las sombras
        GlStateManager._bindTexture(t.getDepthTextureId());
        GlStateManager._texParameter(3553, 10241, 9729);
        GlStateManager._texParameter(3553, 10240, 9729);
        GlStateManager._texParameter(3553, 34892, 34894);
        GlStateManager._texParameter(3553, 34893, 515);
        GlStateManager._bindTexture(0);
        return t;
    }

    /**
     * El mundo cercano visto desde el sol. El terreno casi nunca cambia y es lo que más pesa: se dibuja por partes, un pedacito en cada
     * cuadro, en un mapa aparte que al terminar reemplaza al anterior. Las criaturas sí se mueven: van encima de una copia, seguido.
     */
    private static void mapaDeSombras(LevelRenderer lr, Vec3 cam, float parcial) throws ReflectiveOperationException {
        if (campoVista == null) {
            for (Field f : LevelRenderer.class.getDeclaredFields()) {
                if (f.getType() == ViewArea.class) {
                    f.setAccessible(true);
                    campoVista = f;
                }
            }
        }
        ViewArea area = (ViewArea) campoVista.get(lr);
        if (area == null || sombra == null) {
            return;
        }
        long n = System.nanoTime();
        cuadroMs += (Math.min(100F, (n - cuadroAntes) / 1e6F) - cuadroMs) * 0.1F;
        cuadroAntes = n;
        int calidad = ShadersCore.calidad(), lado = Ajuste.lado(calidad == ShadersCore.ULTRA);
        float radio = Ajuste.radio(calidad == ShadersCore.ULTRA);
        if (area != deQuien || fijo != null && fijo.width != lado) {
            soltarMapas();
            deQuien = area;
        }
        Vec3 ancla = Tono.ancla(cam);
        boolean nuevo = false;
        if (fijo == null || listo.ancla.distanceToSqr(ancla) > 30 * 30 || listo.radio != radio || listo.sol.dot(sol) < 0.9996F
                // al grabar un video no hay prisa: siempre completo, para que ninguna sombra llegue tarde o a brincos
                || com.axeliscore.plat.Reloj.detenido() && (!listo.ancla.equals(ancla) || listo.sol.distanceSquared(sol) > 1e-9F || cambio())) {
            // recién empieza, se teletransportó o cambió la hora de golpe: completo de una vez
            empezarMapa(area, cam, ancla, radio, lado, n);
            seguirMapa(Integer.MAX_VALUE, parcial);
            nuevo = true;
        } else {
            if (va < 0 && (n - empezo > 150_000_000L || !listo.ancla.equals(ancla) || n - empezo > Ajuste.cadaTerreno() && cambio())) {
                empezarMapa(area, cam, ancla, radio, lado, n);
            }
            if (va >= 0) {
                // en unas 80 milésimas de segundo: a más cuadros por segundo, menos trabajo en cada uno
                int partes = Math.max(2, Math.min(8, Math.round(80 / Math.max(1, cuadroMs))));
                nuevo = seguirMapa(haciendo.pedazos.length / partes + 1, parcial);
            }
        }
        if (nuevo || ShadersCore.tocaMapa()) {
            mapa = fijo;
            mapaMat.set(listo.todo);
            mapaDesde = listo.ancla;
            mapaRadio = listo.radio;
            List<net.minecraft.world.entity.Entity> criaturas = calidad > 0 && !sinCriaturas ? criaturasCerca(cam, parcial) : List.of();
            if (!criaturas.isEmpty()) {
                if (conCriaturas == null) {
                    conCriaturas = nuevoMapa(lado);
                }
                limpiarCriaturas(calidad == ShadersCore.ULTRA);
                for (net.minecraft.world.entity.Entity e : criaturas) {
                    MANCHAS.agregar(listo.todo, listo.ancla, e, lado);
                }
                prepararSombra(conCriaturas);
                sombrasDe(listo, parcial, criaturas, List.of());
                acabarSombra();
                mapa = conCriaturas;
            }
        }
    }

    /** Deja la copia igual que el terreno: completa si hay un mapa nuevo; si no, solo donde había criaturas. */
    private static void limpiarCriaturas(boolean ultra) {
        // (los colores del mapa solo los lee ultra: dicen qué tan lejos está lo que tapa)
        int que = ultra ? 16384 | 256 : 256;
        List<int[]> cajas = copiaDe == mapaNumero && copiaUltra == ultra ? MANCHAS.cajas(fijo.width) : null;
        if (cajas == null) {
            pasar(fijo, conCriaturas, que);
        } else {
            GlStateManager._glBindFramebuffer(36008, fijo.frameBufferId);
            GlStateManager._glBindFramebuffer(36009, conCriaturas.frameBufferId);
            for (int[] r : cajas) {
                GlStateManager._glBlitFrameBuffer(r[0], r[1], r[2], r[3], r[0], r[1], r[2], r[3], que, 9728);
            }
            GlStateManager._glBindFramebuffer(36160, 0);
        }
        copiaDe = mapaNumero;
        copiaUltra = ultra;
        MANCHAS.olvidar();
    }

    private static final Manchas MANCHAS = new Manchas();
    /** Qué número de mapa del terreno va, y de cuál es la copia con criaturas. */
    private static int mapaNumero, copiaDe = -1;
    private static boolean copiaUltra;

    /** ¿Cambió algo del terreno que ya está en el mapa (se puso o se quitó un bloque, o llegó un pedazo nuevo)? */
    private static boolean cambio() {
        for (int i = 0; i < listo.pedazos.length; i++) {
            //#if MC >= 1.20.2
            //$$ if (listo.pedazos[i].getCompiled() != listo.hechos[i]) {
            //#else
            if (listo.pedazos[i].getCompiledChunk() != listo.hechos[i]) {
            //#endif
                return true;
            }
        }
        return false;
    }

    private static void empezarMapa(ViewArea area, Vec3 cam, Vec3 ancla, float radio, int lado, long n) {
        empezo = n;
        va = 0;
        Desde h = haciendo;
        h.ancla = ancla;
        h.radio = radio;
        h.sol.set(sol);
        // el "arriba" del mapa: cualquiera que no sea la dirección del sol
        h.mirada.identity().lookAt(new Vector3f(sol).mul(160), new Vector3f(), new Vector3f(0, 0, 1));
        h.caja.identity().setOrtho(-radio, radio, -radio, radio, 0.5F, 320);
        h.todo.set(h.caja).mul(h.mirada);
        if (obra == null) {
            obra = nuevoMapa(lado);
        }
        obra.setClearColor(1, 1, 1, 1);
        obra.clear(Minecraft.ON_OSX);
        Vector4f p = new Vector4f();
        ClientLevel w = Minecraft.getInstance().level;
        List<net.minecraft.world.level.block.entity.BlockEntity> cofres = new ArrayList<>();
        //#if MC >= 1.20.2
        //$$ List<net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection> l = new ArrayList<>();
        //$$ for (net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection c : area.sections) {
        //$$     net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection hecho = c.getCompiled();
        //#else
        List<net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk> l = new ArrayList<>();
        for (net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk c : area.chunks) {
            net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.CompiledChunk hecho = c.getCompiledChunk();
        //#endif
            if (hecho.hasNoRenderableLayers() && hecho.getRenderableBlockEntities().isEmpty()) {
                continue;
            }
            BlockPos o = c.getOrigin();
            if (o.distToCenterSqr(cam.x - 8, cam.y - 8, cam.z - 8) < 40 * 40) {
                cofres.addAll(hecho.getRenderableBlockEntities());
            }
            if (!cae(h, o, p) || Enterrado.esta(w, o.getX() >> 4, o.getY() >> 4, o.getZ() >> 4)) {
                continue;
            }
            l.add(c);
        }
        h.cofres = cofres;
        //#if MC >= 1.20.2
        //$$ h.pedazos = l.toArray(new net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection[0]);
        //$$ h.hechos = new net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection[h.pedazos.length];
        //#else
        h.pedazos = l.toArray(new net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk[0]);
        h.hechos = new net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.CompiledChunk[h.pedazos.length];
        //#endif
    }

    /** ¿Ese pedazo de 16x16x16 cae dentro del mapa? */
    private static boolean cae(Desde h, BlockPos o, Vector4f p) {
        h.todo.transform(p.set((float) (o.getX() - h.ancla.x) + 8, (float) (o.getY() - h.ancla.y) + 8, (float) (o.getZ() - h.ancla.z) + 8, 1));
        float borde = 1 + 14F / h.radio;
        // (las sombras se usan en un círculo: lo que cae en las esquinas del mapa no lo mira nadie)
        return p.x * p.x + p.y * p.y <= borde * borde && p.z >= -1.1F && p.z <= 1.1F;
    }

    private static void prepararSombra(TextureTarget t) {
        t.bindWrite(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(515);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(1.5F, 3F);
    }

    private static void acabarSombra() {
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
    }

    /** Dibuja otros tantos pedazos del mapa empezado. true = ya quedó completo (y pasa a ser el que se usa). */
    private static boolean seguirMapa(int cuantos, float parcial) {
        Desde h = haciendo;
        prepararSombra(obra);
        sombra.setSampler("Sampler0", Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS).getId());
        sombra.MODEL_VIEW_MATRIX.set(h.mirada);
        sombra.PROJECTION_MATRIX.set(h.caja);
        sombra.apply();
        RenderType[] capas = {RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout()};
        Vector4f p = new Vector4f();
        int hasta = cuantos > h.pedazos.length - va ? h.pedazos.length : va + cuantos;
        for (; va < hasta; va++) {
            var c = h.pedazos[va];
            //#if MC >= 1.20.2
            //$$ var hecho = c.getCompiled();
            //#else
            var hecho = c.getCompiledChunk();
            //#endif
            h.hechos[va] = hecho;
            BlockPos o = c.getOrigin();
            if (hecho.hasNoRenderableLayers() || !cae(h, o, p)) {
                continue;                       // (al caminar, Minecraft reusa los pedazos que quedan atrás para los de adelante)
            }
            boolean puesto = false;
            for (RenderType t : capas) {
                if (hecho.isEmpty(t)) {
                    continue;
                }
                if (!puesto) {
                    puesto = true;
                    sombra.CHUNK_OFFSET.set((float) (o.getX() - h.ancla.x), (float) (o.getY() - h.ancla.y), (float) (o.getZ() - h.ancla.z));
                    sombra.CHUNK_OFFSET.upload();
                }
                VertexBuffer vb = c.getBuffer(t);
                vb.bind();
                vb.draw();
            }
        }
        sombra.CHUNK_OFFSET.set(0F, 0F, 0F);
        sombra.clear();
        VertexBuffer.unbind();
        boolean completo = va >= h.pedazos.length;
        if (completo) {
            if (ShadersCore.calidad() > 0 && !sinCriaturas && !h.cofres.isEmpty()) {
                sombrasDe(h, parcial, List.of(), h.cofres);
            }
            va = -1;
            pedazos = h.pedazos.length;
            haciendo = listo;
            listo = h;
            TextureTarget t = fijo;
            fijo = obra;
            obra = t;
            mapaNumero++;
        }
        acabarSombra();
        return completo;
    }

    /** Las criaturas (y el jugador, los objetos tirados...) que hacen sombra: las más cercanas, y de las que quedan a la espalda solo las de junto. */
    private static List<net.minecraft.world.entity.Entity> criaturasCerca(Vec3 cam, float parcial) {
        Minecraft mc = Minecraft.getInstance();
        Vector3f mira = mc.gameRenderer.getMainCamera().getLookVector();
        double lejos = Ajuste.criaturasLejos();
        List<net.minecraft.world.entity.Entity> l = new ArrayList<>();
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            double x = e.getX() - cam.x, y = e.getY() - cam.y, z = e.getZ() - cam.z, d = x * x + y * y + z * z, tam = e.getBbWidth() + e.getBbHeight();
            if (d > lejos * lejos || e.isInvisible() || e.isSpectator() || x * mira.x() + y * mira.y() + z * mira.z() < -8 - tam * 2) {
                continue;
            }
            l.add(e);
        }
        int caben = Ajuste.criaturasCuantas();
        if (l.size() > caben) {
            // las grandes cuentan como más cercanas: su sombra se nota más
            l.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(cam) / Math.max(0.3, e.getBbWidth() * e.getBbHeight())));
            l = new ArrayList<>(l.subList(0, caben));
        }
        return l;
    }

    /** Se están dibujando las criaturas en el mapa de sombras (no en la pantalla). */
    public static boolean enSombra;
    private static boolean sinCriaturas;
    private static final Map<RenderType, Boolean> CON_SOMBRA = new java.util.IdentityHashMap<>();
    /** Para lo que no hace sombra (nombres, brillos, fuego): lo que escriban ahí se pierde. */
    private static final com.mojang.blaze3d.vertex.VertexConsumer NADA = new Nada();

    /** Las criaturas, el jugador, los cofres... cercanos también tapan el sol. */
    private static void sombrasDe(Desde h, float parcial, List<net.minecraft.world.entity.Entity> criaturas,
            List<net.minecraft.world.level.block.entity.BlockEntity> bloques) {
        Vec3 cam = h.ancla;
        Matrix4f mirada = h.mirada, caja = h.caja;
        Minecraft mc = Minecraft.getInstance();
        var dibujante = mc.getEntityRenderDispatcher();
        // cada textura tiene su propio lienzo y todo se dibuja junto al final: un dibujo por textura en vez de varios por criatura
        if (loteCriaturas == null || LIENZOS_CRIATURAS.size() > 256) {
            //#if MC >= 1.21
            //$$ LIENZOS_CRIATURAS.values().forEach(com.mojang.blaze3d.vertex.ByteBufferBuilder::close);
            //$$ LIENZOS_CRIATURAS.clear();
            //$$ loteCriaturas = net.minecraft.client.renderer.MultiBufferSource.immediateWithBuffers(LIENZOS_CRIATURAS, new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 12));
            //#else
            LIENZOS_CRIATURAS.clear();
            loteCriaturas = net.minecraft.client.renderer.MultiBufferSource.immediateWithBuffers(LIENZOS_CRIATURAS, new com.mojang.blaze3d.vertex.BufferBuilder(1 << 12));
            //#endif
        }
        var lote = loteCriaturas;
        net.minecraft.client.renderer.MultiBufferSource solo = t -> {
            if (!CON_SOMBRA.computeIfAbsent(t, Sombreado::haceSombra)) {
                return NADA;
            }
            if (!LIENZOS_CRIATURAS.containsKey(t)) {
                //#if MC >= 1.21
                //$$ LIENZOS_CRIATURAS.put(t, new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 14));
                //#else
                LIENZOS_CRIATURAS.put(t, new com.mojang.blaze3d.vertex.BufferBuilder(1 << 14));
                //#endif
            }
            return lote.getBuffer(t);
        };
        enSombra = true;
        poner();
        for (ShaderInstance s : NUESTROS.values()) {
            s.safeGetUniform("EnSombra").set(1F);
        }
        var pila = RenderSystem.getModelViewStack();
        //#if MC >= 1.20.5
        //$$ pila.pushMatrix();
        //$$ pila.set(mirada);
        //#else
        pila.pushPose();
        pila.setIdentity();
        pila.mulPoseMatrix(mirada);
        //#endif
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(caja, com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
        dibujante.setRenderShadow(false);
        try {
            var pose = new com.mojang.blaze3d.vertex.PoseStack();
            dibujante.prepare(mc.level, mc.gameRenderer.getMainCamera(), mc.crosshairPickEntity);
            for (net.minecraft.world.entity.Entity e : criaturas) {
                double x = net.minecraft.util.Mth.lerp(parcial, e.xOld, e.getX()) - cam.x, y = net.minecraft.util.Mth.lerp(parcial, e.yOld, e.getY()) - cam.y,
                        z = net.minecraft.util.Mth.lerp(parcial, e.zOld, e.getZ()) - cam.z;
                float giro = net.minecraft.util.Mth.lerp(parcial, e.yRotO, e.getYRot());
                dibujante.render(e, x, y, z, giro, parcial, pose, solo, 15728880);
            }
            for (var b : bloques) {
                if (b.isRemoved()) {
                    continue;
                }
                BlockPos p = b.getBlockPos();
                pose.pushPose();
                pose.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z);
                mc.getBlockEntityRenderDispatcher().render(b, parcial, pose, solo);
                pose.popPose();
            }
            lote.endBatch();
        } catch (Throwable ex) {
            sinCriaturas = true;            // alguna criatura de otro mod no se deja dibujar dos veces: siguen las sombras del terreno
            AxelisCore.LOGGER.warn("Shaders del Core: las criaturas ya no hacen sombra ({})", ex.toString());
        } finally {
            enSombra = false;
            dibujante.setRenderShadow(true);
            RenderSystem.restoreProjectionMatrix();
            //#if MC >= 1.20.5
            //$$ pila.popMatrix();
            //#else
            pila.popPose();
            //#endif
            RenderSystem.applyModelViewMatrix();
            for (ShaderInstance s : NUESTROS.values()) {
                s.safeGetUniform("EnSombra").set(0F);
            }
        }
    }

    private static net.minecraft.client.renderer.MultiBufferSource.BufferSource loteCriaturas;
    //#if MC >= 1.21
    //$$ private static final LinkedHashMap<RenderType, com.mojang.blaze3d.vertex.ByteBufferBuilder> LIENZOS_CRIATURAS = new LinkedHashMap<>();
    //#else
    private static final Map<RenderType, com.mojang.blaze3d.vertex.BufferBuilder> LIENZOS_CRIATURAS = new LinkedHashMap<>();
    //#endif

    private static boolean haceSombra(RenderType t) {
        String n = t.toString();
        return n.startsWith("RenderType[entity_solid:") || n.startsWith("RenderType[entity_cutout") || n.startsWith("RenderType[armor_cutout")
                || n.startsWith("RenderType[entity_translucent:") || n.startsWith("RenderType[entity_translucent_cull:")
                || n.startsWith("RenderType[entity_smooth_cutout:") || n.startsWith("RenderType[item_entity_translucent_cull:");
    }

    private static final class Nada implements com.mojang.blaze3d.vertex.VertexConsumer {
        //#if MC >= 1.21
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) {
        //$$     return this;
        //$$ }
        //#else
        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer color(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
        }

        @Override
        public void unsetDefaultColor() {
        }
        //#endif
    }

    /** Los números de este cuadro para los shaders del terreno. */
    private static void ponerValores(ClientLevel w, Vec3 cam, float parcial) {
        Minecraft mc = Minecraft.getInstance();
        // el mapa pudo dibujarse hace un cuadro, desde otro lugar: se corrige la diferencia
        Matrix4f m = new Matrix4f(mapaMat).translate((float) (cam.x - mapaDesde.x), (float) (cam.y - mapaDesde.y), (float) (cam.z - mapaDesde.z));
        mapaAhora.set(m);
        float tiempo = Tono.tiempo(com.axeliscore.plat.Reloj.nanos() - INICIO);
        float cx = (float) (cam.x - Math.floor(cam.x / 512) * 512), cy = (float) (cam.y - Math.floor(cam.y / 512) * 512), cz = (float) (cam.z - Math.floor(cam.z / 512) * 512);
        float[] bloque = Tono.BLOQUE;
        int mascara = Mascara.id();
        boolean ultra = ShadersCore.calidad() == ShadersCore.ULTRA;
        copia = tamano(copia, mc.getMainRenderTarget());
        // los reflejos del piso buscan en el cuadro anterior: de este mundo al que se veía entonces
        pasadaAhora.set(pasada).translate((float) (cam.x - pasadaDesde.x), (float) (cam.y - pasadaDesde.y), (float) (cam.z - pasadaDesde.z));
        pasadaInversa.set(pasadaAhora).invert();
        pasada.set(proyeccion).mul(vista);
        pasadaDesde = cam;
        float mx = Tono.enElDibujo(cam.x), mz = Tono.enElDibujo(cam.z);
        Vec3 azul = w.getSkyColor(cam, parcial);
        float[] tinte = Tono.tinte((float) azul.x, (float) azul.y, (float) azul.z);
        float enAgua = mc.gameRenderer.getMainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER ? 1F : 0F;
        if (nubesAntes == null) {
            conNubes = mc.options.getCloudsType() != net.minecraft.client.CloudStatus.OFF;
        }
        // donde nieva no hay charcos
        BlockPos aqui = BlockPos.containing(cam);
        boolean nieva = w.getRainLevel(parcial) > 0 && w.getBiome(aqui).value().getPrecipitationAt(aqui) == net.minecraft.world.level.biome.Biome.Precipitation.SNOW;
        for (ShaderInstance s : NUESTROS.values()) {
            s.setSampler("Mascara", mascara);
            s.setSampler("MapaSombra", conMapa ? mapa.getDepthTextureId() : mascara);
            s.setSampler("MapaLejos", conMapa ? mapa.getColorTextureId() : mascara);
            s.safeGetUniform("Modo").set((float) ShadersCore.calidad());
            s.safeGetUniform("Escala").set(0.5F / mapaRadio);
            s.safeGetUniform("SombraMat").set(m);
            s.safeGetUniform("SolDir").set(sol.x, sol.y, sol.z);
            s.safeGetUniform("SolColor").set(colorSol[0], colorSol[1], colorSol[2]);
            s.safeGetUniform("AmbColor").set(colorCielo[0], colorCielo[1], colorCielo[2]);
            s.safeGetUniform("BloqueColor").set(bloque[0], bloque[1], bloque[2]);
            s.safeGetUniform("SombraFuerza").set(conMapa || ShadersCore.calidad() == ShadersCore.PATATA ? fuerzaSol : 0F);
            s.safeGetUniform("Camara").set(cx, cy, cz);
            s.safeGetUniform("Tiempo").set(tiempo);
            s.safeGetUniform("Lluvia").set(nieva && !s.getName().contains("ax_u_") ? 0F : w.getRainLevel(parcial));
            s.safeGetUniform("VistaInv").set(vistaInversa);
            s.safeGetUniform("Pixel").set(conMapa ? 1F / mapa.width : 0.001F);
            if (ShadersCore.calidad() > ShadersCore.PATATA) {
                s.setSampler("Ruido", ruido());
                s.safeGetUniform("PasadaMat").set(pasadaAhora);
                s.safeGetUniform("PasadaInv").set(pasadaInversa);
                s.safeGetUniform("SolReal").set(solReal.x, solReal.y, solReal.z);
                s.safeGetUniform("Mundo").set(mx, (float) cam.y, mz);
                s.safeGetUniform("TinteCielo").set(tinte[0], tinte[1], tinte[2]);
                s.safeGetUniform("Dim").set((float) lugar);
                s.safeGetUniform("Nubes").set(conNubes && lugar == NORMAL ? 1F : 0F);
                s.safeGetUniform("AireFuerza").set(aire);
                s.safeGetUniform("Ojo").set(ojo);
                s.safeGetUniform("Pasos").set(Ajuste.pasos());
                s.safeGetUniform("Fase").set(w.getMoonPhase() / 8F);
                s.safeGetUniform("InvMat").set(inversa);
                s.safeGetUniform("SolBrillo").set(brilloSol[0], brilloSol[1], brilloSol[2]);
                s.safeGetUniform("NeblinaColor").set(colorNeblina[0], colorNeblina[1], colorNeblina[2]);
                s.safeGetUniform("EnAgua").set(enAgua);
            } else {
                s.setSampler("Ruido", mascara);
            }
            s.setSampler("Escena", copia.getColorTextureId());
            s.setSampler("Fondo", copia.getDepthTextureId());
        }
        ShaderInstance agua = NUESTROS.get("ax_agua");
        RenderTarget pantalla = mc.getMainRenderTarget();
        Vec3 cielo = w.getSkyColor(cam, parcial);
        agua.safeGetUniform("Pantalla").set((float) pantalla.width, (float) pantalla.height);
        agua.safeGetUniform("InvMat").set(inversa);
        agua.safeGetUniform("CieloColor").set((float) cielo.x, (float) cielo.y, (float) cielo.z);
        agua.safeGetUniform("EnAgua").set(mc.gameRenderer.getMainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER ? 1F : 0F);
        agua.safeGetUniform("Reflejos").set((float) ShadersCore.calidad());
    }

    private static TextureTarget tamano(TextureTarget t, RenderTarget como) {
        if (t == null || t.width != como.width || t.height != como.height || t.isStencilEnabled() != como.isStencilEnabled()) {
            if (t != null) {
                t.destroyBuffers();
            }
            t = new TextureTarget(como.width, como.height, true, Minecraft.ON_OSX);
            if (como.isStencilEnabled()) {
                t.enableStencil();
            }
            t.setFilterMode(9729);
        }
        return t;
    }

    /** Todo lo que ya está dibujado (color y distancia), para el agua. */
    private static void copiarFondo() {
        if (TERRENO_AJENO || ShadersCore.calidad() == ShadersCore.PATATA) {
            return;                         // la patata no mira a través del agua: es transparente como la de siempre
        }
        pasar(Minecraft.getInstance().getMainRenderTarget(), copia, 16384 | 256);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    private static void pasar(RenderTarget de, RenderTarget a, int que) {
        GlStateManager._glBindFramebuffer(36008, de.frameBufferId);
        GlStateManager._glBindFramebuffer(36009, a.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, de.width, de.height, 0, 0, a.width, a.height, que, 9728);
        GlStateManager._glBindFramebuffer(36160, 0);
    }

    // ---------------------------------------------------------------- efectos de pantalla

    private static final Map<String, PostPass> PASOS = new LinkedHashMap<>();
    private static final Map<String, TextureTarget> LIENZOS = new HashMap<>();
    private static RenderTarget ultima;
    private static int ultimoAncho, ultimoAlto;

    private static TextureTarget lienzo(String nombre, int partes) {
        RenderTarget p = Minecraft.getInstance().getMainRenderTarget();
        TextureTarget t = LIENZOS.get(nombre);
        if (t == null) {
            t = new TextureTarget(Math.max(1, p.width / partes), Math.max(1, p.height / partes), false, Minecraft.ON_OSX);
            t.setFilterMode(9729);
            t.setClearColor(0, 0, 0, 0);
            LIENZOS.put(nombre, t);
        }
        return t;
    }

    /** Un paso: el programa, de dónde lee y en dónde dibuja. Se guarda para no crearlo en cada cuadro. */
    private static PostPass paso(String programa, String nombre, RenderTarget de, RenderTarget a, Object... otros) throws java.io.IOException {
        PostPass p = PASOS.get(nombre);
        if (p == null) {
            var recursos = Minecraft.getInstance().getResourceManager();
            //#if MC >= 1.20.5
            //$$ p = new PostPass(recursos, AxelisCore.MODID + ":" + programa, de, a, true);
            //#else
            p = new PostPass(recursos, AxelisCore.MODID + ":" + programa, de, a);
            //#endif
            for (int i = 0; i + 1 < otros.length; i += 2) {
                RenderTarget o = (RenderTarget) otros[i + 1];
                boolean distancia = "Fondo".equals(otros[i]);
                p.addAuxAsset((String) otros[i], () -> distancia ? o.getDepthTextureId() : o.getColorTextureId(), o.width, o.height);
            }
            p.setOrthoMatrix(new Matrix4f().setOrtho(0, a.width, 0, a.height, 0.1F, 1000));
            PASOS.put(nombre, p);
        }
        return p;
    }

    private static com.mojang.blaze3d.shaders.AbstractUniform u(PostPass p, String n) {
        return p.getEffect().safeGetUniform(n);
    }

    private static void prepararPantalla() {
        RenderTarget p = Minecraft.getInstance().getMainRenderTarget();
        if (ultima != p || ultimoAncho != p.width || ultimoAlto != p.height) {
            ultima = p;
            ultimoAncho = p.width;
            ultimoAlto = p.height;
            PASOS.values().forEach(PostPass::close);
            PASOS.clear();
            LIENZOS.values().forEach(RenderTarget::destroyBuffers);
            LIENZOS.clear();
        }
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.resetTextureMatrix();
        RenderSystem.colorMask(true, true, true, true);
    }

    private static void terminarPantalla() {
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        mezclaDeSiempre();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    /** Terminó el mundo (la mano todavía no): lo que necesita saber a qué distancia está cada cosa. */
    private static void escena() throws java.io.IOException {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget p = mc.getMainRenderTarget();
        prepararPantalla();
        int calidad = ShadersCore.calidad();
        boolean enFluido = mc.gameRenderer.getMainCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE;
        boolean ultra = calidad == ShadersCore.ULTRA;
        RenderTarget t = p;
        if (calidad > ShadersCore.PATATA) {
            // rincones
            boolean chicos = Ajuste.rinconesChicos(ultra);
            String cual = chicos ? "_m" : "";
            TextureTarget o1 = lienzo("oclusion" + cual, chicos ? 2 : 1), o2 = lienzo("oclusion2" + cual, chicos ? 2 : 1);
            PostPass oc = paso("ax_oclusion", "oclusion" + cual, p, o1, "Fondo", p);
            u(oc, "InvMat").set(inversa);
            u(oc, "Fuerza").set(1F);
            oc.process(0);
            PostPass s1 = paso("ax_suave", "suave1" + cual, o1, o2);
            u(s1, "Lado").set(1F, 0F);
            s1.process(0);
            PostPass s2 = paso("ax_suave", "suave2" + cual, o2, o1);
            u(s2, "Lado").set(0F, 1F);
            s2.process(0);
            // rayos: dónde queda el sol en la pantalla
            TextureTarget r = lienzo("rayos", 4);
            Vector4f q = new Vector4f(sol.x, sol.y, lugar == END ? sol.z : 0, 0);
            new Matrix4f(proyeccion).mul(vista).transform(q);
            float x = q.w > 0.001F ? q.x / q.w * 0.5F + 0.5F : 0, y = q.w > 0.001F ? q.y / q.w * 0.5F + 0.5F : 0;
            float ve = q.w > 0.001F && !enFluido ? suave(0, 0.35F, q.w / (float) Math.sqrt(sol.x * sol.x + sol.y * sol.y)) * fuerzaSol * alSol : 0;
            PostPass ra = paso("ax_rayos", "rayos", p, r, "Fondo", p);
            u(ra, "SolPantalla").set(x, y, ve);
            solX = x;
            solY = y;
            solVe = ve;
            ra.process(0);
            TextureTarget v1 = r;
            boolean volumen = false;
            // todo junto
            t = lienzo("junto", 1);
            if (ultra) {
                escenaUltra(mc, p, t, o1, r);
            } else {
            PostPass j = paso("ax_escena", (volumen ? "escenaV" : "escena") + cual, p, t, "Fondo", p, "Oclusion", o1, "Rayos", r, "Volumen", v1);
            u(j, "VolumenFuerza").set(volumen ? 0.85F * fuerzaSol : 0F);
            u(j, "InvMat").set(inversa);
            u(j, "SolDir").set(sol.x, sol.y, sol.z * 0.2F);
            float k = enFluido ? 0 : 1;
            u(j, "SolBrillo").set(brilloSol[0] * k, brilloSol[1] * k, brilloSol[2] * k);
            u(j, "NeblinaColor").set(colorNeblina[0], colorNeblina[1], colorNeblina[2]);
            u(j, "Neblina").set(k * Tono.NEBLINA * (mc.level.dimensionType().hasSkyLight() ? 0.55F : 0.25F));
            u(j, "RayosFuerza").set(Tono.RAYOS * (volumen ? 0.38F : 0.55F));
            u(j, "OclusionFuerza").set(enFluido ? 0F : ultra ? 0.75F : 0.65F);
            // (en el Nether y el End el cielo es la misma niebla del terreno: si se le cambia el tono, lo lejano se recorta como una silueta)
            u(j, "CieloHondo").set(!mc.level.dimensionType().hasSkyLight() ? 0F : ultra ? 1.35F : 1F);
            u(j, "DeDia").set(k * deDia * (1 - mc.level.getRainLevel(1)));
            u(j, "BajoAgua").set(mc.gameRenderer.getMainCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER ? 1F : 0F);
            u(j, "Lejos").set(Math.max(64F, mc.options.getEffectiveRenderDistance() * 16F));
            j.process(0);
            }
        }
        // lo que resplandece, cada vez más chico y luego de vuelta
        TextureTarget b1 = lienzo("b1", 4), b2 = lienzo("b2", 8), b3 = lienzo("b3", 16), b4 = lienzo("b4", 32), b5 = lienzo("b5", 64);
        PostPass br = paso("ax_brillo", "brillo", t, b1, "Fondo", p);
        // de día solo resplandece lo que da luz; de noche también lo claro
        // (con Embeddium no se sabe qué da luz: se toma lo más claro)
        u(br, "Umbral").set(TERRENO_AJENO ? 0.55F + 0.38F * deDia : 0.72F + 0.20F * deDia);
        u(br, "DeBloques").set(TERRENO_AJENO ? 0F : ultra && mc.level.getRainLevel(1) < 0.05F ? 2F : 1F);
        br.process(0);
        paso("ax_baja", "baja2", b1, b2).process(0);
        paso("ax_baja", "baja3", b2, b3).process(0);
        paso("ax_baja", "baja4", b3, b4).process(0);
        paso("ax_baja", "baja5", b4, b5).process(0);
        TextureTarget c4 = lienzo("c4", 32), c3 = lienzo("c3", 16), c2 = lienzo("c2", 8), c1 = lienzo("c1", 4);
        sube("sube4", b5, c4, b4, 0.75F);
        sube("sube3", c4, c3, b3, 0.78F);
        sube("sube2", c3, c2, b2, 0.74F);
        sube("sube1", c2, c1, b1, 0.70F);
        if (t != p) {
            pasar(t, p, 16384);
        }
        terminarPantalla();
    }

    /** (Ultra) El aire (a la mitad del tamaño) y el mundo junto con él. */
    private static void escenaUltra(Minecraft mc, RenderTarget p, RenderTarget t, RenderTarget rincones, RenderTarget rayos) {
        ShaderInstance a = NUESTROS.get("ax_u_aire"), s = NUESTROS.get("ax_u_escena");
        TextureTarget v = lienzo("aire", 2);
        a.safeGetUniform("SombraFuerza").set(conMapa ? fuerzaSol : 0F);
        pase("ax_u_aire", v, "Ruido", ruido(), "Fondo", p.getDepthTextureId(), "MapaSombra", conMapa ? mapa.getDepthTextureId() : Mascara.id());
        boolean enFluido = mc.gameRenderer.getMainCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE;
        s.safeGetUniform("Neblina").set(enFluido ? 0F : Tono.NEBLINA * 0.8F);
        s.safeGetUniform("RayosFuerza").set(enFluido ? 0F : Tono.RAYOS * 0.42F);
        s.safeGetUniform("OclusionFuerza").set(enFluido ? 0F : 0.62F);
        s.safeGetUniform("Lejos").set(Math.max(64F, mc.options.getEffectiveRenderDistance() * 16F));
        pase("ax_u_escena", t, "Ruido", ruido(), "Fondo", p.getDepthTextureId(), "Entrada", p.getColorTextureId(), "Oclusion", rincones.getColorTextureId(),
                "Rayos", rayos.getColorTextureId(), "Volumen", v.getColorTextureId());
    }

    private static void sube(String nombre, RenderTarget de, TextureTarget a, TextureTarget grande, float mezcla) throws java.io.IOException {
        PostPass p = paso("ax_sube", nombre, de, a, "Grande", grande);
        u(p, "Mezcla").set(mezcla);
        p.process(0);
    }

    private static float solX, solY, solVe;

    private static void finalUltra(RenderTarget p, TextureTarget t, TextureTarget brillo) {
        ShaderInstance s = NUESTROS.get("ax_u_final");
        float[] f = Tono.ultra(lugar, deDia, ojo);
        s.safeGetUniform("SolPantalla").set(solX, solY, solVe);
        s.safeGetUniform("BrilloFuerza").set(f[0]);
        s.safeGetUniform("Exposicion").set(f[1]);
        s.safeGetUniform("Saturacion").set(f[2]);
        s.safeGetUniform("Contraste").set(f[3]);
        s.safeGetUniform("Vineta").set(f[4]);
        s.safeGetUniform("Sombras").set(Tono.SOMBRAS[0], Tono.SOMBRAS[1], Tono.SOMBRAS[2]);
        s.safeGetUniform("Luces").set(Tono.LUCES[0], Tono.LUCES[1], Tono.LUCES[2]);
        pase("ax_u_final", t, "Entrada", p.getColorTextureId(), "Brillo", brillo.getColorTextureId(), "Rayos", lienzo("rayos", 4).getColorTextureId(), "Fondo", p.getDepthTextureId());
    }

    /** (Core) Después de la mano y antes de la interfaz: el resplandor y el color. */
    public static void acabado() {
        if (!esteCuadro) {
            return;
        }
        esteCuadro = false;
        try {
            prepararPantalla();
            int q = ShadersCore.calidad();
            RenderTarget p = Minecraft.getInstance().getMainRenderTarget();
            TextureTarget t = lienzo("junto", 1), b = lienzo("c1", 4);
            if (q == ShadersCore.ULTRA) {
                finalUltra(p, t, b);
                pasar(t, p, 16384);
                terminarPantalla();
                cuadros++;
                return;
            }
            PostPass f = paso("ax_final", "final", p, t, "Brillo", b, "Fondo", p);
            u(f, "BrilloFuerza").set(Tono.RESPLANDOR[q] * (0.85F + Tono.DE_NOCHE[q] * (1 - deDia)));
            // donde no hay sol (Nether, End) todo es más oscuro: se abre un poco el ojo
            boolean cielo = Minecraft.getInstance().level.dimensionType().hasSkyLight();
            u(f, "Exposicion").set(Tono.EXPOSICION * (cielo ? 1F : Tono.SIN_CIELO));
            u(f, "Saturacion").set(Tono.SATURACION[q]);
            u(f, "Contraste").set(cielo ? Tono.CONTRASTE[q] : 1F);
            u(f, "Sombras").set(Tono.SOMBRAS[0], Tono.SOMBRAS[1], Tono.SOMBRAS[2]);
            u(f, "Luces").set(Tono.LUCES[0], Tono.LUCES[1], Tono.LUCES[2]);
            u(f, "Vineta").set(Tono.VINETA[q] * (cielo ? 1F : 0.5F));
            u(f, "Tiempo").set((System.nanoTime() - INICIO) / 1e9F % 100);
            f.process(0);
            pasar(t, p, 16384);
            terminarPantalla();
            cuadros++;
        } catch (Throwable ex) {
            terminarPantalla();
            ShadersCore.fallo("dar el acabado", ex);
        }
    }
    //#endif
}
