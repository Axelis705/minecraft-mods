package com.spiritlings.espiritu;

/**
 * Los elementos: los cinco de siempre y uno secreto (la sombra). Cada uno tiene su espiritín (con nombre de fábrica), su color (para la interfaz y los efectos), la luz que da
 * y lo que tarda en volver su truco.
 */
public enum Elemento {
    FUEGO("fuego", 0xFF8A3D, 11),
    AGUA("agua", 0x5FB4FF, 6),
    TIERRA("tierra", 0x7BD45A, 5),
    AIRE("aire", 0xC9D6FF, 6),
    LUZ("luz", 0xFFD94D, 15),
    /** El sexto, secreto: no sale en la ayuda de la semilla; nace sobre lo más oscuro (obsidiana, sculk, arena de almas). */
    SOMBRA("sombra", 0xA06BFF, 0);

    public final String id;
    public final int color;
    /** Luz que da el espiritín (de 0 a 15); evolucionado da un poco más. */
    public final int luz;

    Elemento(String id, int color, int luz) {
        this.id = id;
        this.color = color;
        this.luz = luz;
    }

    public static Elemento de(String id) {
        for (Elemento e : values()) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }

    /** Clave de texto del elemento ("Fuego"). */
    public String clave() {
        return "spiritlings.elemento." + id;
    }

    /** Clave del nombre de fábrica del espiritín ("Brasa"). */
    public String nombre() {
        return "spiritlings.nombre." + id;
    }

    /** Clave del nombre de su truco. */
    public String truco() {
        return "spiritlings.truco." + id;
    }

    /** ¿Es el secreto? (no se anuncia: se descubre) */
    public boolean secreto() {
        return this == SOMBRA;
    }

    /** Cuántas formas tiene cada espiritín: cría (0), evolucionado (1) y forma final (2). */
    public static final int FORMAS = 3;

    /** La variante de la criatura: elemento y forma (0 cría, 1 evolucionado, 2 forma final). */
    public int variante(int forma) {
        return ordinal() * FORMAS + Math.max(0, Math.min(FORMAS - 1, forma));
    }
}
