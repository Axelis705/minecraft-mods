package com.navidad.client;

import com.axeliscore.fx.client.Brillos;
import com.navidad.entidad.Krampus;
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
            Brillos.add(luz, g.getX(), g.getY() + 0.35, g.getZ(), v.x, v.y, v.z, 0xFFF0C0, 0xFFC060, 2.4F, 2.2F, 3, 0, 1, 0.7F);
            Brillos.add(luz, g.getX(), g.getY() + 0.35, g.getZ(), v.x, v.y, v.z, 0xFFFFFF, 0xFFE0A0, 0.7F, 0.6F, 3, 0, 1, 1.2F);
        }
        if (g.tickCount % 5 == 0) {
            RandomSource r = g.level().random;
            Brillos.add(chispa, g.getX() + (r.nextDouble() - 0.5) * 0.5, g.getY(), g.getZ() + (r.nextDouble() - 0.5) * 0.5, 0, -0.03, 0,
                    0xFFFFFF, 0xFFC24A, 0.06F, 0.02F, 26, 0.001F, 0.98F, 1F);
        }
    }

    /** El Krampus desatado (fase 4): brasas que le salen del pelo y suben, fuego en las puntas de los cuernos y un resplandor rojo. */
    public static void brasas(Krampus k) {
        tipos();
        RandomSource r = k.level().random;
        float e = Krampus.ESCALA;
        double w = k.getBbWidth() * 0.5, h = k.getBbHeight();
        for (int i = 0; i < 3; i++) {
            Brillos.add(chispa, k.getX() + (r.nextDouble() - 0.5) * w * 2, k.getY() + r.nextDouble() * h * 0.9, k.getZ() + (r.nextDouble() - 0.5) * w * 2,
                    (r.nextDouble() - 0.5) * 0.03, 0.04 + r.nextDouble() * 0.05, (r.nextDouble() - 0.5) * 0.03, 0xFFE070, 0xFF3A00,
                    0.08F, 0.02F, 24 + r.nextInt(20), -0.002F, 0.97F, 1.3F);
        }
        // los cuernos: a cada lado de la cabeza, arriba
        double yaw = Math.toRadians(k.yBodyRot);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), lx = Math.cos(yaw), lz = Math.sin(yaw);
        for (int s = -1; s <= 1; s += 2) {
            double cx = k.getX() + fx * 0.45 * e + lx * s * 0.55 * e, cz = k.getZ() + fz * 0.45 * e + lz * s * 0.55 * e, cy = k.getY() + 3.25 * e;
            Brillos.add(Brillos.tipo("fuego_luz"), cx + (r.nextDouble() - 0.5) * 0.2, cy, cz + (r.nextDouble() - 0.5) * 0.2, 0, 0.05, 0,
                    0xFFD070, 0xFF3000, 0.35F, 0.1F, 14, -0.004F, 0.95F, 1.2F);
        }
        if (k.tickCount % 2 == 0) {
            Brillos.add(luz, k.getX(), k.getY() + h * 0.55, k.getZ(), 0, 0, 0, 0xFF6A20, 0xFF2A00, 4.5F, 4.2F, 3, 0, 1, 0.35F);
        }
    }
}
