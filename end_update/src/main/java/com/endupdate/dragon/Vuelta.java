package com.endupdate.dragon;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * La cuenta de una cadena que rodea una torre redonda. Un extremo lo trae el jugador y el otro el dragón: se sigue cuántas vueltas le ha
 * dado uno respecto al otro, y con eso sale por dónde toca la torre, cuánto la abraza y por dónde se despega. Es la misma cuenta en el
 * servidor (que decide cuándo ya se enredó) y en el dibujo.
 */
public final class Vuelta {
    /** Centro y radio de la torre (el radio ya con la cadena encima). */
    public final double x, z, r;
    /** Cuánto ha girado el jugador respecto al dragón alrededor de la torre, en radianes y con signo. */
    public double giro;
    private double antesA, antesB;

    public Vuelta(double x, double z, double r) {
        this.x = x;
        this.z = z;
        this.r = r;
    }

    private double angulo(Vec3 p) {
        return Math.atan2(p.z - z, p.x - x);
    }

    private static double corto(double a) {
        a = a % (Math.PI * 2);
        return a > Math.PI ? a - Math.PI * 2 : a < -Math.PI ? a + Math.PI * 2 : a;
    }

    /** Cuánto se abre la recta que va de un punto hasta tocar la torre. */
    private double abre(Vec3 p) {
        return Math.acos(Mth.clamp(r / Math.max(r, Math.hypot(p.x - x, p.z - z)), -1, 1));
    }

    /** ¿La recta entre los dos pasa por encima de la torre? (la cadena la está tocando) */
    public boolean toca(Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z, l = dx * dx + dz * dz;
        double k = l < 1.0E-6 ? 0 : Mth.clamp(((x - a.x) * dx + (z - a.z) * dz) / l, 0, 1);
        return Math.hypot(a.x + dx * k - x, a.z + dz * k - z) < r;
    }

    /** Empieza a contar (la cadena acaba de tocar la torre). */
    public Vuelta empezar(Vec3 a, Vec3 b) {
        antesA = angulo(a);
        antesB = angulo(b);
        giro = corto(antesA - antesB);
        return this;
    }

    /** Un tick más: cada extremo se movió un poco. */
    public void seguir(Vec3 a, Vec3 b) {
        double na = angulo(a), nb = angulo(b);
        giro += corto(na - antesA) - corto(nb - antesB);
        antesA = na;
        antesB = nb;
    }

    /** Cuántos radianes de torre abraza la cadena (negativo: ya se despegó). */
    public double abraza(Vec3 a, Vec3 b) {
        return Math.abs(giro) - abre(a) - abre(b);
    }

    /** (Dibujo) La misma vuelta con los extremos de este cuadro: el giro que mejor se parece al que dijo el servidor. */
    public Vuelta alDibujar(Vec3 a, Vec3 b, double delServidor) {
        double g = angulo(a) - angulo(b);
        giro = g + Math.round((delServidor - g) / (Math.PI * 2)) * Math.PI * 2;
        return this;
    }

    /** Por dónde pasa la cadena: del dragón (b) a la torre, alrededor, y a la mano del jugador (a). */
    public List<Vec3> camino(Vec3 a, Vec3 b) {
        List<Vec3> l = new ArrayList<>();
        double arco = abraza(a, b);
        l.add(b);
        if (arco > 0.02) {
            double s = Math.signum(giro), ga = angulo(a) - s * abre(a), gb = angulo(b) + s * abre(b);
            // de gb a ga, girando hacia s
            double largoB = Math.sqrt(Math.max(0, sq(b.x - x) + sq(b.z - z) - r * r)), largoA = Math.sqrt(Math.max(0, sq(a.x - x) + sq(a.z - z) - r * r)), todo = largoB + arco * r + largoA;
            int n = Math.max(4, (int) (arco * 7));
            for (int i = 0; i <= n; i++) {
                double k = i / (double) n, g = gb + s * arco * k, hecho = (largoB + arco * r * k) / todo;
                // pegada a la torre va bajando en espiral: cada vuelta queda debajo de la otra
                l.add(new Vec3(x + Math.cos(g) * r, Mth.lerp(baja(hecho), b.y, a.y), z + Math.sin(g) * r));
            }
        }
        l.add(a);
        return l;
    }

    /** Del dragón baja rápido; alrededor de la torre se acuesta. */
    private static double baja(double k) {
        return 1 - (1 - k) * (1 - k) * (1 - 0.35 * k);
    }

    private static double sq(double v) {
        return v * v;
    }
}
