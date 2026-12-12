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

    /**
     * Con qué se riega en la maceta de espíritu (ids de objetos de Minecraft; «*_sapling» vale para cualquier retoño). Lo primero
     * que se le da a una semilla recién plantada decide de qué elemento será.
     */
    private static final String[][] RIEGO = {
            {"lava_bucket", "magma_cream", "blaze_powder", "fire_charge", "magma_block", "coal", "charcoal"},
            {"water_bucket", "prismarine_shard", "prismarine_crystals", "kelp", "wet_sponge"},
            {"bone_meal", "moss_block", "*_sapling", "rooted_dirt"},
            {"snowball", "ice", "packed_ice", "blue_ice", "snow_block", "powder_snow_bucket", "feather"},
            {"glowstone_dust", "glowstone", "glow_berries", "sunflower", "glow_ink_sac"},
            {"ender_pearl", "obsidian", "crying_obsidian", "sculk", "soul_sand", "soul_soil", "echo_shard"},
    };

    /** ¿De qué elemento es ese objeto como riego? (null si no sirve para regar) */
    public static Elemento deRiego(String idObjeto) {
        String id = idObjeto == null ? "" : idObjeto.substring(idObjeto.indexOf(':') + 1);
        for (Elemento e : values()) {
            for (String r : RIEGO[e.ordinal()]) {
                if (r.startsWith("*") ? id.endsWith(r.substring(1)) : id.equals(r)) {
                    return e;
                }
            }
        }
        return null;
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
