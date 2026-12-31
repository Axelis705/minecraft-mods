package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Los sonidos de los menús (Kenney y autores de OpenGameArt, CC0; ver CREDITOS_SONIDOS.txt) y los gritos de Cobblemon. Se apagan con "sonidos" en la config. */
public final class Sonidos {
    private Sonidos() {
    }

    public static void tocar(String nombre, float tono, float volumen) {
        poner(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, nombre), tono, volumen);
    }

    /** El grito del Pokémon, que ya viene en Cobblemon. */
    public static void grito(String especie) {
        poner(ResourceLocation.fromNamespaceAndPath("cobblemon", "pokemon." + especie + ".cry"), 1f, 0.55f);
    }

    /** Con cada aviso, además del nuestro, suena uno de Cobblemon (ya vienen en su mod): se siente más Pokémon. */
    private static final java.util.Map<String, String> DE_COBBLEMON = java.util.Map.of("zona", "pc.wallpaper.unlock", "aviso", "fishing.notification",
            "mision", "item.pokedex.scan_register_pokemon", "medalla", "gui.levelup", "dia", "gui.levelup_start");

    static void aviso(String nombre, float fuerza) {
        String c = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("cobblemon") ? DE_COBBLEMON.get(nombre) : null;
        tocar(nombre, 1f, (c == null ? 0.6f : 0.4f) * fuerza);
        if (c != null) {
            poner(ResourceLocation.fromNamespaceAndPath("cobblemon", c), 1f, 0.55f * fuerza);
        }
    }

    private static void poner(ResourceLocation r, float tono, float volumen) {
        if (Config.actual.sonidos) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(r), tono, volumen));
        }
    }
}
