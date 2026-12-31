package com.cajitamusical.client;

import com.cajitamusical.Ilusion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

import static com.cajitamusical.Tiempos.suave;

/**
 * (Videos) Uno de los dos, actuando. Dónde está, hacia dónde mira y su postura salen de una cuenta exacta con el segundo de la toma: no hay
 * física ni ticks de por medio, así que quieto está quieto de verdad y los movimientos no tiemblan.
 */
final class Persona {
    final int quien;
    private final Cuento c;
    private final Muneco m;
    private final float fase;
    private Ilusion ser;
    /** Lugar (a lo largo, a un lado) y rumbo en grados (0 = hacia el lago, positivo = a la derecha), por segundo. */
    interface Camino {
        double[] en(float s);
    }

    Camino camino = s -> new double[]{0, 0, 0};
    /** Cambios de postura: desde cuándo, hasta cuándo (con entrada y salida suaves) y cuál. */
    private record Gesto(float a, float entra, float b, float sale, Postura p, boolean cabeza) {
    }

    private final List<Gesto> gestos = new ArrayList<>();
    /** A dónde voltea a ver: {desde, cuánto tarda, punto}. */
    private final List<Object[]> miradas = new ArrayList<>();
    float tam;
    private float zancada;

    interface Punto {
        Vec3 en(float s);
    }

    Persona(Cuento c, int quien) {
        this.c = c;
        this.quien = quien;
        m = Imagenes.persona(quien);
        fase = quien == 0 ? 0.3F : 4.1F;
        tam = quien == 0 ? 0.955F : 1.0F;
    }

    Persona camino(Camino k) {
        camino = k;
        return this;
    }

    Persona quieto(double s, double w, double giro) {
        return camino(x -> new double[]{s, w, giro});
    }

    /** Un gesto que entra en {@code a}, tarda {@code entra} en llegar, se queda hasta {@code b} y se va en {@code sale}. */
    Persona gesto(float a, float entra, float b, float sale, java.util.function.Consumer<Postura> f) {
        Postura p = Postura.quieta();
        f.accept(p);
        gestos.add(new Gesto(a, entra, b, sale, p, false));
        return this;
    }

    /** Desde ese segundo mira a ese punto (la cabeza gira suave; si es mucho, también el tronco un poco). */
    Persona mira(float a, float tarda, Punto p) {
        miradas.add(new Object[]{a, tarda, p});
        return this;
    }

    Vec3 pies(float s) {
        double[] k = camino.en(s);
        Vec3 p = c.en(k[0], k[1], 0);
        return new Vec3(p.x, c.piso(p.x, p.z), p.z);
    }

    Vec3 ojos(float s) {
        return pies(s).add(0, 1.62 * tam, 0);
    }

    private float rumbo(float s) {
        // 0 = hacia adelante del camino; en Minecraft: grados desde +Z hacia -X
        return (float) (Math.toDegrees(Math.atan2(-c.f.getStepX(), c.f.getStepZ())) + camino.en(s)[2]);
    }

    /** Giro y alto de la cabeza para ver a ese punto, respecto al cuerpo. */
    private float[] hacia(Vec3 p, float s) {
        Vec3 d = p.subtract(ojos(s));
        float y = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - rumbo(s)), x = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        // lo que queda atrás no se alcanza a ver: la cabeza regresa al frente poco a poco (sin latigazos)
        float a = Math.abs(y), k = Math.min(1, (180 - a) / 70);
        y = Math.signum(y) * Math.min(64, a) * k * k * (3 - 2 * k);
        return new float[]{y, Mth.clamp(x, -44 + Math.abs(y) * 0.28F, 32 - Math.abs(y) * 0.24F) * (0.4F + 0.6F * k)};
    }

    Postura postura(float s) {
        double[] a = camino.en(s - 0.05F), b = camino.en(s + 0.05F);
        float vel = (float) (Math.hypot(b[0] - a[0], b[1] - a[1]) / 0.1), k = Math.min(1, vel / 1.15F);
        Postura p = Postura.quieta().respirar(s + 3, fase);
        for (Gesto g : gestos) {
            float q = suave(g.a, g.a + g.entra, s) * (1 - suave(g.b, g.b + g.sale, s));
            if (q > 0) {
                Postura o = g.p.clone();
                // la respiración sigue también durante el gesto
                Postura r = Postura.quieta().respirar(s + 3, fase), z = Postura.quieta();
                o.troncoX += r.troncoX - z.troncoX;
                o.troncoZ += r.troncoZ - z.troncoZ;
                o.cabezaZ += r.cabezaZ;
                o.cabezaY += r.cabezaY;
                o.parpado = r.parpado;
                p = p.hacia(o, q);
                p.parpado = r.parpado;
            }
        }
        // los pies van al ritmo de lo que avanza: no se deslizan
        p = p.caminar(distancia(s) / 1.62F + fase * 0.1F, k);
        if (quien == 0 && TomasCajita.caricia > 0) {
            float q = suave(TomasCajita.caricia, TomasCajita.caricia + 0.8F, s);
            p.biX += q * 7 * (float) Math.sin((s - TomasCajita.caricia) * 2.9);
            p.codoI += q * 6 * (float) Math.cos((s - TomasCajita.caricia) * 2.9);
        }
        float hy = 0, hx = 0;
        boolean hay = false;
        for (Object[] o : miradas) {
            float q = suave((Float) o[0], (Float) o[0] + (Float) o[1], s);
            if (q > 0) {
                float[] h = hacia(((Punto) o[2]).en(s), s);
                hy += (h[0] - hy) * q;
                hx += (h[1] - hx) * q;
                hay = true;
            }
        }
        if (hay) {
            // el tronco acompaña si voltea mucho
            float t = Mth.sign(hy) * Math.max(0, Math.abs(hy) - 28) * 0.62F;
            // (la cabeza gira hacia su izquierda en positivo; el rumbo de Minecraft, hacia su derecha)
            p.troncoY -= t;
            p.cabezaY -= hy - t;
            p.cabezaX += hx;
        }
        return p;
    }

    private float[] metros;

    /** Cuánto ha caminado hasta ese segundo. */
    float distancia(float s) {
        if (metros == null) {
            metros = new float[2400];
            for (int i = 1; i < metros.length; i++) {
                double[] a = camino.en((i - 1) / 100F), b = camino.en(i / 100F);
                metros[i] = metros[i - 1] + (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
            }
        }
        float i = Mth.clamp(s * 100, 0, metros.length - 2);
        int j = (int) i;
        return metros[j] + (metros[j + 1] - metros[j]) * (i - j);
    }

    private float ahora;
    /** Qué tan marcada va la manchita bajo los pies. */
    float mancha = 0.4F;

    void actualizar(float s) {
        ahora = s;
        ClientLevel l = c.nivel;
        if (ser == null || ser.isRemoved()) {
            ser = Escena.ser(l, (ps, buf, luz, sombra) -> {
                ps.pushPose();
                Escena.sombra(ps, buf, 0.52F, mancha, luz);
                ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(-rumbo(ahora))));
                ps.scale(tam, tam, tam);
                m.dibujar(ps, buf, postura(ahora), luz);
                ps.popPose();
            });
        }
        Vec3 p = pies(s);
        ser.en(p.x, p.y, p.z);
    }

    void quitar() {
        if (ser != null) {
            c.nivel.removeEntity(ser.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            ser = null;
        }
    }
}
