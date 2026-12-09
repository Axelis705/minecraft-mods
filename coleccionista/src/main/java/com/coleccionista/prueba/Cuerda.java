package com.coleccionista.prueba;

import java.util.ArrayList;
import java.util.List;

/**
 * Una cuerda (cadena) entre dos personas que se enreda en los postes (vista desde arriba, en x/z). Si uno pasa por un lado de un poste y el
 * otro por el otro, la cuerda se queda doblada en el poste (un pivote) y deja de alcanzar: tienen que regresar por el mismo lado para
 * soltarla.
 * <p>
 * (9-dic-2026, Axelis: "cuando se enreda en un poste no se enreda bien, haz bien la física") Cada doblez lleva la cuenta de cuánto ha
 * dado la vuelta la cadena alrededor de su poste ({@link Pivote#ang}, en radianes): si alguien rodea el poste, la vuelta sigue creciendo
 * (media vuelta, una vuelta, dos...) y solo se suelta cuando la desenreda por el mismo camino. Antes, al pasar de media vuelta la cadena
 * se soltaba sola. Los postes tienen grueso ({@link #RADIO}): cada vuelta gasta cadena (2·π·radio) y se dibuja alrededor del poste.
 * <p>
 * Funciona igual en el servidor (manda los pivotes) y en el cliente (dibuja la cadena y frena al jugador). No usa nada de Minecraft:
 * se puede probar sola ({@link #main}).
 */
public final class Cuerda {
    /** El radio de un poste para la cadena (el poste mide 7/16 de ancho; la cadena va pegada por fuera). */
    public static final double RADIO = 0.3;

    /** Un doblez de la cadena alrededor de un poste; {@code giro} es hacia dónde da la vuelta (+1 / -1) y {@code ang} cuánto (radianes). */
    public static final class Pivote {
        public final double x, z;
        public final int giro;
        public double ang;

        public Pivote(double x, double z, int giro) {
            this(x, z, giro, 0);
        }

        public Pivote(double x, double z, int giro, double ang) {
            this.x = x;
            this.z = z;
            this.giro = giro;
            this.ang = ang;
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        public int giro() {
            return giro;
        }

        public double ang() {
            return ang;
        }
    }

    /** Los dobleces, del extremo A al extremo B. */
    public final List<Pivote> pivotes = new ArrayList<>();

    /** El "giro" de la vuelta P → C → Q (producto cruz en x/z). */
    static double cruz(double px, double pz, double cx, double cz, double qx, double qz) {
        return (cx - px) * (qz - cz) - (cz - pz) * (qx - cx);
    }

    /** El ángulo con signo (en x/z) para ir de la dirección (ax, az) a la (bx, bz), entre -π y π. */
    static double angulo(double ax, double az, double bx, double bz) {
        return Math.atan2(ax * bz - az * bx, ax * bx + az * bz);
    }

    /** Distancia del punto C al segmento P-Q. */
    static double distSeg(double px, double pz, double qx, double qz, double cx, double cz) {
        double dx = qx - px, dz = qz - pz;
        double l2 = dx * dx + dz * dz;
        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((cx - px) * dx + (cz - pz) * dz) / l2));
        double x = px + t * dx, z = pz + t * dz;
        return Math.hypot(cx - x, cz - z);
    }

    private double ultAx = Double.NaN, ultAz, ultBx, ultBz;

    /**
     * Pone la cadena al día con los extremos nuevos. {@code postes}: centros {x, z} de los postes donde se puede enredar. Se enreda cuando
     * un tramo "barre" un poste (el poste pasa de un lado de la cadena al otro); la vuelta de cada doblez sigue al extremo que se mueve y se
     * suelta cuando la vuelta regresa a cero (la cadena quedó derecha otra vez). {@code radio} ya no se usa (es {@link #RADIO}).
     */
    public void actualizar(double ax, double az, double bx, double bz, List<double[]> postes, double radio) {
        if (Double.isNaN(ultAx) || Math.hypot(ax - ultAx, az - ultAz) > 3 || Math.hypot(bx - ultBx, bz - ultBz) > 3) {
            // la primera vez, o si alguien se teletransportó: la cadena empieza derecha
            pivotes.clear();
            ultAx = ax;
            ultAz = az;
            ultBx = bx;
            ultBz = bz;
            return;
        }
        // en pasitos (si alguien se movió mucho de un tick a otro, no se brinca ningún poste)
        double pasoA = Math.hypot(ax - ultAx, az - ultAz), pasoB = Math.hypot(bx - ultBx, bz - ultBz);
        int n = Math.max(1, (int) Math.ceil(Math.max(pasoA, pasoB) / 0.25));
        double a0x = ultAx, a0z = ultAz, b0x = ultBx, b0z = ultBz;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double nax = a0x + (ax - a0x) * t, naz = a0z + (az - a0z) * t;
            mover(true, ultAx, ultAz, nax, naz, postes);
            ultAx = nax;
            ultAz = naz;
            double nbx = b0x + (bx - b0x) * t, nbz = b0z + (bz - b0z) * t;
            mover(false, ultBx, ultBz, nbx, nbz, postes);
            ultBx = nbx;
            ultBz = nbz;
        }
        while (pivotes.size() > 12) {
            pivotes.remove(pivotes.size() / 2);
        }
    }

    /** Un extremo se mueve de (ox, oz) a (nx, nz): la vuelta del doblez de junto, lo que se suelta y lo que se enreda. */
    private void mover(boolean esA, double ox, double oz, double nx, double nz, List<double[]> postes) {
        // 1) la vuelta del doblez de junto sigue al extremo; si regresa a cero (o menos), se suelta (y se revisa el siguiente)
        List<double[]> sueltos = new ArrayList<>();
        for (int n = 0; n < 16 && !pivotes.isEmpty(); n++) {
            int i = esA ? 0 : pivotes.size() - 1;
            Pivote pv = pivotes.get(i);
            double d = angulo(ox - pv.x, oz - pv.z, nx - pv.x, nz - pv.z);
            if (Math.hypot(nx - pv.x, nz - pv.z) < 1e-6 || Math.hypot(ox - pv.x, oz - pv.z) < 1e-6) {
                d = 0;
            }
            // del lado de B la vuelta crece con el giro del extremo; del lado de A, al revés
            pv.ang += pv.giro * (esA ? -d : d);
            if (pv.ang <= 0) {
                pivotes.remove(i);
                sueltos.add(new double[] {pv.x, pv.z});
                // el resto del movimiento se cuenta contra el doblez que sigue (desde donde quedó derecho)
                continue;
            }
            break;
        }
        // 2) los postes que barrió el tramo del extremo (del doblez de junto, o del otro extremo, al extremo)
        for (int n = 0; n < 4; n++) {
            double[] f = fijo(esA);
            double[] mejor = null;
            double md = Double.MAX_VALUE;
            for (double[] c : postes) {
                if (Math.hypot(c[0] - f[0], c[1] - f[1]) < 0.05 || cerca(sueltos, c)) {
                    // (el poste que se acaba de soltar no se vuelve a enredar con el mismo movimiento: al soltarse la cadena "lo cruza")
                    continue;
                }
                double s0 = cruz(f[0], f[1], c[0], c[1], ox, oz), s1 = cruz(f[0], f[1], c[0], c[1], nx, nz);
                if (s0 == 0 || Math.signum(s0) == Math.signum(s1)) {
                    continue;
                }
                // el poste tiene que quedar en lo que barrió el tramo: delante del punto fijo y no más lejos que el extremo
                double df = Math.hypot(c[0] - f[0], c[1] - f[1]);
                double dir0 = (c[0] - f[0]) * (ox - f[0]) + (c[1] - f[1]) * (oz - f[1]);
                double dir1 = (c[0] - f[0]) * (nx - f[0]) + (c[1] - f[1]) * (nz - f[1]);
                if (dir0 <= 0 && dir1 <= 0 || df > Math.max(Math.hypot(ox - f[0], oz - f[1]), Math.hypot(nx - f[0], nz - f[1]))) {
                    continue;
                }
                if (df < md) {
                    md = df;
                    mejor = c;
                }
            }
            if (mejor == null) {
                break;
            }
            // hacia dónde se dobla (en el sentido A -> B): sale del lado en el que estaba el extremo antes de barrer el poste
            int s0 = (int) Math.signum(cruz(f[0], f[1], mejor[0], mejor[1], ox, oz));
            int g = esA ? s0 : -s0;
            g = g == 0 ? 1 : g;
            // la vuelta con la que nace: lo que ya dobló el extremo después de cruzar
            double din = esA ? angulo(mejor[0] - nx, mejor[1] - nz, f[0] - mejor[0], f[1] - mejor[1])
                    : angulo(mejor[0] - f[0], mejor[1] - f[1], nx - mejor[0], nz - mejor[1]);
            Pivote pv = new Pivote(mejor[0], mejor[1], g, Math.max(1e-4, g * din));
            if (esA) {
                pivotes.add(0, pv);
            } else {
                pivotes.add(pv);
            }
            // lo que falta del movimiento se revisa contra el doblez nuevo
            ox = mejor[0] + (ox - mejor[0]) * 0.999;
            oz = mejor[1] + (oz - mejor[1]) * 0.999;
        }
    }

    private static boolean cerca(List<double[]> l, double[] c) {
        for (double[] q : l) {
            if (Math.hypot(q[0] - c[0], q[1] - c[1]) < 0.05) {
                return true;
            }
        }
        return false;
    }

    /** El punto fijo del tramo del extremo (el doblez más cercano o el otro extremo). */
    private double[] fijo(boolean esA) {
        if (pivotes.isEmpty()) {
            return esA ? new double[] {ultBx, ultBz} : new double[] {ultAx, ultAz};
        }
        Pivote p = esA ? pivotes.get(0) : pivotes.get(pivotes.size() - 1);
        return new double[] {p.x, p.z};
    }

    /** El largo de la cadena pasando por todos los dobleces (con lo que gasta al dar vuelta en cada poste). */
    public double largo(double ax, double az, double bx, double bz) {
        double l = 0, x = ax, z = az;
        for (Pivote p : pivotes) {
            l += Math.hypot(p.x - x, p.z - z) + RADIO * Math.max(0, p.ang);
            x = p.x;
            z = p.z;
        }
        return l + Math.hypot(bx - x, bz - z);
    }

    /**
     * Para el extremo A: el punto al que está "atado" (el primer doblez o el otro extremo) y cuánto se puede alejar de él sin pasarse del
     * largo máximo. Devuelve {x, z, radio}.
     */
    public double[] anclaDeA(double ax, double az, double bx, double bz, double max) {
        double total = largo(ax, az, bx, bz);
        double x = pivotes.isEmpty() ? bx : pivotes.get(0).x, z = pivotes.isEmpty() ? bz : pivotes.get(0).z;
        double propio = Math.hypot(x - ax, z - az);
        return new double[] {x, z, Math.max(RADIO + 0.25, max - (total - propio))};
    }

    /** Lo mismo para el extremo B. */
    public double[] anclaDeB(double ax, double az, double bx, double bz, double max) {
        double total = largo(ax, az, bx, bz);
        double x = pivotes.isEmpty() ? ax : pivotes.get(pivotes.size() - 1).x, z = pivotes.isEmpty() ? az : pivotes.get(pivotes.size() - 1).z;
        double propio = Math.hypot(x - bx, z - bz);
        return new double[] {x, z, Math.max(RADIO + 0.25, max - (total - propio))};
    }

    /**
     * Prueba sin Minecraft: dos personas rodean un poste por lados distintos y la cadena se dobla; al regresar, se suelta. Una da la vuelta
     * completa al poste (y otra más): la cadena sigue enredada y gasta largo; al desenredar por el mismo camino, se suelta.
     */
    public static void main(String[] a) {
        Cuerda c = new Cuerda();
        List<double[]> postes = List.of(new double[] {0, 0});
        // A en (-2, -1) y B en (-2, 1): la cadena pasa al oeste del poste, sin tocarlo
        c.actualizar(-2, -1, -2, 1, postes, 0.4);
        c.actualizar(-2, -1, -2, 1, postes, 0.4);
        check(c.pivotes.isEmpty(), "sin dobleces al principio");
        // B camina al este por el norte del poste (z = 1) hasta (2, 1): la cadena A-B cruza el poste y se dobla
        for (double x = -2; x <= 2; x += 0.25) {
            c.actualizar(-2, -1, x, 1, postes, 0.4);
        }
        // A camina al este por el sur (z = -1) hasta (2, -1): la cadena queda enredada en el poste
        for (double x = -2; x <= 2; x += 0.25) {
            c.actualizar(x, -1, 2, 1, postes, 0.4);
        }
        check(c.pivotes.size() == 1, "se dobló en el poste (" + c.pivotes.size() + ")");
        double l = c.largo(2, -1, 2, 1);
        check(l > 4, "el largo pasa por el poste: " + l);
        check(c.pivotes.get(0).ang > 2.0 && c.pivotes.get(0).ang < 3.2, "casi media vuelta: " + c.pivotes.get(0).ang);
        // A regresa por el mismo lado: se suelta
        for (double x = 2; x >= -2; x -= 0.25) {
            c.actualizar(x, -1, 2, 1, postes, 0.4);
        }
        c.actualizar(-2, -0.5, 2, 1, postes, 0.4);
        check(c.pivotes.isEmpty(), "al regresar por el mismo lado se soltó (" + c.pivotes.size() + ")");

        // B le da vuelta y media al poste (A quieto): la vuelta crece pasando de media (antes se soltaba sola ahí)
        Cuerda v = new Cuerda();
        v.actualizar(-3, 0, -1.2, 0.01, postes, 0.4);
        v.actualizar(-3, 0, -1.2, 0.01, postes, 0.4);
        double ang0 = Math.atan2(0.01, -1.2);
        int pasos = 120;
        double total = Math.PI * 3;
        for (int i = 1; i <= pasos; i++) {
            double g = ang0 - total * i / pasos;
            v.actualizar(-3, 0, Math.cos(g) * 1.2, Math.sin(g) * 1.2, postes, 0.4);
        }
        check(v.pivotes.size() == 1, "dando vueltas: un solo doblez (" + v.pivotes.size() + ")");
        check(v.pivotes.get(0).ang > Math.PI * 1.6, "la vuelta pasa de media (sigue enredada): " + v.pivotes.get(0).ang);
        double gastado = v.largo(-3, 0, Math.cos(ang0 - total) * 1.2, Math.sin(ang0 - total) * 1.2);
        check(gastado > 3 + 1.2, "las vueltas gastan cadena: " + gastado);
        // y de regreso por el mismo camino: se desenreda
        for (int i = pasos - 1; i >= 0; i--) {
            double g = ang0 - total * i / pasos;
            v.actualizar(-3, 0, Math.cos(g) * 1.2, Math.sin(g) * 1.2, postes, 0.4);
        }
        v.actualizar(-3, 0, -1.2, 0.3, postes, 0.4);
        check(v.pivotes.isEmpty(), "desenredada por el mismo camino (" + v.pivotes.size() + ")");

        // dos postes en "S": B rodea el primero por arriba y el segundo por abajo (dos dobleces, cada uno a su lado) y luego regresa
        Cuerda d = new Cuerda();
        List<double[]> dos = List.of(new double[] {0, 0}, new double[] {3, -1});
        d.actualizar(-2, -1, -2, 1, dos, 0.4);
        double[][] ruta = {{-2, 1}, {2.5, 1}, {2.5, -2}, {8, -2}};
        double bx0 = -2, bz0 = 1;
        for (double[] r : ruta) {
            for (int i = 1; i <= 20; i++) {
                double bx = bx0 + (r[0] - bx0) * i / 20, bz = bz0 + (r[1] - bz0) * i / 20;
                d.actualizar(-2, -1, bx, bz, dos, 0.4);
            }
            bx0 = r[0];
            bz0 = r[1];
        }
        check(d.pivotes.size() == 2 && d.pivotes.get(0).giro != d.pivotes.get(1).giro, "en S entre dos postes: dos dobleces, uno a cada lado ("
                + d.pivotes.size() + ")");
        for (int k = ruta.length - 2; k >= 0; k--) {
            double[] r = ruta[k];
            for (int i = 1; i <= 20; i++) {
                double bx = bx0 + (r[0] - bx0) * i / 20, bz = bz0 + (r[1] - bz0) * i / 20;
                d.actualizar(-2, -1, bx, bz, dos, 0.4);
            }
            bx0 = r[0];
            bz0 = r[1];
        }
        check(d.pivotes.isEmpty(), "regresando por el mismo camino se suelta todo (" + d.pivotes.size() + ")");
        // B pasa por arriba del primer poste y luego sube: la cadena queda derecha otra vez y se suelta sola (ya no toca el poste)
        Cuerda u = new Cuerda();
        u.actualizar(-2, -1, -2, 1, postes, 0.4);
        for (double x = -2; x <= 3; x += 0.25) {
            u.actualizar(-2, -1, x, 1, postes, 0.4);
        }
        check(u.pivotes.size() == 1, "pasando por arriba del poste se atora (" + u.pivotes.size() + ")");
        for (double z = 1; z <= 4; z += 0.25) {
            u.actualizar(-2, -1, 3, z, postes, 0.4);
        }
        check(u.pivotes.isEmpty(), "al subir, la cadena ya no toca el poste y se suelta (" + u.pivotes.size() + ")");

        // los dos caminan juntos hacia adelante, uno de cada lado del poste: la cadena se atora en el poste
        Cuerda j = new Cuerda();
        j.actualizar(-1, -2, 1, -2, postes, 0.4);
        for (double z = -2; z <= 2; z += 0.2) {
            j.actualizar(-1, z, 1, z, postes, 0.4);
        }
        check(j.pivotes.size() == 1, "caminando juntos, uno de cada lado: se atora (" + j.pivotes.size() + ")");
        // un salto grande de un tick (lag): no se brinca el poste
        Cuerda k = new Cuerda();
        k.actualizar(-2, 0, -2, 2, postes, 0.4);
        k.actualizar(-2, 0, -2, 2, postes, 0.4);
        k.actualizar(-2, 0, 2.5, 2, postes, 0.4);
        k.actualizar(-2, 0, 2.5, -0.8, postes, 0.4);
        check(k.pivotes.size() == 1, "con un movimiento grande de golpe también se enreda (" + k.pivotes.size() + ")");
        System.out.println("CUERDA_OK");
    }

    private static void check(boolean ok, String m) {
        if (!ok) {
            throw new AssertionError(m);
        }
        System.out.println("ok: " + m);
    }
}
