package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo que recuerda la serie, en {@code <mundo>/axelismon/serie.json}: el día, el tiempo jugado, las minas y los giros de la ruleta. */
public final class Datos {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Fecha (AAAA-MM-DD) del día 1; vacío = la serie no ha empezado. */
    public String inicio = "";
    /** Días que se sumaron o restaron a mano. */
    public int ajuste;
    /** Si no es 0, la serie está en pausa en ese día. */
    public int pausadaEn;
    public Map<String, Jugador> jugadores = new HashMap<>();
    public Map<String, Zona> minas = new HashMap<>();

    public static final class Jugador {
        public String nombre = "";
        /** A qué día pertenecen los segundos usados. */
        public String fecha = "";
        public long segundos;
        /** Segundos regalados (o quitados) para ese día. */
        public long extra;
        public String ultimoGiro = "";
        public int girosExtra;
        /** Premio ya ganado que falta entregar (si se desconectó a medio giro). */
        public Ruleta.Premio pendiente;
    }

    public static final class Zona {
        public String mundo = "";
        public int[] min = new int[3];
        public int[] max = new int[3];
        /** Minerales rotos: "x y z" → cuándo vuelven (milisegundos). */
        public Map<String, Long> pendientes = new HashMap<>();

        public List<String> listos(long ahora) {
            List<String> l = new ArrayList<>();
            pendientes.forEach((k, v) -> {
                if (v <= ahora) {
                    l.add(k);
                }
            });
            return l;
        }
    }

    private static Datos actual = new Datos();
    private static Path archivo;
    private static boolean sucio;

    public static Datos get() {
        return actual;
    }

    public static Jugador jugador(java.util.UUID id) {
        return actual.jugadores.computeIfAbsent(id.toString(), k -> new Jugador());
    }

    public static void cambio() {
        sucio = true;
    }

    public static void abrir(MinecraftServer s) {
        archivo = s.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("serie.json");
        actual = new Datos();
        if (Files.exists(archivo)) {
            try {
                Datos d = GSON.fromJson(Files.readString(archivo, StandardCharsets.UTF_8), Datos.class);
                if (d != null) {
                    actual = d;
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer {}: {}. Se guarda aparte como serie.json.danado", archivo, e.toString());
                try {
                    Files.copy(archivo, archivo.resolveSibling("serie.json.danado"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignorado) {
                    // ya se avisó arriba
                }
            }
        }
    }

    public static void guardar(boolean siempre) {
        if (archivo == null || !(sucio || siempre)) {
            return;
        }
        sucio = false;
        try {
            Files.createDirectories(archivo.getParent());
            Path tmp = archivo.resolveSibling("serie.json.tmp");
            Files.writeString(tmp, GSON.toJson(actual), StandardCharsets.UTF_8);
            Files.move(tmp, archivo, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            sucio = true;
            Axelismon.LOG.error("[Axelismon] No se pudo guardar {}: {}", archivo, e.toString());
        }
    }
}
