package com.dulcessuenos;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/dulces_suenos.properties: cada parte se puede apagar (true = prendido). */
public final class Config {
    public static boolean ovejas = true, camaRevuelta = true, bostezos = true, camas3d = true;
    /** Días de Minecraft sin dormir para empezar a bostezar. */
    public static int diasParaBostezar = 1;

    private Config() {
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(DulcesSuenos.MODID + ".properties");
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            DulcesSuenos.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        ovejas = !"false".equalsIgnoreCase(p.getProperty("ovejas", "true").trim());
        camaRevuelta = !"false".equalsIgnoreCase(p.getProperty("cama_revuelta", "true").trim());
        bostezos = !"false".equalsIgnoreCase(p.getProperty("bostezos", "true").trim());
        camas3d = !"false".equalsIgnoreCase(p.getProperty("camas_con_volumen", "true").trim());
        try {
            diasParaBostezar = Math.max(0, Integer.parseInt(p.getProperty("dias_sin_dormir_para_bostezar", "1").trim()));
        } catch (NumberFormatException e) {
            diasParaBostezar = 1;
        }
        if (!Files.exists(f)) {
            try {
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    w.write("# Dulces sueños: true = prendido, false = apagado\n\n"
                            + "# Ovejitas que saltan la cerca mientras te duermes\novejas=true\n\n"
                            + "# La cama queda revuelta al despertar (agachado y con la mano vacía, clic derecho para tenderla)\ncama_revuelta=true\n\n"
                            + "# Las camas con volumen: almohada esponjada y la cobija que cuelga por los lados y se dobla a los pies\n"
                            + "camas_con_volumen=true\n\n"
                            + "# Bostezos que se contagian cuando llevas días sin dormir\nbostezos=true\n\n"
                            + "# Días de Minecraft sin dormir para empezar a bostezar\ndias_sin_dormir_para_bostezar=1\n");
                }
            } catch (IOException e) {
                DulcesSuenos.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
            }
        }
    }
}
