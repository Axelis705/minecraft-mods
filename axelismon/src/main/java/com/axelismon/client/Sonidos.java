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

    private static void poner(ResourceLocation r, float tono, float volumen) {
        if (Config.actual.sonidos) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(r), tono, volumen));
        }
    }
}
