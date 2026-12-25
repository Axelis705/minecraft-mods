package com.axeliscore.combat.client;

import com.axeliscore.combat.Aviso;
import com.axeliscore.plat.client.CoreEntityRenderer;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Dibuja un {@link Aviso}: la figura entera clarita, lo que se va llenando más fuerte (de adentro hacia afuera; en las líneas, de la
 * punta de salida hacia el final), un borde brillante y un parpadeo al final. Siempre con luz completa (se ve de noche).
 */
public class AvisoRenderer extends CoreEntityRenderer<Aviso, AvisoRenderer.Snap> {
    public static final class Snap {
        int forma, color;
        float a, b, dir, p, edad;
        boolean encendido;
    }

    private static final int LUZ = 0xF000F0;

    public AvisoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    protected Snap snap(Aviso e, float pt) {
        Snap s = new Snap();
        s.forma = e.forma();
        s.color = e.colorArgb();
        s.a = e.a();
        s.b = e.b();
        s.dir = e.dir();
        s.edad = e.tickCount + pt;
        s.p = Math.min(1F, s.edad / Math.max(1, e.duracion()));
        s.encendido = e.estaEncendido();
        return s;
    }

    @Override
    protected void draw(Snap s, PoseStack ps, Draw d, int light) {
        if ((s.color >>> 24) == 0) {
            // aviso sin marca (Aviso.sinMarca): pega igual, pero no se dibuja nada en el suelo
            return;
        }
        VB vb = d.translucent(Draw.BLANCO);
        if (s.encendido) {
            encendido(s, vb, ps.last());
            return;
        }
        PoseStack.Pose pose = ps.last();
        int r = (s.color >> 16) & 255, g = (s.color >> 8) & 255, bl = s.color & 255;
        // al final parpadea más rápido
        float blink = s.p > 0.75F ? 0.75F + 0.25F * (float) Math.sin(s.edad * (1.2F + 2.5F * (s.p - 0.75F) * 4)) : 1F;
        int aBase = (int) (60 * blink), aLleno = (int) (110 * blink), aBorde = (int) (215 * blink);
        float y = 0.03F;
        double dirR = Math.toRadians(s.dir);
        switch (s.forma) {
            case Aviso.ANILLO -> {
                float in = s.b, out = s.a;
                anillo(vb, pose, y, in, out, 0, Math.PI * 2, r, g, bl, aBase);
                anillo(vb, pose, y + 0.002F, in, in + (out - in) * s.p, 0, Math.PI * 2, r, g, bl, aLleno);
                anillo(vb, pose, y + 0.004F, out - 0.09F, out, 0, Math.PI * 2, r, g, bl, aBorde);
                anillo(vb, pose, y + 0.004F, in, in + 0.09F, 0, Math.PI * 2, r, g, bl, aBorde);
            }
            case Aviso.CONO -> {
                double half = Math.toRadians(s.b);
                double a0 = dirR - half, a1 = dirR + half;
                anillo(vb, pose, y, 0, s.a, a0, a1, r, g, bl, aBase);
                anillo(vb, pose, y + 0.002F, 0, s.a * s.p, a0, a1, r, g, bl, aLleno);
                anillo(vb, pose, y + 0.004F, s.a - 0.09F, s.a, a0, a1, r, g, bl, aBorde);
                rayo(vb, pose, y + 0.004F, a0, s.a, r, g, bl, aBorde);
                rayo(vb, pose, y + 0.004F, a1, s.a, r, g, bl, aBorde);
            }
            case Aviso.LINEA -> {
                float w = s.b / 2;
                rect(vb, pose, y, dirR, 0, s.a, -w, w, r, g, bl, aBase);
                rect(vb, pose, y + 0.002F, dirR, 0, s.a * s.p, -w, w, r, g, bl, aLleno);
                marco(vb, pose, y + 0.004F, dirR, 0, s.a, -w, w, r, g, bl, aBorde);
            }
            case Aviso.CUADRO -> {
                rect(vb, pose, y, dirR, -s.b, s.b, -s.a, s.a, r, g, bl, aBase);
                rect(vb, pose, y + 0.002F, dirR, -s.b * s.p, s.b * s.p, -s.a * s.p, s.a * s.p, r, g, bl, aLleno);
                marco(vb, pose, y + 0.004F, dirR, -s.b, s.b, -s.a, s.a, r, g, bl, aBorde);
            }
            default -> {
                anillo(vb, pose, y, 0, s.a, 0, Math.PI * 2, r, g, bl, aBase);
                anillo(vb, pose, y + 0.002F, 0, s.a * s.p, 0, Math.PI * 2, r, g, bl, aLleno);
                anillo(vb, pose, y + 0.004F, s.a - 0.09F, s.a, 0, Math.PI * 2, r, g, bl, aBorde);
                if (s.p > 0.02F) {
                    float e = s.a * s.p;
                    anillo(vb, pose, y + 0.004F, Math.max(0, e - 0.05F), e, 0, Math.PI * 2, r, g, bl, Math.min(255, aBorde));
                }
            }
        }
    }

    // ------------------------------------------------------------------ la marca encendida (Aviso.encendido)

    /**
     * De abajo hacia arriba: el piso quemado (oscuro, para que el color no se lave con el del suelo), el color que se junta en la orilla,
     * lo que se va llenando con su frente brillante, el borde doble con runas que giran, y la cortina de luz.
     */
    private static void encendido(Snap s, VB vb, PoseStack.Pose p) {
        int r = (s.color >> 16) & 255, g = (s.color >> 8) & 255, b = s.color & 255, R = r + (255 - r) * 3 / 5, G = g + (255 - g) * 3 / 5, B = b + (255 - b) * 3 / 5;
        float entra = Math.min(1, s.edad / 4F), fin = s.p > 0.72F ? (s.p - 0.72F) / 0.28F : 0, late = 1 - fin * 0.35F * (0.5F + 0.5F * (float) Math.sin(s.edad * (1.3F + 1.4F * fin)));
        int quemado = (int) (105 * entra), orilla = (int) ((120 + 60 * fin) * entra * late), lleno = (int) (150 * late), borde = (int) (240 * entra * late);
        float y = 0.03F, alto = (0.35F + 0.75F * s.p) * entra;
        double dir = Math.toRadians(s.dir), gira = s.edad * 0.035;
        if (s.forma == Aviso.LINEA || s.forma == Aviso.CUADRO) {
            double f0 = s.forma == Aviso.LINEA ? 0 : -s.b, f1 = s.forma == Aviso.LINEA ? s.a : s.b, w = s.forma == Aviso.LINEA ? s.b / 2 : s.a, va = s.forma == Aviso.LINEA ? f1 * s.p : 0;
            rect(vb, p, y, dir, f0, f1, -w, w, 14, 6, 22, quemado);
            double franja = Math.min(w, 1.1);
            rectG(vb, p, y + 0.002F, dir, f0, f1, -w, -w + franja, r, g, b, orilla, 0);
            rectG(vb, p, y + 0.002F, dir, f0, f1, w, w - franja, r, g, b, orilla, 0);
            if (s.forma == Aviso.LINEA) {
                rect(vb, p, y + 0.003F, dir, 0, va, -w, w, r, g, b, lleno / 2);
                rect(vb, p, y + 0.005F, dir, Math.max(0, va - 0.25), va, -w, w, R, G, B, borde);
                // flechas que corren hacia donde va a pegar
                for (double q = (s.edad * 0.35) % 3; q < f1 - 0.8; q += 3) {
                    int k = (int) (borde * 0.55 * Math.min(1, Math.min(q, f1 - q) / 2 + 0.2));
                    flecha(vb, p, y + 0.004F, dir, q, w * 0.55, R, G, B, k);
                }
            } else {
                rect(vb, p, y + 0.003F, dir, f0 * s.p, f1 * s.p, -w * s.p, w * s.p, r, g, b, lleno / 2);
            }
            double t = 0.13, u = 0.42;
            rect(vb, p, y + 0.006F, dir, f0, f1, -w, -w + t, R, G, B, borde);
            rect(vb, p, y + 0.006F, dir, f0, f1, w - t, w, R, G, B, borde);
            rect(vb, p, y + 0.006F, dir, f0, f1, -w + u, -w + u + 0.06, r, g, b, borde);
            rect(vb, p, y + 0.006F, dir, f0, f1, w - u - 0.06, w - u, r, g, b, borde);
            rect(vb, p, y + 0.006F, dir, f0, f0 + t, -w, w, R, G, B, borde);
            rect(vb, p, y + 0.006F, dir, f1 - t, f1, -w, w, R, G, B, borde);
            pared(vb, p, dir, f0, -w, f1, -w, alto, r, g, b, borde / 2);
            pared(vb, p, dir, f0, w, f1, w, alto, r, g, b, borde / 2);
            pared(vb, p, dir, f1, -w, f1, w, alto, r, g, b, borde / 2);
            return;
        }
        boolean cono = s.forma == Aviso.CONO;
        double a0 = cono ? dir - Math.toRadians(s.b) : 0, a1 = cono ? dir + Math.toRadians(s.b) : Math.PI * 2, in = s.forma == Aviso.ANILLO ? s.b : 0, out = s.a, ancho = out - in, franja = Math.min(ancho, Math.max(0.6, ancho * 0.45)), va = in + ancho * s.p;
        anillo(vb, p, y, in, out, a0, a1, 14, 6, 22, quemado);
        anilloG(vb, p, y + 0.002F, out - franja, out, a0, a1, r, g, b, 0, orilla);
        if (in > 0) {
            anilloG(vb, p, y + 0.002F, in, in + franja, a0, a1, r, g, b, orilla, 0);
        }
        anilloG(vb, p, y + 0.003F, in, va, a0, a1, r, g, b, lleno / 6, lleno);
        double frente = Math.min(0.22, ancho * 0.12);
        anillo(vb, p, y + 0.005F, Math.max(in, va - frente), va, a0, a1, R, G, B, borde);
        double t = Math.min(0.13, out * 0.07), u = Math.min(0.55, out * 0.24);
        anillo(vb, p, y + 0.006F, out - t, out, a0, a1, R, G, B, borde);
        anillo(vb, p, y + 0.006F, out - u - t * 0.5, out - u, a0, a1, r, g, b, borde);
        // las runas, entre las dos líneas
        double largo = u - t * 2.2, arco = a1 - a0;
        int n = Math.max(6, (int) Math.round(arco * out / (largo * 1.9 + 0.12)));
        for (int i = 0; i < n; i++) {
            double c = cono ? a0 + arco * ((i + 0.5) / n) : a0 + arco * i / n + gira * (3 / Math.max(1.5, out));
            runa(vb, p, y + 0.006F, c, out - u + t * 0.6, largo * 0.92, i * 7 + (int) (out * 10), r, g, b, borde);
        }
        faldon(vb, p, out, a0, a1, alto, r, g, b, borde / 2);
        if (in > 0) {
            anillo(vb, p, y + 0.006F, in, in + t, a0, a1, R, G, B, borde);
            faldon(vb, p, in, a0, a1, alto * 0.6F, r, g, b, borde / 2);
        }
        if (cono) {
            for (int k = 0; k < 2; k++) {
                double c = k == 0 ? a0 : a1, f = Math.min(out, 1.4), lado = k == 0 ? 1 : -1;
                rayo(vb, p, y + 0.006F, c, out, R, G, B, borde);
                // un poco de luz hacia adentro, para que se lea el filo
                v(vb, p, 0, y + 0.004F, 0, r, g, b, orilla);
                v(vb, p, px(c, out), y + 0.004F, pz(c, out), r, g, b, orilla);
                double c2 = c + lado * f / out;
                v(vb, p, px(c2, out), y + 0.004F, pz(c2, out), r, g, b, 0);
                v(vb, p, px(c2, 0.01), y + 0.004F, pz(c2, 0.01), r, g, b, 0);
                v(vb, p, 0, 0, 0, r, g, b, borde / 3);
                v(vb, p, px(c, out), 0, pz(c, out), r, g, b, borde / 2);
                v(vb, p, px(c, out), alto, pz(c, out), r, g, b, 0);
                v(vb, p, 0, alto * 0.4F, 0, r, g, b, 0);
            }
        }
    }

    /** Las letras: palitos de 3 × 3 (un bit por cuadrito), siempre las mismas. */
    private static final int[] RUNAS = {0b111_010_010, 0b101_111_001, 0b110_011_110, 0b010_111_101, 0b100_111_011, 0b011_010_110, 0b101_010_101, 0b111_100_110};

    private static void runa(VB vb, PoseStack.Pose p, float y, double ang, double desde, double tam, int cual, int r, int g, int b, int a) {
        int bits = RUNAS[Math.floorMod(cual, RUNAS.length)];
        double q = tam / 3;
        for (int i = 0; i < 9; i++) {
            if ((bits >> i & 1) != 0) {
                rect(vb, p, y, ang, desde + i / 3 * q, desde + (i / 3 + 1) * q, (i % 3 - 1.5) * q, (i % 3 - 0.5) * q, r, g, b, a);
            }
        }
    }

    private static void flecha(VB vb, PoseStack.Pose p, float y, double dir, double f, double w, int r, int g, int b, int a) {
        double fx = -Math.sin(dir), fz = Math.cos(dir), sx = Math.cos(dir), sz = Math.sin(dir);
        for (int k = -1; k <= 1; k += 2) {
            v(vb, p, (float) (fx * (f + 0.8)), y, (float) (fz * (f + 0.8)), r, g, b, a);
            v(vb, p, (float) (fx * (f + 0.4)), y, (float) (fz * (f + 0.4)), r, g, b, a);
            v(vb, p, (float) (fx * (f - 0.4) + sx * w * k), y, (float) (fz * (f - 0.4) + sz * w * k), r, g, b, 0);
            v(vb, p, (float) (fx * f + sx * w * k), y, (float) (fz * f + sz * w * k), r, g, b, 0);
        }
    }

    /** Un pedazo de anillo que cambia de fuerza de adentro ({@code aA}) hacia afuera ({@code aB}). */
    private static void anilloG(VB vb, PoseStack.Pose p, float y, double r0, double r1, double a0, double a1, int r, int g, int b, int aA, int aB) {
        if (r1 <= r0 + 0.001) {
            return;
        }
        int n = trozos(r1, a1 - a0);
        for (int i = 0; i < n; i++) {
            double t0 = a0 + (a1 - a0) * i / n, t1 = a0 + (a1 - a0) * (i + 1) / n;
            v(vb, p, px(t0, r0), y, pz(t0, r0), r, g, b, aA);
            v(vb, p, px(t0, r1), y, pz(t0, r1), r, g, b, aB);
            v(vb, p, px(t1, r1), y, pz(t1, r1), r, g, b, aB);
            v(vb, p, px(t1, r0), y, pz(t1, r0), r, g, b, aA);
        }
    }

    /** La cortina de luz que sube de un borde redondo y se apaga arriba. */
    private static void faldon(VB vb, PoseStack.Pose p, double rad, double a0, double a1, float alto, int r, int g, int b, int a) {
        int n = trozos(rad, a1 - a0);
        for (int i = 0; i < n; i++) {
            double t0 = a0 + (a1 - a0) * i / n, t1 = a0 + (a1 - a0) * (i + 1) / n;
            v(vb, p, px(t0, rad), 0, pz(t0, rad), r, g, b, a);
            v(vb, p, px(t1, rad), 0, pz(t1, rad), r, g, b, a);
            v(vb, p, px(t1, rad), alto, pz(t1, rad), r, g, b, 0);
            v(vb, p, px(t0, rad), alto, pz(t0, rad), r, g, b, 0);
        }
    }

    /** Lo mismo en un borde recto, entre dos puntos (adelante, de lado). */
    private static void pared(VB vb, PoseStack.Pose p, double dir, double f0, double s0, double f1, double s1, float alto, int r, int g, int b, int a) {
        double fx = -Math.sin(dir), fz = Math.cos(dir), sx = Math.cos(dir), sz = Math.sin(dir);
        float x0 = (float) (fx * f0 + sx * s0), z0 = (float) (fz * f0 + sz * s0), x1 = (float) (fx * f1 + sx * s1), z1 = (float) (fz * f1 + sz * s1);
        v(vb, p, x0, 0, z0, r, g, b, a);
        v(vb, p, x1, 0, z1, r, g, b, a);
        v(vb, p, x1, alto, z1, r, g, b, 0);
        v(vb, p, x0, alto, z0, r, g, b, 0);
    }

    /** Rectángulo que se apaga de un lado ({@code s0}) al otro ({@code s1}). */
    private static void rectG(VB vb, PoseStack.Pose p, float y, double dir, double f0, double f1, double s0, double s1, int r, int g, int b, int a0, int a1) {
        double fx = -Math.sin(dir), fz = Math.cos(dir), sx = Math.cos(dir), sz = Math.sin(dir);
        v(vb, p, (float) (fx * f0 + sx * s0), y, (float) (fz * f0 + sz * s0), r, g, b, a0);
        v(vb, p, (float) (fx * f0 + sx * s1), y, (float) (fz * f0 + sz * s1), r, g, b, a1);
        v(vb, p, (float) (fx * f1 + sx * s1), y, (float) (fz * f1 + sz * s1), r, g, b, a1);
        v(vb, p, (float) (fx * f1 + sx * s0), y, (float) (fz * f1 + sz * s0), r, g, b, a0);
    }

    private static int trozos(double r1, double arco) {
        return (int) Math.max(6, Math.min(96, Math.abs(arco) / (Math.PI * 2) * (24 + r1 * 8)));
    }

    // ------------------------------------------------------------------ las figuras

    /** Punto del suelo a distancia {@code rad} con ángulo {@code ang} (0 = sur, como el giro de Minecraft). */
    private static float px(double ang, double rad) {
        return (float) (-Math.sin(ang) * rad);
    }

    private static float pz(double ang, double rad) {
        return (float) (Math.cos(ang) * rad);
    }

    private static void v(VB vb, PoseStack.Pose p, float x, float y, float z, int r, int g, int b, int a) {
        vb.v(p, x, y, z, r, g, b, a, 0.5F, 0.5F, OverlayTexture.NO_OVERLAY, LUZ, 0, 1, 0);
    }

    /** Parte de un anillo entre dos radios y dos ángulos (en pedacitos). */
    private static void anillo(VB vb, PoseStack.Pose p, float y, double r0, double r1, double a0, double a1, int r, int g, int b, int a) {
        if (r1 <= r0 + 0.001 || a <= 0) {
            return;
        }
        int n = trozos(r1, a1 - a0);
        for (int i = 0; i < n; i++) {
            double t0 = a0 + (a1 - a0) * i / n, t1 = a0 + (a1 - a0) * (i + 1) / n;
            v(vb, p, px(t0, r0), y, pz(t0, r0), r, g, b, a);
            v(vb, p, px(t0, r1), y, pz(t0, r1), r, g, b, a);
            v(vb, p, px(t1, r1), y, pz(t1, r1), r, g, b, a);
            v(vb, p, px(t1, r0), y, pz(t1, r0), r, g, b, a);
        }
    }

    /** Borde recto de un cono. */
    private static void rayo(VB vb, PoseStack.Pose p, float y, double ang, double len, int r, int g, int b, int a) {
        double w = 0.045;
        double sx = Math.cos(ang) * w, sz = Math.sin(ang) * w;
        float ex = px(ang, len), ez = pz(ang, len);
        v(vb, p, (float) -sx, y, (float) -sz, r, g, b, a);
        v(vb, p, (float) sx, y, (float) sz, r, g, b, a);
        v(vb, p, (float) (ex + sx), y, (float) (ez + sz), r, g, b, a);
        v(vb, p, (float) (ex - sx), y, (float) (ez - sz), r, g, b, a);
    }

    /** Rectángulo en las coordenadas de la figura: {@code f} hacia adelante (el giro) y {@code s} de lado. */
    private static void rect(VB vb, PoseStack.Pose p, float y, double dir, double f0, double f1, double s0, double s1, int r, int g, int b, int a) {
        if (f1 <= f0 + 0.001 || a <= 0) {
            return;
        }
        double fx = -Math.sin(dir), fz = Math.cos(dir), sx = Math.cos(dir), sz = Math.sin(dir);
        v(vb, p, (float) (fx * f0 + sx * s0), y, (float) (fz * f0 + sz * s0), r, g, b, a);
        v(vb, p, (float) (fx * f0 + sx * s1), y, (float) (fz * f0 + sz * s1), r, g, b, a);
        v(vb, p, (float) (fx * f1 + sx * s1), y, (float) (fz * f1 + sz * s1), r, g, b, a);
        v(vb, p, (float) (fx * f1 + sx * s0), y, (float) (fz * f1 + sz * s0), r, g, b, a);
    }

    private static void marco(VB vb, PoseStack.Pose p, float y, double dir, double f0, double f1, double s0, double s1, int r, int g, int b, int a) {
        double t = 0.09;
        rect(vb, p, y, dir, f0, f1, s0, s0 + t, r, g, b, a);
        rect(vb, p, y, dir, f0, f1, s1 - t, s1, r, g, b, a);
        rect(vb, p, y, dir, f0, f0 + t, s0, s1, r, g, b, a);
        rect(vb, p, y, dir, f1 - t, f1, s0, s1, r, g, b, a);
    }
}
