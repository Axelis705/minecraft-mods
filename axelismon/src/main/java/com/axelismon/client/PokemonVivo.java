package com.axelismon.client;

import com.axelismon.Axelismon;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.entity.PoseType;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kotlin.Unit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Dibuja en una pantalla los Pokémon de Cobblemon con sus propios modelos y animaciones (los pone Cobblemon, no este mod). Hace lo mismo que
 * su drawProfilePokemon, pero sin pedir la lista de especies, que en el menú principal todavía no existe. Solo se carga si está Cobblemon.
 */
public final class PokemonVivo {
    private PokemonVivo() {
    }

    private static final class Actor {
        final FloatingState estado = new FloatingState();
        long antes = Util.getMillis();
    }

    private static final Map<String, Actor> ACTORES = new HashMap<>();
    private static final Map<String, Datos> DATOS = new HashMap<>();
    private static final Map<String, Boolean> FALLAN = new HashMap<>();

    /**
     * Los pies quedan en (x, y). pixeles = cuánto mide un bloque. giro = grados (0 mira de frente). pose: "STAND", "WALK", "FLY"...
     * Devuelve false si no se pudo (y ya no se vuelve a intentar con esa especie).
     */
    public static boolean dibujar(GuiGraphics g, String clave, String especie, float x, float y, float pixeles, float giro, String pose,
                                  float cabezaX, float cabezaY) {
        if (FALLAN.containsKey(especie)) {
            return false;
        }
        PoseStack ps = g.pose();
        g.flush();
        // lo ya dibujado (fondo, sombra) no debe cortarle partes que quedan hacia atrás
        RenderSystem.clear(256, Minecraft.ON_OSX);
        ps.pushPose();
        try {
            pintar(ps, ACTORES.computeIfAbsent(clave + ":" + especie, k -> new Actor()), ResourceLocation.fromNamespaceAndPath("cobblemon", especie),
                    datos(especie).base(), x, y, pixeles, giro, PoseType.valueOf(pose), cabezaX, cabezaY);
            return true;
        } catch (Throwable e) {
            FALLAN.put(especie, true);
            Axelismon.LOG.warn("[Axelismon] No se pudo dibujar a {} en la pantalla", especie, e);
            return false;
        } finally {
            ps.popPose();
            Lighting.setupFor3DItems();
            // que lo que se dibuje después (botones, casillas) quede encima
            RenderSystem.clear(256, Minecraft.ON_OSX);
        }
    }

    private static void pintar(PoseStack ps, Actor actor, ResourceLocation especie, float base, float x, float y, float px, float giro, PoseType pose,
                               float cabezaX, float cabezaY) {
        FloatingState estado = actor.estado;
        PosableModel modelo = VaryingModelRepository.INSTANCE.getPoser(especie, estado);
        ResourceLocation textura = VaryingModelRepository.INSTANCE.getTexture(especie, estado);
        RenderContext con = new RenderContext();
        modelo.setContext(con);
        con.put(RenderContext.Companion.getTEXTURE(), textura);
        con.put(RenderContext.Companion.getSCALE(), base);
        con.put(RenderContext.Companion.getSPECIES(), especie);
        con.put(RenderContext.Companion.getASPECTS(), estado.getCurrentAspects());
        con.put(RenderContext.Companion.getRENDER_STATE(), RenderContext.RenderState.PROFILE);
        con.put(RenderContext.Companion.getPOSABLE_STATE(), estado);
        con.put(RenderContext.Companion.getDO_QUIRKS(), true);
        estado.setCurrentModel(modelo);
        estado.setPoseToFirstSuitable(pose);
        long ahora = Util.getMillis();
        estado.updatePartialTicks(Math.min(5f, (ahora - actor.antes) / 50f));
        actor.antes = ahora;

        float s = px * base;
        ps.translate(x, y, 0);
        ps.scale(s, s, -s);
        Quaternionf rot = new Quaternionf().rotationYXZ((float) Math.toRadians(giro), 0, 0);
        ps.mulPose(rot);
        modelo.applyAnimations(null, estado, 0, 0, 0, cabezaX, cabezaY);
        Lighting.setupForEntityInInventory();
        RenderSystem.setShaderLights(new Vector3f(-0.6f, 1f, 1f).normalize(), new Vector3f(0.8f, 0.4f, 1f).normalize());
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer v = buf.getBuffer(RenderType.entityCutout(textura));
        modelo.withLayerContext(buf, estado, VaryingModelRepository.INSTANCE.getLayers(especie, estado), () -> {
            modelo.render(con, ps, v, LightTexture.pack(15, 15), OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            buf.endBatch();
            return Unit.INSTANCE;
        });
        modelo.setDefault();
    }

    /** En el mundo: los pies quedan en el origen, mirando hacia +z, y mide "alto" bloques. */
    public static boolean enMundo(PoseStack ps, MultiBufferSource bufs, String clave, String especie, float alto, String pose, int luz) {
        if (FALLAN.containsKey(especie)) {
            return false;
        }
        ps.pushPose();
        try {
            Actor actor = ACTORES.computeIfAbsent(clave + ":" + especie, k -> new Actor());
            FloatingState estado = actor.estado;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("cobblemon", especie);
            Datos d = datos(especie);
            PosableModel modelo = VaryingModelRepository.INSTANCE.getPoser(id, estado);
            ResourceLocation textura = VaryingModelRepository.INSTANCE.getTexture(id, estado);
            RenderContext con = new RenderContext();
            modelo.setContext(con);
            con.put(RenderContext.Companion.getTEXTURE(), textura);
            con.put(RenderContext.Companion.getSCALE(), d.base());
            con.put(RenderContext.Companion.getSPECIES(), id);
            con.put(RenderContext.Companion.getASPECTS(), estado.getCurrentAspects());
            con.put(RenderContext.Companion.getRENDER_STATE(), RenderContext.RenderState.WORLD);
            con.put(RenderContext.Companion.getPOSABLE_STATE(), estado);
            con.put(RenderContext.Companion.getDO_QUIRKS(), true);
            estado.setCurrentModel(modelo);
            estado.setPoseToFirstSuitable(PoseType.valueOf(pose));
            long ahora = Util.getMillis();
            estado.updatePartialTicks(Math.min(5f, (ahora - actor.antes) / 50f));
            actor.antes = ahora;
            float s = alto / d.alto() * d.base();
            ps.mulPose(new Quaternionf().rotationY((float) Math.PI));
            ps.scale(-s, -s, s);
            modelo.applyAnimations(null, estado, 0, 0, 0, 0, 0);
            VertexConsumer v = bufs.getBuffer(RenderType.entityCutout(textura));
            modelo.withLayerContext(bufs, estado, VaryingModelRepository.INSTANCE.getLayers(id, estado), () -> {
                modelo.render(con, ps, v, luz, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
                return Unit.INSTANCE;
            });
            modelo.setDefault();
            return true;
        } catch (Throwable e) {
            FALLAN.put(especie, true);
            Axelismon.LOG.warn("[Axelismon] No se pudo dibujar a {} en el mundo", especie, e);
            return false;
        } finally {
            ps.popPose();
        }
    }

    /** Hace una de sus animaciones (la primera que tenga): "cry" ruge, "physical" y "special" atacan. */
    public static void animar(String clave, String especie, String... nombres) {
        Actor a = ACTORES.get(clave + ":" + especie);
        if (a != null && a.estado.getCurrentModel() != null && !FALLAN.containsKey(especie)) {
            try {
                a.estado.addFirstAnimation(new java.util.LinkedHashSet<>(java.util.Arrays.asList(nombres)));
            } catch (Throwable e) {
                Axelismon.LOG.debug("[Axelismon] {} no tiene esa animación", especie, e);
            }
        }
    }

    /** Lo que se sabe de la especie: tamaño, alto en bloques, si vuela y su tipo. */
    public record Datos(float base, float alto, boolean vuela, String tipo) {
    }

    public static Datos datos(String especie) {
        return DATOS.computeIfAbsent(especie, n -> {
            try {
                Path raiz = FabricLoader.getInstance().getModContainer("cobblemon").flatMap(m -> m.findPath("data/cobblemon/species")).orElse(null);
                for (int gen = 1; raiz != null && gen <= 9; gen++) {
                    for (String sufijo : new String[]{"", "a", "b"}) {
                        Path p = raiz.resolve("generation" + gen + sufijo).resolve(n + ".json");
                        if (Files.exists(p)) {
                            JsonObject j = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                            float base = j.has("baseScale") ? j.get("baseScale").getAsFloat() : 1f;
                            float alto = j.has("hitbox") ? j.getAsJsonObject("hitbox").get("height").getAsFloat() * base : base;
                            boolean vuela = false;
                            JsonObject o = j;
                            for (String k : new String[]{"behaviour", "moving", "fly"}) {
                                o = o != null && o.has(k) ? o.getAsJsonObject(k) : null;
                            }
                            if (o != null && o.has("canFly")) {
                                vuela = o.get("canFly").getAsBoolean();
                            }
                            return new Datos(base, Math.max(0.2f, alto), vuela, j.has("primaryType") ? j.get("primaryType").getAsString() : "normal");
                        }
                    }
                }
            } catch (Exception e) {
                Axelismon.LOG.debug("sin datos de {}", n, e);
            }
            return new Datos(1f, 1.2f, false, "normal");
        });
    }
}
