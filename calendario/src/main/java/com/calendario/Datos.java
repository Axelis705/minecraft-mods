package com.calendario;

import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Evento;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lo que guarda el calendario de cada mundo, en calendario.json dentro de la carpeta del mundo: los cumpleaños (solo día y mes), quién
 * prefirió no decirlo, los eventos del servidor y el último día que se le festejó a cada quien (para no repetir la fiesta).
 */
public final class Datos {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static MinecraftServer server;
    private static Path archivo;
    private static final Map<UUID, Cumple> CUMPLES = new LinkedHashMap<>();
    private static final Set<UUID> NO_QUIERE = new HashSet<>();
    private static final List<Evento> EVENTOS = new ArrayList<>();
    private static final Map<UUID, String> FESTEJADO = new HashMap<>();

    private Datos() {
    }

    /** Se carga solo la primera vez que se usa en cada servidor (o mundo). */
    private static void listo(MinecraftServer s) {
        if (s == server) {
            return;
        }
        server = s;
        archivo = s.getWorldPath(LevelResource.ROOT).resolve(Calendario.MODID + ".json");
        CUMPLES.clear();
        NO_QUIERE.clear();
        EVENTOS.clear();
        FESTEJADO.clear();
        if (!Files.exists(archivo)) {
            return;
        }
        try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            if (o.has("cumples")) {
                for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("cumples").entrySet()) {
                    JsonObject c = en.getValue().getAsJsonObject();
                    UUID id = UUID.fromString(en.getKey());
                    int dia = c.get("dia").getAsInt(), mes = c.get("mes").getAsInt();
                    if (Fechas.valida(dia, mes)) {
                        CUMPLES.put(id, new Cumple(id, c.has("nombre") ? c.get("nombre").getAsString() : "?", dia, mes));
                    }
                }
            }
            if (o.has("no_quiere")) {
                for (JsonElement e : o.getAsJsonArray("no_quiere")) {
                    NO_QUIERE.add(UUID.fromString(e.getAsString()));
                }
            }
            if (o.has("eventos")) {
                for (JsonElement e : o.getAsJsonArray("eventos")) {
                    JsonObject ev = e.getAsJsonObject();
                    int dia = ev.get("dia").getAsInt(), mes = ev.get("mes").getAsInt();
                    if (Fechas.valida(dia, mes)) {
                        EVENTOS.add(new Evento(dia, mes, ev.get("texto").getAsString()));
                    }
                }
            }
            if (o.has("festejado")) {
                for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("festejado").entrySet()) {
                    FESTEJADO.put(UUID.fromString(en.getKey()), en.getValue().getAsString());
                }
            }
        } catch (IOException | RuntimeException e) {
            Calendario.LOGGER.warn("No se pudo leer {}: {}", archivo, e.toString());
        }
    }

    private static void guardar() {
        JsonObject o = new JsonObject();
        JsonObject cs = new JsonObject();
        for (Cumple c : CUMPLES.values()) {
            JsonObject j = new JsonObject();
            j.addProperty("nombre", c.nombre());
            j.addProperty("dia", c.dia());
            j.addProperty("mes", c.mes());
            cs.add(c.id().toString(), j);
        }
        o.add("cumples", cs);
        JsonArray nq = new JsonArray();
        NO_QUIERE.forEach(u -> nq.add(u.toString()));
        o.add("no_quiere", nq);
        JsonArray ev = new JsonArray();
        for (Evento e : EVENTOS) {
            JsonObject j = new JsonObject();
            j.addProperty("dia", e.dia());
            j.addProperty("mes", e.mes());
            j.addProperty("texto", e.texto());
            ev.add(j);
        }
        o.add("eventos", ev);
        JsonObject fe = new JsonObject();
        FESTEJADO.forEach((u, d) -> fe.addProperty(u.toString(), d));
        o.add("festejado", fe);
        try {
            Files.createDirectories(archivo.getParent());
            Path tmp = archivo.resolveSibling(archivo.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(o, w);
            }
            Files.move(tmp, archivo, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Calendario.LOGGER.warn("No se pudo guardar {}: {}", archivo, e.toString());
        }
    }

    public static List<Cumple> cumples(MinecraftServer s) {
        listo(s);
        return new ArrayList<>(CUMPLES.values());
    }

    public static Cumple cumple(MinecraftServer s, UUID id) {
        listo(s);
        return CUMPLES.get(id);
    }

    public static boolean noQuiere(MinecraftServer s, UUID id) {
        listo(s);
        return NO_QUIERE.contains(id);
    }

    public static void ponerCumple(MinecraftServer s, UUID id, String nombre, int dia, int mes) {
        listo(s);
        CUMPLES.put(id, new Cumple(id, nombre, dia, mes));
        NO_QUIERE.remove(id);
        guardar();
    }

    /** Si cambió su nombre de jugador, el calendario lo actualiza. */
    public static void nombre(MinecraftServer s, UUID id, String nombre) {
        listo(s);
        Cumple c = CUMPLES.get(id);
        if (c != null && !c.nombre().equals(nombre)) {
            CUMPLES.put(id, new Cumple(id, nombre, c.dia(), c.mes()));
            guardar();
        }
    }

    public static void prefiereNoDecir(MinecraftServer s, UUID id) {
        listo(s);
        CUMPLES.remove(id);
        NO_QUIERE.add(id);
        guardar();
    }

    public static List<Evento> eventos(MinecraftServer s) {
        listo(s);
        return new ArrayList<>(EVENTOS);
    }

    public static void agregarEvento(MinecraftServer s, Evento e) {
        listo(s);
        EVENTOS.add(e);
        guardar();
    }

    public static boolean quitarEvento(MinecraftServer s, int i) {
        listo(s);
        if (i < 0 || i >= EVENTOS.size()) {
            return false;
        }
        EVENTOS.remove(i);
        guardar();
        return true;
    }

    public static String festejado(MinecraftServer s, UUID id) {
        listo(s);
        return FESTEJADO.getOrDefault(id, "");
    }

    public static void festejar(MinecraftServer s, UUID id, String dia) {
        listo(s);
        FESTEJADO.put(id, dia);
        guardar();
    }

    /** Para las pruebas: vuelve a leer el archivo del disco. */
    public static void recargar(MinecraftServer s) {
        server = null;
        listo(s);
    }
}
