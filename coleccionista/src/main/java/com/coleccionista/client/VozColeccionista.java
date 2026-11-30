package com.coleccionista.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Pantallas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * (Cliente) La voz grabada del Coleccionista, sin lugar (30-nov-2026, Axelis: "te habla donde estés parado; si te vas moviendo, la voz se
 * queda atrás"): cuando el servidor avisa que empezó una frase nueva, se toca pegada a quien escucha (como la tele o un altavoz en la
 * cabeza), aunque camine. Si la frase no tiene grabación, no suena nada (solo el subtítulo).
 */
public final class VozColeccionista {
    private static int ultima = -1;
    private static SoundInstance sonando;

    private VozColeccionista() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                tick();
            }
        });
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        CompoundTag t = ClientData.get(Pantallas.KEY);
        if (mc.level == null || t == null) {
            ultima = -1;
            return;
        }
        int n = Nbt.i(t, "frase");
        if (ultima == -1) {
            // (al entrar al mundo a media frase no se toca: se oiría cortada)
            ultima = n;
            return;
        }
        if (n == ultima) {
            return;
        }
        ultima = n;
        String l = Nbt.s(t, "linea");
        String pre = Coleccionista.MODID + ".";
        if (!Nbt.b(t, "hablando") || !l.startsWith(pre + "voz.")) {
            return;
        }
        if (sonando != null) {
            mc.getSoundManager().stop(sonando);
        }
        sonando = new SimpleSoundInstance(new ResourceLocation(Coleccionista.MODID, l.substring(pre.length())), SoundSource.VOICE, 1F, 1F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(sonando);
    }
}
