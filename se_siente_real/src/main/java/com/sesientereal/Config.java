package com.sesientereal;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/se_siente_real.properties: cada parte se puede apagar (true = prendido). */
public final class Config {
    public static boolean vertigo = true, nieve = true, aliento = true, eco = true;
    /** Qué tan fuerte se siente el vértigo (0.0 a 1.5). */
    public static float fuerzaVertigo = 1.0F;

    private Config() {
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(SeSienteReal.MODID + ".properties");
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            SeSienteReal.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        vertigo = si(p, "vertigo");
        nieve = si(p, "nieve_encima");
        aliento = si(p, "aliento_en_el_frio");
        eco = si(p, "eco_en_cuevas");
        try {
            fuerzaVertigo = Math.max(0F, Math.min(1.5F, Float.parseFloat(p.getProperty("fuerza_vertigo", "1.0").trim())));
        } catch (NumberFormatException e) {
            fuerzaVertigo = 1.0F;
        }
        if (!Files.exists(f)) {
            try {
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    w.write("# Se siente real: true = prendido, false = apagado\n\n"
                            + "# Vértigo al asomarte a un precipicio (la vista se estira, late el corazón, sopla el viento)\nvertigo=true\n"
                            + "# Qué tan fuerte (0.0 a 1.5)\nfuerza_vertigo=1.0\n\n"
                            + "# Si te quedas quieto mientras nieva, la nieve se te junta encima (y te la sacudes al moverte)\nnieve_encima=true\n\n"
                            + "# En el frío se ve tu aliento\naliento_en_el_frio=true\n\n"
                            + "# En las cuevas lo que escribes en el chat hace eco (más grande la cueva, más eco)\neco_en_cuevas=true\n");
                }
            } catch (IOException e) {
                SeSienteReal.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
            }
        }
    }

    private static boolean si(Properties p, String k) {
        return !"false".equalsIgnoreCase(p.getProperty(k, "true").trim());
    }
}
