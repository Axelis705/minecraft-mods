package com.axeliscocktails.bebida;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Las bebidas servidas (en su copa o vaso): los cócteles con su receta y los tragos solos de cada licor. Cada una es un objeto
 * ("mojito", "trago_whisky"...) con su modelo 3D: el vaso, el líquido de su color y su adorno.
 * <p>
 * Ingredientes de las recetas (claves): un licor por su id (cada uno es una medida de la botella), un refresco o mezclador por su id, y
 * frutas y cosas: limon, naranja, pina, menta, hielo, sal, chile, granos_cafe, azucar, huevo, bayas, manzana, bayas_luminosas.
 */
public final class Tragos {
    /** Una bebida servida. {@code receta} null = trago solo de {@code base}. */
    public record Trago(String id, String vaso, int color, int alcohol, String adorno, Map<String, Integer> receta, Licor base,
                        List<IntFunction<MobEffectInstance>> efectos, int baja) {
        public boolean esCoctel() {
            return receta != null;
        }

        public boolean sinAlcohol() {
            return alcohol <= 0;
        }
    }

    private static final Map<String, Trago> TODOS = new LinkedHashMap<>();
    /** La mezcla que no es ninguna receta (sale algo raro). */
    public static final String RARA = "mezcla_rara";

    private Tragos() {
    }

    public static Collection<Trago> todos() {
        return TODOS.values();
    }

    public static Trago get(String id) {
        return TODOS.get(id);
    }

    public static List<Trago> cocteles() {
        List<Trago> l = new ArrayList<>();
        for (Trago t : TODOS.values()) {
            if (t.esCoctel() && !t.id().equals(RARA)) {
                l.add(t);
            }
        }
        return l;
    }

    /** El trago solo de un licor (o null). */
    public static Trago solo(Licor l) {
        return TODOS.get("trago_" + l.id);
    }

    private static Map<String, Integer> r(Object... kv) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], (Integer) kv[i + 1]);
        }
        return m;
    }

    @SafeVarargs
    private static void coctel(String id, String vaso, int color, int alcohol, String adorno, Map<String, Integer> receta,
            IntFunction<MobEffectInstance>... efectos) {
        TODOS.put(id, new Trago(id, vaso, color, alcohol, adorno, receta, null, List.of(efectos), 0));
    }

    /** Ticks de un efecto según la calidad (60 % a 140 %). */
    private static int s(int c, int seg) {
        return Math.round(seg * 20 * (0.4F + 0.2F * c));
    }

    static {
        // tragos solos (uno por cada licor que se toma)
        for (Licor l : Licor.values()) {
            if (l.tipo == Licor.Tipo.LICOR && l.seTomaSolo()) {
                TODOS.put("trago_" + l.id, new Trago("trago_" + l.id, l.vaso, l.color, l.alcohol, adornoSolo(l), null, l, List.of(l::efecto), 0));
            }
        }
        coctel("mojito", "vaso_alto", 0xFFB4E494, 12, "menta",
                r("ron_blanco", 2, "limon", 1, "menta", 1, "azucar", 1, "soda", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 90), 0), c -> new MobEffectInstance(MobEffects.REGENERATION, s(c, 10), 0));
        coctel("margarita", "copa_margarita", 0xFFE6F0A0, 14, "sal_limon",
                r("tequila_blanco", 2, "licor_naranja", 1, "limon", 1, "sal", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 90), 1), c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 60), 0));
        coctel("pina_colada", "copa_huracan", 0xFFF8F0D0, 12, "pina_cereza",
                r("ron_blanco", 2, "pina", 1, "crema_dulce", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.ABSORPTION, s(c, 90), 1), c -> new MobEffectInstance(MobEffects.WATER_BREATHING, s(c, 120), 0));
        coctel("daiquiri", "copa_coctel", 0xFFE4F0B4, 12, "limon",
                r("ron_blanco", 2, "limon", 1, "jarabe", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, s(c, 60), 0), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 40), 0));
        coctel("cuba_libre", "vaso_alto", 0xFF5A2A14, 12, "limon",
                r("ron_anejo", 2, "refresco_cola", 1, "limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, s(c, 80), 0), c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 60), 0));
        coctel("martini", "copa_coctel", 0xFFE2EAC8, 16, "aceituna",
                r("ginebra", 2, "vino_blanco", 1, "limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.NIGHT_VISION, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.LUCK, s(c, 120), 0));
        coctel("cosmopolitan", "copa_coctel", 0xFFF06088, 14, "limon",
                r("vodka", 2, "licor_naranja", 1, "bayas", 1, "limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.LUCK, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 60), 0));
        coctel("old_fashioned", "vaso_corto", 0xFFB86A24, 14, "naranja",
                r("whisky", 2, "azucar", 1, "naranja", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, s(c, 90), 0), c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, s(c, 45), 0));
        coctel("tequila_sunrise", "vaso_alto", 0xFFF2A030, 12, "naranja_cereza",
                r("tequila_blanco", 2, "naranja", 2, "granadina", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 90), 0), c -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, s(c, 90), 0));
        coctel("sangria", "copa_vino", 0xFF9A1A30, 9, "naranja",
                r("vino_tinto", 2, "naranja", 1, "manzana", 1, "azucar", 1, "soda", 1),
                c -> new MobEffectInstance(MobEffects.REGENERATION, s(c, 15), 0), c -> new MobEffectInstance(MobEffects.LUCK, s(c, 90), 0));
        coctel("mimosa", "copa_flauta", 0xFFF6C050, 8, "naranja",
                r("espumoso", 2, "naranja", 1),
                c -> new MobEffectInstance(MobEffects.JUMP, s(c, 90), 0), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 45), 0));
        coctel("gin_tonic", "copa_balon", 0xFFCDEBF6, 12, "limon",
                r("ginebra", 2, "tonica", 1, "limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.WATER_BREATHING, s(c, 150), 0), c -> new MobEffectInstance(MobEffects.NIGHT_VISION, s(c, 90), 0));
        coctel("whisky_sour", "vaso_corto", 0xFFE8C070, 13, "limon_cereza",
                r("whisky", 2, "limon", 1, "jarabe", 1, "huevo", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, s(c, 90), 0), c -> new MobEffectInstance(MobEffects.ABSORPTION, s(c, 60), 0));
        coctel("paloma", "vaso_alto", 0xFFF4D0C0, 12, "sal_limon",
                r("tequila_blanco", 2, "refresco_limon", 1, "limon", 1, "sal", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.JUMP, s(c, 60), 0));
        coctel("michelada", "tarro", 0xFFC8501E, 8, "sal_chile",
                r("cerveza", 2, "limon", 1, "sal", 1, "chile", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.SATURATION, 4, 0));
        coctel("carajillo", "vaso_corto", 0xFF5A2E14, 10, "cafe",
                r("licor_dorado", 2, "granos_cafe", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 120), 1), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 60), 0));
        coctel("caipirina", "vaso_corto", 0xFFD8EEA4, 13, "limon",
                r("ron_blanco", 2, "limon", 2, "azucar", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 90), 1));
        coctel("destornillador", "vaso_alto", 0xFFF6A428, 11, "naranja",
                r("vodka", 2, "naranja", 2, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, s(c, 45), 0));
        coctel("ruso_blanco", "vaso_corto", 0xFFD8C4A8, 13, "ninguno",
                r("vodka", 2, "licor_cafe", 1, "crema_dulce", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, s(c, 120), 0), c -> new MobEffectInstance(MobEffects.ABSORPTION, s(c, 60), 1));
        coctel("long_island", "vaso_alto", 0xFF8A4A1E, 26, "limon",
                r("vodka", 1, "ginebra", 1, "ron_blanco", 1, "tequila_blanco", 1, "licor_naranja", 1, "refresco_cola", 1, "limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, s(c, 120), 1), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 120), 1),
                c -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, s(c, 120), 0));
        coctel("tinto_de_verano", "vaso_alto", 0xFFA82038, 7, "limon",
                r("vino_tinto", 2, "refresco_limon", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.REGENERATION, s(c, 12), 0), c -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, s(c, 60), 0));
        coctel("calimocho", "vaso_alto", 0xFF4A1018, 7, "ninguno",
                r("vino_tinto", 2, "refresco_cola", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.REGENERATION, s(c, 10), 0), c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 60), 0));
        coctel("cafe_irlandes", "vaso_corto", 0xFF3E2214, 9, "crema",
                r("whisky", 2, "granos_cafe", 1, "azucar", 1, "crema_dulce", 1),
                c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 150), 1), c -> new MobEffectInstance(MobEffects.NIGHT_VISION, s(c, 90), 0));
        coctel("coctel_axelis", "copa_coctel", 0xFF7A4CF0, 16, "estrella",
                r("absenta", 1, "espumoso", 1, "licor_dorado", 1, "bayas_luminosas", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.GLOWING, s(c, 60), 0), c -> new MobEffectInstance(MobEffects.NIGHT_VISION, s(c, 120), 0),
                c -> new MobEffectInstance(MobEffects.JUMP, s(c, 90), 1), c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 90), 1),
                c -> new MobEffectInstance(MobEffects.SLOW_FALLING, s(c, 60), 0));
        // sin alcohol
        coctel("mojito_virgen", "vaso_alto", 0xFFC0EEB0, 0, "menta",
                r("limon", 1, "menta", 1, "azucar", 1, "soda", 2, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 60), 0));
        coctel("limonada", "vaso_alto", 0xFFF2F49A, 0, "limon",
                r("limon", 2, "azucar", 1, "soda", 1, "hielo", 1),
                c -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s(c, 45), 0));
        coctel("cafe_de_olla", "vaso_corto", 0xFF4A2812, 0, "cafe",
                r("granos_cafe", 2, "azucar", 1),
                c -> new MobEffectInstance(MobEffects.DIG_SPEED, s(c, 120), 0));
        // lo que sale cuando no es ninguna receta
        coctel(RARA, "vaso_alto", 0xFF7A8A50, 10, "ninguno", r(),
                c -> new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
        // el café quita lo mareado
        TODOS.computeIfPresent("cafe_de_olla", (k, t) -> new Trago(t.id(), t.vaso(), t.color(), 0, t.adorno(), t.receta(), null, t.efectos(), 30));
    }

    private static String adornoSolo(Licor l) {
        return switch (l) {
            case TEQUILA_BLANCO, TEQUILA_REPOSADO, MEZCAL -> "limon";
            case WHISKY, RON_ANEJO, GINEBRA -> "hielo";
            case CERVEZA, SIDRA -> "espuma";
            default -> "ninguno";
        };
    }
}
