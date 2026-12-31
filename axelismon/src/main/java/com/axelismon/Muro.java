package com.axelismon;

import net.minecraft.world.phys.Vec3;

/** Una zona cerrada vista desde arriba: un rectángulo con las esquinas redondeadas, desde el fondo del mundo hasta el cielo. */
public record Muro(int x0, int z0, int x1, int z1) {
    /** A qué distancia de la pared se detiene el jugador (deja lugar para leer las letras). */
    private static final double MARGEN = 1.0;

    private double radio() {
        return Math.min(24, Math.min(x1 - x0, z1 - z0) / 2.0);
    }

    /** Distancia a la orilla: negativa adentro. */
    public double distancia(double x, double z) {
        double r = radio();
        double qx = Math.abs(x - (x0 + x1) / 2.0) - (x1 - x0) / 2.0 + r;
        double qz = Math.abs(z - (z0 + z1) / 2.0) - (z1 - z0) / 2.0 + r;
        return Math.min(Math.max(qx, qz), 0) + Math.sqrt(Math.max(qx, 0) * Math.max(qx, 0) + Math.max(qz, 0) * Math.max(qz, 0)) - r;
    }

    /** Hacia dónde queda afuera, en ese punto. */
    public Vec3 afuera(double x, double z) {
        double r = radio();
        double dx = x - (x0 + x1) / 2.0;
        double dz = z - (z0 + z1) / 2.0;
        double qx = Math.abs(dx) - (x1 - x0) / 2.0 + r;
        double qz = Math.abs(dz) - (z1 - z0) / 2.0 + r;
        double sx = dx < 0 ? -1 : 1;
        double sz = dz < 0 ? -1 : 1;
        if (qx > 0 && qz > 0) {
            double l = Math.sqrt(qx * qx + qz * qz);
            return new Vec3(sx * qx / l, 0, sz * qz / l);
        }
        return qx > qz ? new Vec3(sx, 0, 0) : new Vec3(0, 0, sz);
    }

    /** Un punto de la orilla y hacia dónde queda afuera. */
    public record Punto(double x, double z, double nx, double nz) {
    }

    /** Cuánto mide la vuelta completa. */
    public double largo() {
        double r = radio();
        return 2 * (x1 - x0 - 2 * r) + 2 * (z1 - z0 - 2 * r) + 2 * Math.PI * r;
    }

    /** El punto a esa distancia del inicio. Se avanza hacia la derecha de quien mira la pared desde afuera, para escribir en ella. */
    public Punto punto(double s) {
        double r = radio();
        double lx = x1 - x0 - 2 * r;
        double lz = z1 - z0 - 2 * r;
        double c = Math.PI * r / 2;
        double l = largo();
        s = (s % l + l) % l;
        if (s < lx) {
            return new Punto(x0 + r + s, z1, 0, 1);
        }
        s -= lx;
        if (s < c) {
            return esquina(x1 - r, z1 - r, r, s / c, 0, 1, 1, 0);
        }
        s -= c;
        if (s < lz) {
            return new Punto(x1, z1 - r - s, 1, 0);
        }
        s -= lz;
        if (s < c) {
            return esquina(x1 - r, z0 + r, r, s / c, 1, 0, 0, -1);
        }
        s -= c;
        if (s < lx) {
            return new Punto(x1 - r - s, z0, 0, -1);
        }
        s -= lx;
        if (s < c) {
            return esquina(x0 + r, z0 + r, r, s / c, 0, -1, -1, 0);
        }
        s -= c;
        if (s < lz) {
            return new Punto(x0, z0 + r + s, -1, 0);
        }
        s -= lz;
        return esquina(x0 + r, z1 - r, r, s / c, -1, 0, 0, 1);
    }

    private static Punto esquina(double cx, double cz, double r, double k, double ax, double az, double bx, double bz) {
        double a = k * Math.PI / 2;
        double nx = ax * Math.cos(a) + bx * Math.sin(a);
        double nz = az * Math.cos(a) + bz * Math.sin(a);
        return new Punto(cx + nx * r, cz + nz * r, nx, nz);
    }

    /** La parte de la orilla más cercana a ese punto. */
    public double donde(double x, double z) {
        double l = largo();
        double mejor = 0;
        double menor = Double.MAX_VALUE;
        for (double paso = l / 160, s = 0; s < l; s += paso) {
            double d = lejos(s, x, z);
            if (d < menor) {
                menor = d;
                mejor = s;
            }
        }
        for (double paso = l / 320; paso > 0.01; paso /= 2) {
            double a = lejos(mejor - paso, x, z);
            double b = lejos(mejor + paso, x, z);
            if (a < menor || b < menor) {
                mejor += a < b ? -paso : paso;
                menor = Math.min(a, b);
            }
        }
        return (mejor % l + l) % l;
    }

    private double lejos(double s, double x, double z) {
        Punto p = punto(s);
        return (p.x - x) * (p.x - x) + (p.z - z) * (p.z - z);
    }

    /** Recorta un paso para que no entre: se resbala por la orilla, como en una pared. Si ya estaba adentro no lo toca (lo saca el servidor). */
    public Vec3 frenar(Vec3 pos, Vec3 paso) {
        if (paso.x == 0 && paso.z == 0 || distancia(pos.x, pos.z) < 0) {
            return paso;
        }
        // un paso muy largo se revisa por partes, para no saltarse una zona chica
        int partes = Math.max(1, (int) Math.ceil(paso.horizontalDistance() / 0.5));
        double x = pos.x;
        double z = pos.z;
        for (int i = 0; i < partes; i++) {
            x += paso.x / partes;
            z += paso.z / partes;
            double d = distancia(x, z) - MARGEN;
            if (d < 0) {
                Vec3 n = afuera(x, z);
                x -= n.x * d;
                z -= n.z * d;
            }
        }
        double nx = x - pos.x;
        double nz = z - pos.z;
        return Math.abs(nx - paso.x) < 1e-9 && Math.abs(nz - paso.z) < 1e-9 ? paso : new Vec3(nx, paso.y, nz);
    }
}
