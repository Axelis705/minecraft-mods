package com.axeliscocktails.bebida;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.function.IntFunction;

/**
 * Todo lo que va en botella: vinos, cervezas, destilados y licores (con su botella 3D y su copa o vaso para servirlos solos), y lo que
 * sirve para hacerlos o mezclarlos (mostos, fermentos y refrescos, en botellita).
 * <p>
 * {@code alcohol}: cuánto marea un trago (una medida); de la botella directo marea más. {@code efectos} dependen de la calidad.
 */
public enum Licor {
    // ------------------------------------------------------------------ vinos, espumoso, sidra y cerveza
    VINO_TINTO("vino_tinto", Tipo.LICOR, 0xFF6E0F24, 6, "copa_vino", "bordelesa",
            c -> new MobEffectInstance(MobEffects.REGENERATION, seg(c, 8), 0)),
    VINO_BLANCO("vino_blanco", Tipo.LICOR, 0xFFE6D98A, 6, "copa_vino", "borgona",
            c -> new MobEffectInstance(MobEffects.DIG_SPEED, seg(c, 40), 0)),
    VINO_ROSADO("vino_rosado", Tipo.LICOR, 0xFFF08AA0, 6, "copa_vino", "alta",
            c -> new MobEffectInstance(MobEffects.LUCK, seg(c, 60), 0)),
    ESPUMOSO("espumoso", Tipo.LICOR, 0xFFF3E7A8, 6, "copa_flauta", "champanera",
            c -> new MobEffectInstance(MobEffects.JUMP, seg(c, 40), 0)),
    SIDRA("sidra", Tipo.LICOR, 0xFFE9B04A, 4, "tarro", "sidrera",
            c -> new MobEffectInstance(MobEffects.ABSORPTION, seg(c, 40), 0)),
    CERVEZA("cerveza", Tipo.LICOR, 0xFFE8A82A, 4, "tarro", "cervecera",
            c -> new MobEffectInstance(MobEffects.SATURATION, 2, 0)),
    // ------------------------------------------------------------------ destilados
    BRANDY("brandy", Tipo.LICOR, 0xFFA9541C, 9, "copa_balon", "panzona",
            c -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, seg(c, 40), 0)),
    RON_BLANCO("ron_blanco", Tipo.LICOR, 0xFFF4F1E4, 10, "vaso_corto", "cuadrada_alta",
            c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, seg(c, 25), 0)),
    RON_ANEJO("ron_anejo", Tipo.LICOR, 0xFF8A3E12, 10, "vaso_corto", "redonda",
            c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, seg(c, 40), 0)),
    TEQUILA_BLANCO("tequila_blanco", Tipo.LICOR, 0xFFF5F2E6, 10, "caballito", "agave",
            c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seg(c, 25), 0)),
    TEQUILA_REPOSADO("tequila_reposado", Tipo.LICOR, 0xFFD99A3A, 10, "caballito", "agave",
            c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seg(c, 40), 1)),
    MEZCAL("mezcal", Tipo.LICOR, 0xFFEDE6CF, 11, "caballito", "barro",
            c -> new MobEffectInstance(MobEffects.NIGHT_VISION, seg(c, 60), 0)),
    VODKA("vodka", Tipo.LICOR, 0xFFF2F6FA, 10, "caballito", "esmerilada",
            c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, seg(c, 25), 0)),
    GINEBRA("ginebra", Tipo.LICOR, 0xFFE8F4FF, 10, "vaso_corto", "facetada",
            c -> new MobEffectInstance(MobEffects.WATER_BREATHING, seg(c, 60), 0)),
    WHISKY("whisky", Tipo.LICOR, 0xFFB8641E, 10, "vaso_corto", "cuadrada",
            c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, seg(c, 40), 0)),
    LICOR_CAFE("licor_cafe", Tipo.LICOR, 0xFF3A1E10, 7, "caballito", "redonda_oscura",
            c -> new MobEffectInstance(MobEffects.DIG_SPEED, seg(c, 60), 0)),
    LICOR_NARANJA("licor_naranja", Tipo.LICOR, 0xFFF39A1E, 7, "caballito", "cuadrada_baja",
            c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seg(c, 30), 0)),
    LICOR_DORADO("licor_dorado", Tipo.LICOR, 0xFFE8B020, 7, "caballito", "estrecha",
            c -> new MobEffectInstance(MobEffects.ABSORPTION, seg(c, 40), 1)),
    ABSENTA("absenta", Tipo.LICOR, 0xFF7EC850, 12, "caballito", "facetada_verde",
            c -> new MobEffectInstance(MobEffects.INVISIBILITY, seg(c, 12), 0)),
    // ------------------------------------------------------------------ mostos (se fermentan en el barril)
    MOSTO_TINTO("mosto_tinto", Tipo.MOSTO, 0xFF7A1A40, 0, null, null),
    MOSTO_BLANCO("mosto_blanco", Tipo.MOSTO, 0xFFD8D070, 0, null, null),
    MOSTO_ROSADO("mosto_rosado", Tipo.MOSTO, 0xFFE87A98, 0, null, null),
    MOSTO_MANZANA("mosto_manzana", Tipo.MOSTO, 0xFFE0B860, 0, null, null),
    GUARAPO("guarapo", Tipo.MOSTO, 0xFFB8D888, 0, null, null),
    MOSTO_AGAVE("mosto_agave", Tipo.MOSTO, 0xFFE2C070, 0, null, null),
    MOSTO_AGAVE_AHUMADO("mosto_agave_ahumado", Tipo.MOSTO, 0xFFB08A50, 0, null, null),
    // ------------------------------------------------------------------ fermentos (se destilan en el alambique)
    FERMENTO_CANA("fermento_cana", Tipo.FERMENTO, 0xFFC8C890, 2, null, null),
    FERMENTO_AGAVE("fermento_agave", Tipo.FERMENTO, 0xFFD8B868, 2, null, null),
    FERMENTO_AGAVE_AHUMADO("fermento_agave_ahumado", Tipo.FERMENTO, 0xFFA88048, 2, null, null),
    FERMENTO_GRANO("fermento_grano", Tipo.FERMENTO, 0xFFD8C080, 2, null, null),
    FERMENTO_PAPA("fermento_papa", Tipo.FERMENTO, 0xFFE0D8B0, 2, null, null),
    // ------------------------------------------------------------------ refrescos y mezcladores
    SODA("soda", Tipo.MEZCLADOR, 0xFFDDF2FF, 0, null, null),
    REFRESCO_COLA("refresco_cola", Tipo.MEZCLADOR, 0xFF3A1A0E, 0, null, null),
    REFRESCO_LIMON("refresco_limon", Tipo.MEZCLADOR, 0xFFD8F07A, 0, null, null),
    TONICA("tonica", Tipo.MEZCLADOR, 0xFFE8F8FF, 0, null, null),
    JARABE("jarabe", Tipo.MEZCLADOR, 0xFFF6EED0, 0, null, null),
    GRANADINA("granadina", Tipo.MEZCLADOR, 0xFFD0183A, 0, null, null),
    CREMA_DULCE("crema_dulce", Tipo.MEZCLADOR, 0xFFF8F0DC, 0, null, null);

    public enum Tipo {
        /** Se toma: botella 3D con 8 tragos, se sirve sola en su copa. */
        LICOR,
        /** Jugo para fermentar en el barril (botellita). */
        MOSTO,
        /** Para destilar en el alambique (botellita). */
        FERMENTO,
        /** Para mezclar en los cócteles (botellita). */
        MEZCLADOR
    }

    /** Tragos que trae una botella llena. */
    public static final int TRAGOS = 8;

    public final String id;
    public final Tipo tipo;
    public final int color;
    public final int alcohol;
    /** Copa o vaso en el que se sirve solo (null = no se sirve solo). */
    public final String vaso;
    /** Forma de la botella (para el modelo 3D). */
    public final String forma;
    private final IntFunction<MobEffectInstance> efecto;

    Licor(String id, Tipo tipo, int color, int alcohol, String vaso, String forma) {
        this(id, tipo, color, alcohol, vaso, forma, null);
    }

    Licor(String id, Tipo tipo, int color, int alcohol, String vaso, String forma, IntFunction<MobEffectInstance> efecto) {
        this.id = id;
        this.tipo = tipo;
        this.color = color;
        this.alcohol = alcohol;
        this.vaso = vaso;
        this.forma = forma;
        this.efecto = efecto;
    }

    /** Nombre del objeto: "botella_vino_tinto" para los que se toman, "mosto_tinto" para los demás. */
    public String itemId() {
        return tipo == Tipo.LICOR ? "botella_" + id : id;
    }

    /** El efecto de un trago con esa calidad (o null). */
    public MobEffectInstance efecto(int calidad) {
        return efecto == null ? null : efecto.apply(Math.max(1, calidad));
    }

    public boolean seTomaSolo() {
        return vaso != null;
    }

    /** Segundos de un efecto según la calidad (de 60 % a 140 %), en ticks. */
    static int seg(int calidad, int base) {
        return Math.round(base * 20 * (0.4F + 0.2F * calidad));
    }

    public static Licor porId(String id) {
        for (Licor l : values()) {
            if (l.id.equals(id) || l.itemId().equals(id)) {
                return l;
            }
        }
        return null;
    }
}
