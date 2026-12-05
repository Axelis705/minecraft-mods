package com.navidad.client;

import com.axeliscore.fx.client.Brillos;
import com.navidad.entidad.RegaloCayendo;
import com.navidad.entidad.TrineoSanta;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Las luces que dejan Santa y sus regalos (solo en el cliente, con las partículas que brillan del Core): la estela dorada del trineo, la
 * nariz roja del reno de adelante, el farol, y el brillo de los regalos que bajan en paracaídas.
 */
public final class EstelaNavidad {
    private static int luz = -1, chispa, destello;

    private EstelaNavidad() {
    }

    private static void tipos() {
        if (luz < 0) {
            luz = Brillos.tipo("luz");
            chispa = Brillos.tipo("chispa_luz");
            destello = Brillos.tipo("destello");
        }
    }

    /** Cada tick del trineo en el cliente. */
    public static void trineo(TrineoSanta t, Vec3 dir) {
        tipos();
        RandomSource r = t.level().random;
        Vec3 v = t.getDeltaMovement();
        double x = t.getX(), y = t.getY(), z = t.getZ();
        double yaw = Math.toRadians(t.getYRot());
        // la nariz roja (el reno de adelante a la izquierda) y su halo grande
        double nx = x + dir.x * 6.55 + 0.72 * Math.cos(yaw), nz = z + dir.z * 6.55 + 0.72 * Math.sin(yaw);
        Brillos.add(luz, nx, y + 1.62, nz, v.x, 0, v.z, 0xFF2A1A, 0xFF1010, 0.55F, 0.5F, 3, 0, 1, 1.6F);
        if (t.tickCount % 2 == 0) {
            Brillos.add(luz, nx, y + 1.62, nz, v.x, 0, v.z, 0xFF5030, 0xFF2020, 2.2F, 2.0F, 3, 0, 1, 0.45F);
        }
        // el farol del trineo
        Brillos.add(luz, x + dir.x * 1.6, y + 1.9, z + dir.z * 1.6, v.x, 0, v.z, 0xFFE2A0, 0xFFB050, 1.4F, 1.3F, 2, 0, 1, 0.6F);
        // la estela: chispas doradas que caen despacio y destellos
        for (int i = 0; i < 3; i++) {
            double b = 2.0 + r.nextDouble() * 1.5;
            Brillos.add(chispa, x - dir.x * b + (r.nextDouble() - 0.5) * 0.8, y + 0.3 + r.nextDouble() * 0.5, z - dir.z * b + (r.nextDouble() - 0.5) * 0.8,
                    (r.nextDouble() - 0.5) * 0.03, -0.01 - r.nextDouble() * 0.02, (r.nextDouble() - 0.5) * 0.03, 0xFFF4C0, 0xFF9A30,
                    0.09F, 0.03F, 40 + r.nextInt(30), 0.0015F, 0.98F, 1.2F);
        }
        if (t.tickCount % 2 == 0) {
            Brillos.add(luz, x - dir.x * 2.6, y + 0.5, z - dir.z * 2.6, 0, -0.005, 0, 0xFFE8A0, 0xFF8A20, 1.2F, 0.2F, 28, 0, 1, 0.5F);
        }
        if (t.tickCount % 4 == 0) {
            Brillos.add(destello, x - dir.x * (2.5 + r.nextDouble() * 4), y + r.nextDouble(), z - dir.z * (2.5 + r.nextDouble() * 4), 0, -0.01, 0,
                    0xFFFFFF, 0xFFE0A0, 0.5F, 0.1F, 14, 0, 1, 1.2F);
        }
        // polvo mágico bajo las patas de los renos
        if (t.tickCount % 2 == 0) {
            double d = 3.1 + r.nextDouble() * 3.2;
            Brillos.add(chispa, x + dir.x * d + (r.nextDouble() - 0.5) * 1.6, y + 0.1, z + dir.z * d + (r.nextDouble() - 0.5) * 1.6, 0, -0.02, 0,
                    0xE8F6FF, 0x9AC8FF, 0.07F, 0.02F, 30, 0.001F, 0.98F, 1.1F);
        }
    }

    /** Cada tick de un regalo que baja: un brillito tibio debajo del paracaídas. */
    public static void regalo(RegaloCayendo g) {
        tipos();
        if (g.tickCount % 2 == 0) {
            Vec3 v = g.getDeltaMovement();
            Brillos.add(luz, g.getX(), g.getY() + 0.35, g.getZ(), v.x, v.y, v.z, 0xFFF0C0, 0xFFC060, 1.3F, 1.2F, 3, 0, 1, 0.55F);
        }
        if (g.tickCount % 5 == 0) {
            RandomSource r = g.level().random;
            Brillos.add(chispa, g.getX() + (r.nextDouble() - 0.5) * 0.5, g.getY(), g.getZ() + (r.nextDouble() - 0.5) * 0.5, 0, -0.03, 0,
                    0xFFFFFF, 0xFFC24A, 0.06F, 0.02F, 26, 0.001F, 0.98F, 1F);
        }
    }
}
