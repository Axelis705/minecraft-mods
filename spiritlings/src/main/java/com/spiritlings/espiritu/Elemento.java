package com.spiritlings.espiritu;

/**
 * Los elementos: los cinco de siempre y uno secreto (la sombra). Cada uno tiene su espiritín (con nombre de fábrica), su color (para la interfaz y los efectos), la luz que da
 * y lo que tarda en volver su truco.
 */
public enum Elemento {
    //            id        color     luz  vida  ataque defensa velocidad
    FUEGO("fuego", 0xFF8A3D, 11, 0.90F, 1.30F, 0.90F, 1.05F),
    AGUA("agua", 0x5FB4FF, 6, 1.10F, 1.00F, 1.05F, 1.00F),
    TIERRA("tierra", 0x7BD45A, 5, 1.40F, 0.95F, 1.35F, 0.80F),
    AIRE("aire", 0xC9D6FF, 6, 0.85F, 1.00F, 0.85F, 1.40F),
    LUZ("luz", 0xFFD94D, 15, 1.00F, 1.10F, 1.00F, 1.15F),
    /** El sexto, secreto: no sale en la ayuda de la semilla; nace sobre lo más oscuro (obsidiana, sculk, arena de almas). */
    SOMBRA("sombra", 0xA06BFF, 0, 0.95F, 1.20F, 0.95F, 1.20F);

    public final String id;
    public final int color;
    /** Luz que da el espiritín (de 0 a 15); evolucionado da un poco más. */
    public final int luz;
    /**
     * Sus estadísticas, como un Pokémon (1 = normal): vida (cuánta aguanta), ataque (cuánto pega), defensa (cuánto daño le quitan los
     * golpes: con 1.35 recibe tres cuartos) y velocidad (qué tan rápido vuela y recarga). Tierra aguanta, fuego pega, aire es veloz,
     * sombra pega y es rápida (y roba vida), luz es pareja y rápida, agua se cura sola.
     */
    public final float vida, ataque, defensa, velocidad;

    Elemento(String id, int color, int luz, float vida, float ataque, float defensa, float velocidad) {
        this.id = id;
        this.color = color;
        this.luz = luz;
        this.vida = vida;
        this.ataque = ataque;
        this.defensa = defensa;
        this.velocidad = velocidad;
    }

    /** Clave de texto de su rasgo especial (lo que lo hace distinto). */
    public String rasgo() {
        return "spiritlings.rasgo." + id;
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
