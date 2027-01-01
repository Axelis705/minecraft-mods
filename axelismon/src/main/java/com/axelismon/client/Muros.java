package com.axelismon.client;

import com.axelismon.Cerrada;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Las zonas cerradas que mandó el servidor: el jugador (o lo que esté montando) choca con ellas como con una pared que no se ve. */
public final class Muros {
    private Muros() {
    }

    static List<Cerrada> cerradas = List.of();

    public static Vec3 frenar(Entity e, Vec3 paso) {
        if (!e.level().isClientSide || cerradas.isEmpty() && !NubesCliente.hay()) {
            return paso;
        }
        Entity yo = Minecraft.getInstance().player;
        if (yo == null || e != yo && e != yo.getRootVehicle()) {
            return paso;
        }
        for (Cerrada m : cerradas) {
            paso = m.muro().frenar(e.position(), paso);
        }
        return NubesCliente.hay() && !yo.isSpectator() ? com.axelismon.Orilla.frenar(e.position(), paso) : paso;
    }
}
