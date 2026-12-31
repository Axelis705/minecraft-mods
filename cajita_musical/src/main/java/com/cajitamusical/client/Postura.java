package com.cajitamusical.client;

/** Cómo está parado un personaje, en grados. Se pueden mezclar dos posturas ({@link #hacia}). Adelante = positivo. */
final class Postura implements Cloneable {
    /** Cabeza: a los lados (positivo = hacia su izquierda), abajo (positivo) y ladeada. */
    float cabezaY, cabezaX, cabezaZ;
    /** Tronco: hacia adelante, giro y ladeo; y todo el cuerpo más abajo (en dieciseisavos). */
    float troncoX, troncoY, troncoZ, baja, lado;
    /** Brazos (derecho e izquierdo): adelante, hacia afuera, giro sobre sí y codo. */
    float bdX, bdZ, bdY, codoD, biX, biZ, biY, codoI;
    /** Piernas: adelante, hacia afuera y rodilla. */
    float pdX, pdZ, rodD, piX, piZ, rodI;
    /** Ojos cerrados (1). */
    float parpado;

    @Override
    public Postura clone() {
        try {
            return (Postura) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final java.lang.reflect.Field[] CAMPOS = java.util.Arrays.stream(Postura.class.getDeclaredFields())
            .filter(f -> f.getType() == float.class).toArray(java.lang.reflect.Field[]::new);

    /** De esta hacia la otra: 0 = esta, 1 = la otra. */
    Postura hacia(Postura o, float k) {
        if (k <= 0) {
            return this;
        }
        Postura r = clone();
        try {
            for (java.lang.reflect.Field f : CAMPOS) {
                float a = f.getFloat(this);
                f.setFloat(r, a + (f.getFloat(o) - a) * Math.min(1, k));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    /** De pie, con los brazos sueltos. */
    static Postura quieta() {
        Postura p = new Postura();
        p.bdZ = p.biZ = 4;
        p.bdX = p.biX = 2;
        p.codoD = p.codoI = 10;
        p.pdZ = p.piZ = 1.5F;
        return p;
    }

    /** Respira y pasa el peso de una pierna a otra: movimientos chiquitos, distintos para cada quien. */
    Postura respirar(float t, float fase) {
        Postura p = clone();
        float a = (float) Math.sin(t * 1.55 + fase * 2.1), b = (float) Math.sin(t * 0.43 + fase), c = (float) Math.sin(t * 0.67 + fase * 3.3);
        p.troncoX += 0.7F * a;
        p.bdZ += 0.9F * a;
        p.biZ += 0.9F * a;
        p.troncoZ += 1.1F * b;
        p.cabezaZ -= 0.9F * b;
        p.cabezaY += 1.6F * c;
        p.cabezaX += 0.8F * (float) Math.sin(t * 0.81 + fase * 1.7);
        // parpadea cada 3 o 4 segundos
        float q = (t * 0.29F + fase * 0.37F) % 1F;
        p.parpado = Math.max(p.parpado, q < 0.045F ? 1 : 0);
        return p;
    }

    /** Un paso al caminar: {@code fase} avanza 1 por cada zancada completa (los dos pies); {@code k} = qué tanto camina (0 a 1). */
    Postura caminar(float fase, float k) {
        Postura p = clone();
        double f = fase * Math.PI * 2;
        float s = (float) Math.sin(f), c = (float) Math.cos(f);
        p.pdX += 27 * s * k;
        p.piX -= 27 * s * k;
        // la pierna que pasa hacia adelante dobla la rodilla
        p.rodD += (6 + 34 * Math.max(0, c)) * k;
        p.rodI += (6 + 34 * Math.max(0, -c)) * k;
        p.bdX -= 19 * s * k;
        p.biX += 19 * s * k;
        p.codoD += 9 * k;
        p.codoI += 9 * k;
        p.troncoY += 4 * s * k;
        p.troncoX += 2.5F * k;
        p.cabezaY -= 3 * s * k;
        p.baja += (0.35F + 0.35F * (float) Math.cos(f * 2)) * k;
        return p;
    }
}
