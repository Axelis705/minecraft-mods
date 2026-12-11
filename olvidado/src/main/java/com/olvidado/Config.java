package com.olvidado;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Las opciones del mod: config/olvidado.properties (cada mejora se puede apagar). Se crea sola con todo prendido la primera vez y se
 * lee al arrancar. Un archivo simple a propósito: funciona igual en todas las versiones de Minecraft.
 */
public final class Config {
    private static final Map<String, String> AYUDA = new LinkedHashMap<>();
    private static final Properties P = new Properties();

    public static boolean puertasDobles, tocarPuertas, cosecha, cosechaAzada, noPisarCultivos, hojasRapidas, mediaLosa, tumba,
            tumbaSoloDueno, mascotasASalvo, soportesConBrazos, soportesPoses;

    private Config() {
    }

    static {
        AYUDA.put("puertas_dobles", "Las puertas dobles, las rejas y las trampillas de al lado se abren juntas (agachado: solo una)");
        AYUDA.put("tocar_puertas", "Con la mano vacía, el clic izquierdo en una puerta toca la puerta (toc, toc)");
        AYUDA.put("cosecha_con_clic", "Clic derecho en un cultivo maduro: lo cosecha y lo vuelve a plantar");
        AYUDA.put("cosecha_con_azada", "Con una azada en la mano, cosecha 3x3");
        AYUDA.put("no_pisar_cultivos", "Los jugadores ya no destruyen la tierra de cultivo al saltar encima");
        AYUDA.put("hojas_rapidas", "Al cortar un árbol, sus hojas caen en segundos");
        AYUDA.put("media_losa", "En una losa doble, solo se rompe la mitad que miras");
        AYUDA.put("tumba", "Al morir, tus cosas quedan guardadas en una tumba");
        AYUDA.put("tumba_solo_dueno", "Solo el dueño puede abrir su tumba (los operadores en creativo también)");
        AYUDA.put("mascotas_a_salvo", "No lastimas a tus propias mascotas por accidente (agachado sí)");
        AYUDA.put("soportes_con_brazos", "Los soportes de armadura se ponen con brazos");
        AYUDA.put("soportes_poses", "Agachado y con la mano vacía, clic derecho a un soporte cambia su pose");
    }

    public static void cargar() {
        Path f = FMLPaths.CONFIGDIR.get().resolve(Olvidado.MODID + ".properties");
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    P.load(r);
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            Olvidado.LOGGER.warn("No se pudo leer {}: {}", f, e.toString());
        }
        boolean faltaba = false;
        for (String k : AYUDA.keySet()) {
            if (!P.containsKey(k)) {
                P.setProperty(k, "true");
                faltaba = true;
            }
        }
        puertasDobles = b("puertas_dobles");
        tocarPuertas = b("tocar_puertas");
        cosecha = b("cosecha_con_clic");
        cosechaAzada = b("cosecha_con_azada");
        noPisarCultivos = b("no_pisar_cultivos");
        hojasRapidas = b("hojas_rapidas");
        mediaLosa = b("media_losa");
        tumba = b("tumba");
        tumbaSoloDueno = b("tumba_solo_dueno");
        mascotasASalvo = b("mascotas_a_salvo");
        soportesConBrazos = b("soportes_con_brazos");
        soportesPoses = b("soportes_poses");
        if (faltaba) {
            guardar(f);
        }
        if (Olvidado.coreLoTrae()) {
            // el Core ya las hace (con su propio interruptor por jugador): aquí todo apagado
            puertasDobles = tocarPuertas = cosecha = cosechaAzada = noPisarCultivos = hojasRapidas = mediaLosa = tumba = false;
            mascotasASalvo = soportesConBrazos = soportesPoses = false;
        }
    }

    private static boolean b(String k) {
        return !"false".equalsIgnoreCase(P.getProperty(k, "true").trim());
    }

    private static void guardar(Path f) {
        try {
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                w.write("# Lo que Minecraft olvidó: true = prendido, false = apagado. Se lee al abrir el mundo.\n");
                for (var e : AYUDA.entrySet()) {
                    w.write("\n# " + e.getValue() + "\n" + e.getKey() + "=" + P.getProperty(e.getKey(), "true") + "\n");
                }
            }
        } catch (IOException e) {
            Olvidado.LOGGER.warn("No se pudo escribir {}: {}", f, e.toString());
        }
    }
}
