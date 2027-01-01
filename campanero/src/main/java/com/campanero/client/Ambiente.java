package com.campanero.client;

import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** (Cliente) Cómo suena cada época: el viento sobre las nubes, la ciudad, y el aire al caer. Se callan cuando el tiempo se detiene. */
final class Ambiente {
    private static final String[] NOMBRES = {null, "ambiente.pasado", "ambiente.futuro", "ambiente.caida"};
    private static final float[] FUERZA = {0, 0.55F, 0.5F, 0.85F};
    private static Lazo puesto;
    private static int cual;
    private static float anda = 1;

    private Ambiente() {
    }

    private static SoundEvent evento(String n) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(CampaneroMod.MODID, n));
    }

    /** El mundo cambió de época. */
    static void cambio(int de, int a) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(evento("epoca"), a == 0 ? 0.8F : 1F, a == 0 ? 0.7F : 1F));
    }

    static void tick(Campanero j, int epoca, float corre) {
        anda = corre;
        if (epoca != cual) {
            cual = epoca;
            puesto = null;
            if (epoca > 0) {
                puesto = new Lazo(epoca);
                Minecraft.getInstance().getSoundManager().play(puesto);
            }
        }
    }

    private static final class Lazo extends AbstractTickableSoundInstance {
        private final int mia;

        Lazo(int e) {
            super(evento(NOMBRES[e]), SoundSource.AMBIENT, RandomSource.create());
            mia = e;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = 0.01F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (Minecraft.getInstance().level == null) {
                stop();
                return;
            }
            float quiere = puesto == this && cual == mia ? FUERZA[mia] * (0.08F + 0.92F * anda) : 0;
            volume += (quiere - volume) * (quiere < volume ? 0.12F : 0.04F);
            pitch = 0.6F + 0.4F * anda;
            if (puesto != this && volume < 0.01F) {
                stop();
            }
        }
    }
}
