package com.axeliscocktails.cultivo;

/**
 * Los cultivos del mod. Los de espaldera (uvas y lúpulo) suben por la espaldera; los demás van en la tierra.
 * <ul>
 *     <li>ESPALDERA: se planta en una espaldera puesta sobre tierra; si hay otra espaldera encima, la planta sube (hasta 3 de alto).</li>
 *     <li>HUERTO: en tierra arada (piña, menta, chile).</li>
 *     <li>ARBUSTO: en tierra o pasto (limonero, naranjo, cafeto).</li>
 *     <li>DESIERTO: en arena o tierra (agave); al cosecharlo se arranca entero.</li>
 * </ul>
 */
public enum Cultivo {
    UVA_ROJA("vid_roja", Tipo.ESPALDERA, "semillas_uva_roja", "uva_roja", 0.32F),
    UVA_BLANCA("vid_blanca", Tipo.ESPALDERA, "semillas_uva_blanca", "uva_blanca", 0.32F),
    LUPULO("lupulo_planta", Tipo.ESPALDERA, "semillas_lupulo", "lupulo", 0.38F),
    AGAVE("agave_planta", Tipo.DESIERTO, "hijuelo_agave", "pina_agave", 0.22F),
    LIMONERO("limonero", Tipo.ARBUSTO, "semilla_limonero", "limon", 0.3F),
    NARANJO("naranjo", Tipo.ARBUSTO, "semilla_naranjo", "naranja", 0.3F),
    CAFETO("cafeto", Tipo.ARBUSTO, "semillas_cafe", "granos_cafe", 0.3F),
    PINA("pina_planta", Tipo.HUERTO, "corona_pina", "pina", 0.3F),
    MENTA("menta_planta", Tipo.HUERTO, "semillas_menta", "menta", 0.45F),
    CHILE("chile_planta", Tipo.HUERTO, "semillas_chile", "chile", 0.35F);

    public enum Tipo {
        ESPALDERA, HUERTO, ARBUSTO, DESIERTO
    }

    public final String bloque;
    public final Tipo tipo;
    public final String semilla;
    public final String fruto;
    /** Probabilidad de crecer en cada tick al azar (con buena luz). */
    public final float rapidez;

    Cultivo(String bloque, Tipo tipo, String semilla, String fruto, float rapidez) {
        this.bloque = bloque;
        this.tipo = tipo;
        this.semilla = semilla;
        this.fruto = fruto;
        this.rapidez = rapidez;
    }

    /** Edad máxima (lista para cosechar). */
    public int maxima() {
        return tipo == Tipo.ESPALDERA ? 7 : 4;
    }

    /** A qué edad regresa al cosechar (-1 = se arranca). */
    public int despues() {
        return switch (tipo) {
            case ESPALDERA -> 5;
            case DESIERTO -> -1;
            default -> 2;
        };
    }

    /** ¿La uva lleva calidad (con la vendimia)? */
    public boolean conCalidad() {
        return this == UVA_ROJA || this == UVA_BLANCA;
    }
}
