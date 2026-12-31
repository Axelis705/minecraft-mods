package com.axelismon.client;

import com.axelismon.Muro;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Las zonas cerradas que mandó el servidor: el jugador (o lo que esté montando) choca con ellas como con una pared que no se ve. */
public final class Muros {
    private Muros() {
    }

    static List<Muro> cerradas = List.of();

    public static Vec3 frenar(Entity e, Vec3 paso) {
        if (cerradas.isEmpty() || !e.level().isClientSide) {
            return paso;
        }
        Entity yo = Minecraft.getInstance().player;
        if (yo == null || e != yo && e != yo.getRootVehicle()) {
            return paso;
        }
        for (Muro m : cerradas) {
            paso = m.frenar(e.position(), paso);
        }
        return paso;
    }
}
