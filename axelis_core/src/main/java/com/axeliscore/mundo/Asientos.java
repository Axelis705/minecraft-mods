package com.axeliscore.mundo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * Sentarse en bloques (servidor): taburetes, sillas, bancas. El jugador queda sentado mirando a donde estaba y se levanta con Shift.
 * <pre>
 * // en el clic derecho del bloque:
 * if (!level.isClientSide()) Asientos.sentar((ServerPlayer) jugador, pos, 0.55);
 * </pre>
 * {@code altura} es la altura del asiento dentro del bloque (0 = el piso del bloque, 1 = arriba).
 */
public final class Asientos {
    private Asientos() {
    }

    /** Sienta al jugador; false si ese asiento ya está ocupado o el jugador ya va montado en algo. */
    public static boolean sentar(ServerPlayer p, BlockPos pos, double altura) {
        ServerLevel l = (ServerLevel) p.level();
        if (p.isPassenger() || ocupado(l, pos)) {
            return false;
        }
        Asiento a = Asiento.crear(l).bloque(pos);
        a.setPos(pos.getX() + 0.5, pos.getY() + altura + desfase(), pos.getZ() + 0.5);
        a.setYRot(p.getYRot());
        l.addFreshEntity(a);
        //#if MC >= 26.1
        //$$ return p.startRiding(a, true, true);
        //#else
        return p.startRiding(a, true);
        //#endif
    }

    /** ¿Alguien está sentado en ese bloque? */
    public static boolean ocupado(ServerLevel l, BlockPos pos) {
        for (Asiento a : l.getEntitiesOfClass(Asiento.class, new AABB(pos).inflate(0.1))) {
            if (pos.equals(a.bloque()) && !a.getPassengers().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Cuánto se baja el asiento para que el jugador quede sentado encima (cambia entre versiones). */
    private static double desfase() {
        // el jugador montado queda 0.35 (1.20.1) o 0.6 (1.20.5+) abajo del asiento y su cadera, 0.75 arriba de sus pies
        //#if MC >= 1.20.5
        //$$ return -0.15;
        //#else
        return -0.4;
        //#endif
    }
}
