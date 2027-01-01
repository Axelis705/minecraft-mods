package com.cajitamusical;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Los datos de la pareja: {@code config/cajita_musical/regalo.txt} (un renglón por dato) y, junto a él, las imágenes. La primera vez se
 * escribe solo, con un ejemplo y explicaciones. Se vuelve a leer cada vez que se abre la cajita.
 */
public final class Regalo {
    private static final Map<String, String> DATOS = new LinkedHashMap<>();

    private Regalo() {
    }

    public static Path carpeta() {
        return FMLPaths.CONFIGDIR.get().resolve(CajitaMusical.MODID);
    }

    public static synchronized void cargar() {
        DATOS.clear();
        try {
            Path d = carpeta(), f = d.resolve("regalo.txt");
            if (!Files.exists(f)) {
                Files.createDirectories(d);
                for (String n : new String[]{"regalo.txt", "ella.png", "el.png", "foto.png"}) {
                    try (InputStream in = Regalo.class.getResourceAsStream("/ejemplo/" + n)) {
                        if (in != null && !Files.exists(d.resolve(n))) {
                            Files.copy(in, d.resolve(n));
                        }
                    }
                }
            }
            for (String l : Files.readString(f, StandardCharsets.UTF_8).replace("\uFEFF", "").split("\r?\n")) {
                l = l.trim();
                int i = l.indexOf('=');
                if (!l.startsWith("#") && i > 0) {
                    DATOS.put(l.substring(0, i).trim().toLowerCase(Locale.ROOT), l.substring(i + 1).trim());
                }
            }
        } catch (Exception e) {
            CajitaMusical.LOG.warn("Cajita musical: no se pudo leer regalo.txt ({}); se usan los datos de ejemplo", e.toString());
        }
    }

    private static synchronized String de(String k, String si) {
        String v = DATOS.get(k);
        return v == null || v.isEmpty() ? si : v;
    }

    public static String nombre(int i) {
        String n = de(i == 0 ? "nombre_1" : "nombre_2", i == 0 ? "ANA" : "LEO").toUpperCase(Locale.forLanguageTag("es"));
        return n.length() > 14 ? n.substring(0, 14) : n;
    }

    public static String skin(int i) {
        return de(i == 0 ? "skin_1" : "skin_2", i == 0 ? "ella.png" : "el.png");
    }

    /** ¿Brazos delgados? */
    public static boolean delgados(int i) {
        String s = de(i == 0 ? "brazos_1" : "brazos_2", i == 0 ? "delgados" : "normales").toLowerCase(Locale.ROOT);
        return s.startsWith("d") || s.equals("slim");
    }

    public static String fecha() {
        String v = DATOS.get("fecha");        // vacía = sin fecha
        return v == null ? "14 de febrero" : v;
    }

    /** banca, mascota, foto, o el nombre de un archivo .nbt (una construcción guardada con el bloque de estructura). */
    public static String recuerdo(int i) {
        return de("recuerdo_" + (i + 1), new String[]{"banca", "mascota", "foto"}[i]).toLowerCase(Locale.ROOT);
    }

    public static String foto() {
        return de("foto", "foto.png");
    }

    public static String mascota() {
        return de("mascota", "perro cafe").toLowerCase(Locale.ROOT);
    }

    public static String carta() {
        return de("carta", "Gracias por ser mi lugar favorito.").replace("\\n", "\n");
    }

    public static String melodia() {
        return de("melodia", "canon");
    }

    /** La hora y el clima cambian mientras dura (solo a la vista). */
    public static boolean shaders() {
        return !de("shaders", "si").toLowerCase(Locale.ROOT).startsWith("n");
    }
}
