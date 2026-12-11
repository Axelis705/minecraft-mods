package com.diadeplaya;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/dia_de_playa.properties. */
public final class Config {
    /** Dibujar con un palo en la arena. */
    public static boolean dibujos = true;
    /** Pisar un castillo lo derrumba. */
    public static boolean pisarDerrumba = true;
    /** 1 de cada cuántos bloques de arena de playa trae una concha al romperlo. */
    public static int conchaCada = 8;

    private Config() {
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(DiaDePlaya.MODID + ".properties");
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            DiaDePlaya.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        dibujos = !"false".equalsIgnoreCase(p.getProperty("dibujos", "true").trim());
        pisarDerrumba = !"false".equalsIgnoreCase(p.getProperty("pisar_derrumba", "true").trim());
        try {
            conchaCada = Math.max(1, Integer.parseInt(p.getProperty("concha_cada", "8").trim()));
        } catch (NumberFormatException e) {
            conchaCada = 8;
        }
        if (!Files.exists(f)) {
            try {
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    w.write("# Día de playa: true = prendido, false = apagado\n\n"
                            + "# Dibujar en la arena con un palo (mantener clic derecho)\ndibujos=true\n\n"
                            + "# Pisar un castillo de arena lo derrumba (agachado no)\npisar_derrumba=true\n\n"
                            + "# 1 de cada cuántos bloques de arena de playa trae una concha al romperlo\nconcha_cada=8\n");
                }
            } catch (IOException e) {
                DiaDePlaya.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
            }
        }
    }
}
