package com.axelismon.client;

import com.axelismon.Axelismon;
import com.cobblemon.mod.common.api.gui.GuiUtilsKt;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.TreeSet;

/** El ícono de cada Pokémon en el minimapa de Xaero. Solo se usa si están Cobblemon y Xaero (lo llama el archivo de íconos y RadarMixin). */
public final class IconoRadar {
    private IconoRadar() {
    }

    /** El ícono de Xaero mide 64; la cara ocupa la mitad de en medio, como las de las demás criaturas. */
    private static final float ICONO = 64;
    private static final float TAMANO = 1.15f;
    /** A qué altura queda el centro de la cara en el retrato de Cobblemon. */
    private static final float CARA = 19;

    /** Xaero guarda un ícono por cada respuesta distinta: la especie y su forma. */
    public static Object variante(ResourceLocation textura, EntityRenderer<?> r, Entity e) {
        return e instanceof PokemonEntity p ? p.getPokemon().getSpecies().getResourceIdentifier() + new TreeSet<>(p.getAspects()).toString() : textura;
    }

    public static boolean es(Entity e) {
        return e instanceof PokemonEntity;
    }

    /** false = no se pudo; Xaero escribe su nombre en vez del ícono. */
    public static boolean pintar(GuiGraphics g, Entity e) {
        PokemonEntity p = (PokemonEntity) e;
        PoseStack ps = g.pose();
        ps.pushPose();
        try {
            FloatingState s = new FloatingState();
            s.setCurrentAspects(p.getAspects());
            ps.translate(ICONO / 2, ICONO / 2 - CARA * TAMANO, -250);
            ps.scale(TAMANO, TAMANO, 1);
            GuiUtilsKt.drawPosablePortrait(p.getPokemon().getSpecies().getResourceIdentifier(), ps, 13f, 1f, false, s, 0f);
            g.flush();
            return true;
        } catch (Throwable x) {
            Axelismon.LOG.warn("[Axelismon] Sin ícono de mapa para {}: {}", p.getPokemon().getSpecies().getName(), x.toString());
            return false;
        } finally {
            ps.popPose();
            Lighting.setupFor3DItems();
        }
    }
}
