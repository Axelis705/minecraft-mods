package com.axelismon.client;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.item.PokemonItem;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.TreeSet;

/** El ícono de cada Pokémon en el minimapa de Xaero. Solo se usa si están Cobblemon y Xaero (lo llama el archivo de íconos y RadarMixin). */
public final class IconoRadar {
    private IconoRadar() {
    }

    /** Xaero guarda un ícono por cada respuesta distinta: la especie y su forma. */
    public static Object variante(ResourceLocation textura, EntityRenderer<?> r, Entity e) {
        return e instanceof PokemonEntity p ? p.getPokemon().getSpecies().getResourceIdentifier() + new TreeSet<>(aspectos(p)).toString() : textura;
    }

    public static ItemStack objeto(Entity e) {
        return e instanceof PokemonEntity p ? PokemonItem.from(p.getPokemon().getSpecies(), aspectos(p).toArray(new String[0])) : ItemStack.EMPTY;
    }

    private static Set<String> aspectos(PokemonEntity p) {
        return p.getAspects();
    }
}
