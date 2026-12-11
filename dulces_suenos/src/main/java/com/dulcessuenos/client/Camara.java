package com.dulcessuenos.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;

/** Al bostezar tú, la cámara baja un poco la mirada y vuelve (como cuando bostezas de verdad). */
public final class Camara {
    private static long inicio;
    private static final long DURA = 1700;

    private Camara() {
    }

    static void sonido(PlaySoundEvent e) {
        var s = e.getSound();
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.player == null || !"bostezo".equals(e.getName())) {
            return;
        }
        double dx = s.getX() - mc.player.getX(), dy = s.getY() - mc.player.getEyeY(), dz = s.getZ() - mc.player.getZ();
        if (dx * dx + dy * dy + dz * dz < 0.8) {
            inicio = System.currentTimeMillis();
        }
    }

    static void empezar() {
        inicio = System.currentTimeMillis();
    }

    static void angulos(ViewportEvent.ComputeCameraAngles e) {
        long t = System.currentTimeMillis() - inicio;
        if (inicio == 0 || t > DURA) {
            return;
        }
        double f = Math.sin(Math.PI * t / (double) DURA);
        e.setPitch(e.getPitch() + (float) (9.0 * f));
        e.setRoll(e.getRoll() + (float) (2.5 * f * Math.sin(t / 180.0)));
    }
}
