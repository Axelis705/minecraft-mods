package com.aldeanosvivos;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/aldeanos_vivos.properties: cada parte se puede apagar (true = prendido). */
public final class Config {
    public static boolean escondidas = true, jugarConJugador = true, horizonte = true, golemJuega = true, golemFlores = true, globos = true;

    private Config() {
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(AldeanosVivos.MODID + ".properties");
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            AldeanosVivos.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        escondidas = si(p, "escondidas");
        jugarConJugador = si(p, "jugar_con_el_jugador");
        horizonte = si(p, "mirar_el_horizonte");
        golemJuega = si(p, "golem_juega_con_los_ninos");
        golemFlores = si(p, "golem_regala_flores");
        globos = si(p, "globos_de_dialogo");
        if (!Files.exists(f)) {
            try {
                Files.createDirectories(f.getParent());
                try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                    w.write("# Aldeanos con vida: true = prendido, false = apagado\n\n"
                            + "# Los niños aldeanos juegan a las escondidas entre ellos\nescondidas=true\n\n"
                            + "# Agachado y con la mano vacía, clic derecho a un niño aldeano: te invita a jugar (tú buscas)\njugar_con_el_jugador=true\n\n"
                            + "# Los aldeanos se sientan en las orillas a mirar el horizonte (sobre todo al atardecer)\nmirar_el_horizonte=true\n\n"
                            + "# El golem de hierro juega con los niños (los avienta poquito hacia arriba)\ngolem_juega_con_los_ninos=true\n\n"
                            + "# El golem de hierro te regala una flor (por ejemplo, después de que lo reparas)\ngolem_regala_flores=true\n\n"
                            + "# Globitos con lo que dicen los niños (los números al contar, \"¡te encontré!\"...)\nglobos_de_dialogo=true\n");
                }
            } catch (IOException e) {
                AldeanosVivos.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
            }
        }
    }

    private static boolean si(Properties p, String k) {
        return !"false".equalsIgnoreCase(p.getProperty(k, "true").trim());
    }
}
