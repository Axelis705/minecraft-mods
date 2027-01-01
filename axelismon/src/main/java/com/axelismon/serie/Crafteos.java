package com.axelismon.serie;

import com.axelismon.Config;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lo que no se puede fabricar en la serie: lo que da demasiado poder (megas, movimientos Z, Tera, Dynamax, fusiones, Master Ball, caramelos de experiencia) y
 * lo que se vende o se gana (celular, PokéNav, máquinas de fósiles). Cubre también lo que traigan otros mods de Pokémon con las mismas señas.
 */
public final class Crafteos {
    private Crafteos() {
    }

    /** De estos mods, nada. */
    private static final Set<String> MODS = Set.of("starlightfusion", "cobblenav", "rlm_megas", "faismythicalmonstrosities");
    /** Sueltos: por lo que dan. */
    private static final Set<String> COSAS = Set.of("celular:phone", "cobblemon:master_ball", "cobblemon:master_rod", "cobblemon:beast_ball", "cobblemon:beast_rod", "cobblemon:ability_patch",
            "cobblemon:ability_capsule", "cobblemon:exp_candy_xs", "cobblemon:exp_candy_s", "cobblemon:exp_candy_m", "cobblemon:exp_candy_l", "cobblemon:exp_candy_xl", "cobblemon:restoration_tank",
            "cobblemon:fossil_analyzer", "cobblemon:monitor", "cobblemon:scroll_of_darkness", "cobblemon:scroll_of_waters");
    /** De Mega Showdown sí se queda lo que solo es adorno o cambia de forma a un Pokémon común. */
    private static final Pattern SHOWDOWN_SI = Pattern.compile(".*_nectar|rotom_.*|pedestal|.*meteorid_(block|brick)|tera_pouch_.*|pika_case|ash_cap");
    /** Las piedras mega, los cristales Z y los pergaminos de los mods de Pokémon inventados. */
    private static final Pattern PIEDRA = Pattern.compile(".*(ite|ite_[a-z]+|ium_?z|keystone|secret_scroll|_orb)");
    private static final Set<String> INVENTADOS = Set.of("laserdex", "spaceworldmons", "mixed_dimensions", "greninjadimensions");

    /** ¿Esa receta no existe aquí? */
    public static boolean fuera(ResourceLocation id, JsonElement e) {
        if (Config.actual.recetasFuera.contains(id.toString())) {
            return true;
        }
        if (!Config.actual.quitarRecetasFuertes || !e.isJsonObject()) {
            return false;
        }
        String da = resultado(e.getAsJsonObject());
        if (Config.actual.recetasPermitidas.contains(id.toString()) || Config.actual.recetasPermitidas.contains(da)) {
            return false;
        }
        int i = da.indexOf(':');
        String mod = i < 0 ? "minecraft" : da.substring(0, i);
        String cosa = da.substring(i + 1);
        if (MODS.contains(mod) || COSAS.contains(da)) {
            // pintar el celular de otro color sí: para eso ya hay que tener uno
            return !(mod.equals("celular") && !id.getPath().equals("phone"));
        }
        if (mod.equals("mega_showdown")) {
            return !SHOWDOWN_SI.matcher(cosa).matches();
        }
        if (INVENTADOS.contains(mod) && PIEDRA.matcher(cosa).matches()) {
            return true;
        }
        // los que le ponen otro dibujo a un objeto de Minecraft: se reconocen por la seña de Mega Showdown o por cómo se llama su receta
        JsonElement r = e.getAsJsonObject().get("result");
        if (mod.equals("minecraft") && r != null && r.isJsonObject() && r.getAsJsonObject().get("components") instanceof JsonObject c) {
            String n = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
            return c.has("mega_showdown:registry_type_component") || PIEDRA.matcher(n).matches();
        }
        return false;
    }

    private static String resultado(JsonObject j) {
        JsonElement r = j.get("result");
        if (r == null) {
            return "";
        }
        if (r.isJsonPrimitive()) {
            return r.getAsString();
        }
        if (r.isJsonObject()) {
            for (String k : new String[]{"id", "item"}) {
                JsonElement q = r.getAsJsonObject().get(k);
                if (q != null && q.isJsonPrimitive()) {
                    return q.getAsString();
                }
            }
        }
        return "";
    }
}
