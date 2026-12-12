package com.animalesvivos;

import com.animalesvivos.plat.Plat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bienvenida: cuando vuelves después de un rato (o entras al mundo), tus mascotas te reciben: te miran, brincan de gusto, sueltan
 * corazones y hacen su sonido. Las que están sentadas también, pero sin levantarse (se quedan donde las dejaste).
 */
public final class Bienvenida {
    private static final Map<UUID, Long> VISTO = new HashMap<>();
    /** Cuántas bienvenidas hubo (para las pruebas). */
    public static int saludos;

    private Bienvenida() {
    }

    /** Cada 20 ticks. */
    static void tick(ServerLevel l) {
        if (!Config.bienvenida) {
            return;
        }
        for (ServerPlayer p : l.players()) {
            if (!p.isSpectator()) {
                revisar(l, p);
            }
        }
        if (l.getGameTime() % 72000 == 0) {
            long viejo = l.getGameTime() - 72000;
            VISTO.values().removeIf(t -> t < viejo);
        }
    }

    /** Para las pruebas: hace como si esa mascota llevara mucho sin verte. */
    public static void olvidar(UUID mascota) {
        VISTO.remove(mascota);
    }

    public static void revisar(ServerLevel l, Player p) {
        long ahora = l.getGameTime();
        long ausencia = Config.minutosParaExtranar * 1200L;
        for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(14, 6, 14), x -> x.isAlive() && x instanceof OwnableEntity o
                && p.getUUID().equals(dueno(o)))) {
            Long antes = VISTO.put(m.getUUID(), ahora);
            if (antes == null || ahora - antes > ausencia) {
                saludar(l, m, p);
            }
        }
    }

    static UUID dueno(OwnableEntity o) {
        //#if MC >= 26.1
        //$$ var r = o.getOwnerReference();
        //$$ return r == null ? null : r.getUUID();
        //#else
        return o.getOwnerUUID();
        //#endif
    }

    public static void saludar(ServerLevel l, Mob m, Player p) {
        saludos++;
        Red.NET.toNear(m, 64, new Red.Sonrisa(m.getId(), 140));
        boolean sentado = m instanceof TamableAnimal t && t.isInSittingPose();
        boolean grande = m.getBbHeight() > 1.2F;
        if (!sentado && !m.isVehicle() && !m.isPassenger() && m.distanceTo(p) > 3) {
            Plat.walkTo(m, p, 1.4);
        }
        for (int k = 0; k < 3; k++) {
            int kk = k;
            Tareas.en(1 + k * 9, () -> {
                if (!m.isAlive() || m.isVehicle()) {
                    return;
                }
                m.getLookControl().setLookAt(p, 40F, 40F);
                if (m.onGround() && !grande) {
                    m.setDeltaMovement(m.getDeltaMovement().add(0, sentado ? 0.3 : 0.36, 0));
                }
                l.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 2, 0.25, 0.1, 0.25, 0.0);
                if (kk != 1) {
                    m.playAmbientSound();
                }
            });
        }
    }
}
