package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Regalo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** Los sonidos de la ilusión y la melodía (la del mod, o un archivo .ogg que esté junto a regalo.txt). */
final class Sonidos {
    private Sonidos() {
    }

    static void en(SoundEvent s, Vec3 p, float vol, float tono) {
        var l = Minecraft.getInstance().level;
        if (l != null) {
            l.playLocalSound(p.x, p.y, p.z, s, SoundSource.BLOCKS, vol, tono, false);
        }
    }

    /** La melodía: suena mientras la cajita está abierta y se va apagando al cerrarla. */
    static final class Melodia extends AbstractTickableSoundInstance {
        private final Cuento c;
        private final Path archivo;

        Melodia(Cuento c) {
            super(CajitaMusical.S_MELODIA.get(), SoundSource.RECORDS, RandomSource.create(1));
            this.c = c;
            x = c.centro.x;
            y = c.centro.y + 0.5;
            z = c.centro.z;
            looping = true;
            delay = 0;
            volume = 0.01F;
            // se oye en todo el camino, no solo junto a la cajita
            attenuation = SoundInstance.Attenuation.NONE;
            String m = Regalo.melodia();
            Path f = m.toLowerCase(java.util.Locale.ROOT).endsWith(".ogg") ? Regalo.carpeta().resolve(m).normalize() : null;
            archivo = f != null && f.startsWith(Regalo.carpeta()) && Files.exists(f) ? f : null;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            var j = Minecraft.getInstance().player;
            if (c.t < 0 || j == null || j.level() != c.nivel || !c.vivo()) {
                stop();
                return;
            }
            double d = Math.sqrt(j.distanceToSqr(c.centro));
            float lejos = (float) Math.max(0, Math.min(1, (90 - d) / 40));
            volume = Math.max(0.0001F, 0.75F * c.calor() * lejos * (d < 40 ? 1 : 0.9F));
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary b, Sound s, boolean repite) {
            if (archivo == null) {
                return super.getStream(b, s, repite);
            }
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return new LoopingAudioStream(com.mojang.blaze3d.audio.OggAudioStream::new, Files.newInputStream(archivo));
                } catch (Exception e) {
                    throw new java.util.concurrent.CompletionException(e);
                }
            }, net.minecraft.Util.backgroundExecutor());
        }
    }
}
