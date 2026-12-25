package com.axeliscore.item;

import net.minecraft.util.Mth;

/**
 * Cómo sostiene un objeto quien lo lleva, visto en primera persona: el Core dice qué está pasando (lo tiene apretado, está pegando, lo
 * acaba de soltar) y el objeto contesta hacia dónde se mueve y cuánto gira. Con esto un arma tiene su propio golpe, su propia forma de
 * cargarse y su propio descanso, en vez de los de la espada de Minecraft. Ver {@link CoreItem#empunar}.
 * <p>Medidas en bloques y grados, pensadas para la mano derecha (la izquierda se refleja sola): x hacia la derecha, y hacia arriba, z
 * hacia el jugador; {@code gx} positivo echa la punta hacia atrás, {@code gz} positivo la acuesta hacia el centro de la pantalla.
 */
public final class Empunadura {
    /** Ticks que lleva apretado (con decimales); -1 si no lo está usando. */
    public float uso = -1;
    /** El golpe de la mano, de 0 a 1 (0 = no está pegando). */
    public float golpe;
    /** Segundos desde que empezó el último golpe: para golpes más largos (o más cortos) que el de Minecraft. */
    public float pegado = 1000;
    /**
     * Cuánto lo baja Minecraft, de 0 a 1: al sacarlo y también después de cada golpe, mientras se vuelve a cargar. El objeto lo puede
     * cambiar (0 = no se esconde).
     */
    public float baja;
    /** Segundos desde que lo soltó, y cuántos ticks lo había tenido apretado. */
    public float soltado = 1000, cargo;
    /** Reloj en segundos, para lo que se mueve solo. */
    public float tiempo;

    /** Lo que se mueve y lo que gira. */
    public float x, y, z, gx, gy, gz;
    /** Dónde está el puño: alrededor de este punto gira. */
    public float px = 0.16F, py = -0.03F, pz = -0.14F;

    public void limpiar() {
        x = y = z = gx = gy = gz = 0;
    }

    /**
     * Suma una animación de poses: cada una es {@code {momento, x, y, z, gx, gy, gz}}, en orden; entre una y otra pasa suave.
     * {@code cuanto} de 0 a 1 la mezcla.
     */
    public Empunadura poses(float[][] poses, float momento, float cuanto) {
        int n = poses.length, i = 0;
        while (i < n - 1 && poses[i + 1][0] <= momento) {
            i++;
        }
        float[] a = poses[i], b = poses[Math.min(n - 1, i + 1)];
        float k = a == b ? 0 : Mth.clamp((momento - a[0]) / Math.max(1e-4F, b[0] - a[0]), 0, 1);
        k = k * k * (3 - 2 * k);
        x += Mth.lerp(k, a[1], b[1]) * cuanto;
        y += Mth.lerp(k, a[2], b[2]) * cuanto;
        z += Mth.lerp(k, a[3], b[3]) * cuanto;
        gx += Mth.lerp(k, a[4], b[4]) * cuanto;
        gy += Mth.lerp(k, a[5], b[5]) * cuanto;
        gz += Mth.lerp(k, a[6], b[6]) * cuanto;
        return this;
    }

    /** Tiembla: {@code fuerza} en bloques. */
    public Empunadura tiembla(float fuerza) {
        x += (float) Math.sin(tiempo * 71) * fuerza;
        y += (float) Math.sin(tiempo * 83 + 1) * fuerza;
        gz += (float) Math.sin(tiempo * 64 + 2) * fuerza * 60;
        return this;
    }
}
