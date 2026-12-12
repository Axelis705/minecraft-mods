package com.animalesvivos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.Map;

/** (Cliente) Qué mascotas están sonriendo ahora (el servidor avisa cuando una te da la bienvenida). */
public final class Sonrisas {
    private static final Map<Integer, Long> HASTA = new HashMap<>();

    private Sonrisas() {
    }

    public static void poner(int id, int ticks) {
        HASTA.put(id, System.currentTimeMillis() + ticks * 50L);
    }

    static boolean sonrie(int id) {
        Long h = HASTA.get(id);
        if (h == null) {
            return false;
        }
        if (h < System.currentTimeMillis()) {
            HASTA.remove(id);
            return false;
        }
        return true;
    }

    /**
     * (26.x) El estado de dibujo no trae el número de la entidad: se busca entre las que sonríen la del mismo tipo que está en ese lugar
     * (la posición dibujada va un poquito atrás de la real, por eso el margen).
     */
    static boolean sonrieEn(double x, double y, double z, EntityType<?> tipo) {
        if (HASTA.isEmpty() || Minecraft.getInstance().level == null) {
            return false;
        }
        for (Integer id : HASTA.keySet().toArray(new Integer[0])) {
            if (!sonrie(id)) {
                continue;
            }
            Entity e = Minecraft.getInstance().level.getEntity(id);
            if (e != null && e.getType() == tipo && e.distanceToSqr(x, y, z) < 0.8 * 0.8) {
                return true;
            }
        }
        return false;
    }
}
