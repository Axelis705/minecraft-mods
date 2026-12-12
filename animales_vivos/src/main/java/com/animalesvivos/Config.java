package com.animalesvivos;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/animales_vivos.properties: cada parte se puede apagar (true = prendido). */
public final class Config {
    public static boolean pollitos = true, gallinas = true, ovejasMojadas = true, bienvenida = true, goteo = true, sonrisa = true;
    /** Minutos que tienes que estar lejos de tu mascota para que te reciba al volver. */
    public static int minutosParaExtranar = 2;

    private Config() {
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(AnimalesVivos.MODID + ".properties");
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            AnimalesVivos.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        pollitos = si(p, "pollitos_en_fila");
        gallinas = si(p, "gallinas_protectoras");
        ovejasMojadas = si(p, "ovejas_mojadas");
        bienvenida = si(p, "bienvenida_de_mascotas");
        goteo = si(p, "gotean_al_salir_del_agua");
        sonrisa = si(p, "mascotas_sonrien");
        try {
            minutosParaExtranar = Math.max(0, Integer.parseInt(p.getProperty("minutos_para_extranar", "2").trim()));
        } catch (NumberFormatException e) {
            minutosParaExtranar = 2;
        }
        if (!Files.exists(f)) {
            try {
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    w.write("# Animales con vida: true = prendido, false = apagado\n\n"
                            + "# Los pollitos recién nacidos (o los que alimentas con semillas) te siguen en fila\npollitos_en_fila=true\n\n"
                            + "# Si recoges un huevo cerca de una gallina, te persigue a picotazos\ngallinas_protectoras=true\n\n"
                            + "# Las ovejas se mojan con la lluvia y el agua, caminan más lento y se sacuden al salir\novejas_mojadas=true\n\n"
                            + "# Casi todos los animales (y los jugadores) escurren agua un rato al salir del agua\ngotean_al_salir_del_agua=true\n\n"
                            + "# Tus mascotas te reciben cuando vuelves, aunque estén sentadas\nbienvenida_de_mascotas=true\n\n"
                            + "# Al recibirte, los perros y los gatos sonríen\nmascotas_sonrien=true\n\n"
                            + "# Minutos lejos de una mascota para que te reciba al volver\nminutos_para_extranar=2\n");
                }
            } catch (IOException e) {
                AnimalesVivos.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
            }
        }
    }

    private static boolean si(Properties p, String k) {
        return !"false".equalsIgnoreCase(p.getProperty(k, "true").trim());
    }
}
