package com.animalesvivos;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

/** Cosas para hacer dentro de unos ticks del servidor (las pruebas y los cambios que deben esperar a que Minecraft termine lo suyo). */
public final class Tareas {
    private record T(long cuando, Runnable r) {
    }

    private static final List<T> LISTA = new ArrayList<>();
    private static long tick;

    private Tareas() {
    }

    public static synchronized void en(int ticks, Runnable r) {
        LISTA.add(new T(tick + Math.max(1, ticks), r));
    }

    static void tick(MinecraftServer s) {
        tick++;
        List<T> ya = new ArrayList<>();
        synchronized (Tareas.class) {
            LISTA.removeIf(t -> {
                if (t.cuando <= tick) {
                    ya.add(t);
                    return true;
                }
                return false;
            });
        }
        for (T t : ya) {
            try {
                t.r.run();
            } catch (RuntimeException e) {
                AnimalesVivos.LOGGER.error("Animales con vida: falló una tarea", e);
            }
        }
    }

    public static long ahora() {
        return tick;
    }

    static synchronized void limpiar() {
        LISTA.clear();
    }
}
