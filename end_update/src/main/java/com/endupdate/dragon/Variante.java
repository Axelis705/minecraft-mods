package com.endupdate.dragon;

/**
 * Cómo es el dragón. La primera vez siempre es el de siempre; al revivirlo con cristales sale una de las otras tres, más fuerte y con
 * algo propio: la Brasa deja el piso ardiendo, la Escarcha congela y la Tormenta persigue con rayos.
 */
public enum Variante {
    NORMAL("", 0xB26BFF, 0xE2C4FF, 0x9FD8FF, 0xFF7AC8),
    BRASA("brasa", 0xFF7420, 0xFFD69A, 0xFFB04A, 0xFF3E24),
    ESCARCHA("escarcha", 0x3FA8FF, 0xD2F3FF, 0xA6F2FF, 0x7C9CFF),
    TORMENTA("tormenta", 0xF0CC2E, 0xFFF7C2, 0xC4DCFF, 0xFFF27A);

    /** Como se llama en los archivos ("" = el de siempre). */
    public final String id;
    /** Los colores de lo que suelta: el fuerte, el claro, el de los cristales y el del aviso de peligro. */
    public final int fuerte, claro, hielo, peligro;

    Variante(String id, int fuerte, int claro, int hielo, int peligro) {
        this.id = id;
        this.fuerte = fuerte;
        this.claro = claro;
        this.hielo = hielo;
        this.peligro = peligro;
    }

    public static Variante de(int n) {
        return values()[Math.max(0, Math.min(values().length - 1, n))];
    }

    public static Variante de(String id) {
        for (Variante v : values()) {
            if (v.id.equals(id)) {
                return v;
            }
        }
        return NORMAL;
    }

    /** El sufijo de sus texturas. */
    public String sufijo() {
        return id.isEmpty() ? "" : "_" + id;
    }
}
