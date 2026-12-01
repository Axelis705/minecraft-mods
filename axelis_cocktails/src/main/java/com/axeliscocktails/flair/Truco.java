package com.axeliscocktails.flair;

/**
 * Los trucos del show de flair. Cada uno tiene su animación (en {@code animations/jugador.animation.json}), cuánto dura, las teclas que
 * hay que apretar (con su momento dentro del truco) y por dónde va la botella: en una mano o volando de una mano a otra (con altura y
 * vueltas). Todos empiezan y terminan con la botella en la mano derecha.
 */
public enum Truco {
    /** Lanzarla al aire dando dos vueltas y atraparla con la misma mano. */
    VOLTEO("flair_volteo", 1.45F,
            new Paso[] {new Paso(Paso.W, 0.25F, "lanzar"), new Paso(Paso.ESPACIO, 1.05F, "atrapar")},
            new Fase[] {Fase.mano(true, 0, 0.25F), Fase.vuelo(true, true, 0.25F, 1.05F, 1.35F, 2), Fase.mano(true, 1.05F, 1.45F)}),
    /** De una mano a la otra y de regreso. */
    PASE("flair_pase", 1.4F,
            new Paso[] {new Paso(Paso.A, 0.22F, "pasar"), new Paso(Paso.ESPACIO, 0.62F, "atrapar"), new Paso(Paso.D, 0.82F, "pasar"),
                    new Paso(Paso.ESPACIO, 1.22F, "atrapar")},
            new Fase[] {Fase.mano(true, 0, 0.22F), Fase.vuelo(true, false, 0.22F, 0.62F, 0.55F, 1), Fase.mano(false, 0.62F, 0.82F),
                    Fase.vuelo(false, true, 0.82F, 1.22F, 0.55F, 1), Fase.mano(true, 1.22F, 1.4F)}),
    /** Por la espalda: sale por encima del hombro izquierdo y se atrapa enfrente. */
    ESPALDA("flair_espalda", 1.7F,
            new Paso[] {new Paso(Paso.S, 0.4F, "espalda"), new Paso(Paso.ESPACIO, 1.1F, "atrapar")},
            new Fase[] {Fase.mano(true, 0, 0.4F), Fase.vuelo(true, false, 0.4F, 1.1F, 1.1F, 3), Fase.mano(false, 1.1F, 1.3F),
                    Fase.vuelo(false, true, 1.3F, 1.55F, 0.35F, 1), Fase.mano(true, 1.55F, 1.7F)}),
    /** Torre: cae parada sobre el dorso de la mano, se equilibra y se vuelve a lanzar. */
    TORRE("flair_torre", 1.85F,
            new Paso[] {new Paso(Paso.W, 0.22F, "lanzar"), new Paso(Paso.ESPACIO, 0.62F, "equilibrar"), new Paso(Paso.W, 1.1F, "lanzar"),
                    new Paso(Paso.ESPACIO, 1.6F, "atrapar")},
            new Fase[] {Fase.mano(true, 0, 0.22F), Fase.vuelo(true, true, 0.22F, 0.62F, 0.6F, 1), Fase.dorso(0.62F, 1.1F),
                    Fase.vuelo(true, true, 1.1F, 1.6F, 0.9F, 2), Fase.mano(true, 1.6F, 1.85F)}),
    /** Gran vuelo: muy alto y una vuelta completa del cuerpo antes de atraparla. */
    GIRO("flair_giro", 2.2F,
            new Paso[] {new Paso(Paso.W, 0.3F, "lanzar_alto"), new Paso(Paso.D, 0.75F, "girar"), new Paso(Paso.ESPACIO, 1.85F, "atrapar")},
            new Fase[] {Fase.mano(true, 0, 0.3F), Fase.vuelo(true, true, 0.3F, 1.85F, 3.2F, 5), Fase.mano(true, 1.85F, 2.2F)}),
    /** Remate: la levanta por encima de la cabeza y sirve en chorro largo. */
    CASCADA("flair_cascada", 1.9F,
            new Paso[] {new Paso(Paso.E, 0.55F, "servir"), new Paso(Paso.ESPACIO, 1.5F, "remate")},
            new Fase[] {Fase.mano(true, 0, 1.9F)});

    /** Una tecla del truco: {@code tecla} es un código GLFW (o clic), {@code momento} en segundos desde que empieza el truco. */
    public record Paso(int tecla, float momento, String etiqueta) {
        public static final int ESPACIO = 32, W = 87, A = 65, S = 83, D = 68, E = 69;

        /** ¿Es el paso de atrapar (si falla, la botella se cae)? */
        public boolean atrapa() {
            return etiqueta.equals("atrapar") || etiqueta.equals("equilibrar");
        }
    }

    /** Dónde está la botella entre {@code desde} y {@code hasta}. */
    public record Fase(int tipo, boolean derecha, boolean llegaDerecha, float desde, float hasta, float alto, int vueltas) {
        public static final int MANO = 0, VUELO = 1, DORSO = 2;

        static Fase mano(boolean derecha, float desde, float hasta) {
            return new Fase(MANO, derecha, derecha, desde, hasta, 0, 0);
        }

        static Fase vuelo(boolean sale, boolean llega, float desde, float hasta, float alto, int vueltas) {
            return new Fase(VUELO, sale, llega, desde, hasta, alto, vueltas);
        }

        static Fase dorso(float desde, float hasta) {
            return new Fase(DORSO, true, true, desde, hasta, 0, 0);
        }
    }

    public final String anim;
    public final float dura;
    public final Paso[] pasos;
    public final Fase[] fases;

    Truco(String anim, float dura, Paso[] pasos, Fase[] fases) {
        this.anim = anim;
        this.dura = dura;
        this.pasos = pasos;
        this.fases = fases;
    }

    /** La fase de la botella en ese momento del truco. */
    public Fase fase(float t) {
        for (Fase f : fases) {
            if (t >= f.desde() && t < f.hasta()) {
                return f;
            }
        }
        return fases[fases.length - 1];
    }

    /** Lee una rutina escrita como "VOLTEO,PASE,GIRO". */
    public static java.util.List<Truco> rutina(String s) {
        java.util.List<Truco> l = new java.util.ArrayList<>();
        for (String x : s.split(",")) {
            try {
                if (!x.isBlank()) {
                    l.add(valueOf(x.trim()));
                }
            } catch (IllegalArgumentException e) {
                // truco que no existe: se salta
            }
        }
        return l;
    }

    public static String texto(java.util.List<Truco> r) {
        StringBuilder b = new StringBuilder();
        for (Truco t : r) {
            if (b.length() > 0) {
                b.append(',');
            }
            b.append(t.name());
        }
        return b.toString();
    }

    /** Una rutina al azar: {@code n} trucos sin repetir seguido y el remate al final. */
    public static java.util.List<Truco> azar(java.util.Random r, int n) {
        Truco[] base = {VOLTEO, PASE, ESPALDA, TORRE, GIRO};
        java.util.List<Truco> l = new java.util.ArrayList<>();
        Truco ant = null;
        for (int i = 0; i < n; i++) {
            Truco t;
            do {
                t = base[r.nextInt(base.length)];
            } while (t == ant);
            l.add(t);
            ant = t;
        }
        l.add(CASCADA);
        return l;
    }

    /** Cuánto dura toda la rutina. */
    public static float duracion(java.util.List<Truco> r) {
        float s = 0;
        for (Truco t : r) {
            s += t.dura;
        }
        return s;
    }
}
