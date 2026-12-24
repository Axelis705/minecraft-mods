package com.celular.draft;

import com.celular.Celular;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Las temáticas de Draft!: cada una es una lista de cartas y diez preguntas cortas ("¿Cuál nada mejor?"). En cada partida salen al azar
 * algunas y cada carta vale de 0 a 10 000 según qué tan buena respuesta es (secreto hasta que se voltea): por eso el Ender Dragon a veces
 * vale menos que un ajolote. Las dos primeras son de Minecraft (los nombres salen del juego); las imágenes están en
 * {@code textures/gui/draft/<tema>/<carta>.png|jpg}. El dueño del servidor puede agregar las suyas en {@code config/celular/draft/*.json}.
 */
public final class Temas {
    /**
     * Una carta: su clave (nombre del archivo de su imagen), su nombre (texto o clave de traducción), el objeto que la dibuja y cuántos
     * puntos da en cada pregunta de su temática (de 0 a 10 000).
     */
    public record Carta(String id, String nombre, String objeto, int[] puntos) {
        public int puntos(int pregunta) {
            return puntos.length == 0 ? MAXIMO / 2 : puntos[Math.floorMod(pregunta, puntos.length)];
        }
    }

    /** {@code preguntas}: textos o claves de traducción, en el orden de los puntos de cada carta. */
    public record Tema(String id, String nombre, List<String> preguntas, List<Carta> cartas) {
        /** Cuánto vale en promedio una carta con esa pregunta (los bots lo usan para saber si una es buena). */
        public double promedio(int pregunta) {
            return cartas.stream().mapToInt(c -> c.puntos(pregunta)).average().orElse(MAXIMO / 2.0);
        }
    }

    private Temas() {
    }

    private static final Map<String, Tema> DE_FABRICA = new LinkedHashMap<>();
    private static Map<String, Tema> todos;
    private static final List<String> BLOQUES = List.of("ender_chest", "shulker_box", "beacon", "tnt", "obsidian", "red_bed", "torch", "cake", "respawn_anchor");

    /** Preguntas de cada temática; en una partida salen al azar algunas de ellas. */
    public static final int PREGUNTAS = 10, MAXIMO = 10_000;

    static {
        for (String t : new String[]{"mobs", "items", "heroes", "villains", "anime", "games", "soccer", "food"}) {
            deFabrica(t);
        }
    }

    /**
     * Las de fábrica están en {@code /celular/draft/<tema>.txt}: "nombre|diez números", uno por pregunta, de 0 a 100. Aquí se vuelven de 0 a
     * 10 000 con sus últimas cifras propias (siempre las mismas para esa carta), para que casi nunca haya empates.
     */
    private static void deFabrica(String tema) {
        List<Carta> l = new ArrayList<>();
        try (var in = Temas.class.getResourceAsStream("/celular/draft/" + tema + ".txt")) {
            for (String r : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (r.isBlank() || r.startsWith("#")) {
                    continue;
                }
                String n = r.substring(0, r.indexOf('|')), id = tema.equals("mobs") || tema.equals("items") ? n : archivo(n);
                String[] v = r.substring(r.indexOf('|') + 1).trim().split("\\s+");
                int[] pt = new int[v.length];
                for (int i = 0; i < v.length; i++) {
                    int base = Integer.parseInt(v[i]) * 100;
                    pt[i] = base == 0 ? 0 : base >= MAXIMO ? MAXIMO : base - Math.floorMod((id + "/" + i).hashCode() * 31, 97);
                }
                switch (tema) {
                    case "mobs" -> l.add(new Carta(id, "entity.minecraft." + id, objetoDe(id), pt));
                    case "items" -> l.add(new Carta(id, (BLOQUES.contains(id) ? "block" : "item") + ".minecraft." + id, "minecraft:" + id, pt));
                    default -> l.add(new Carta(id, n, "", pt));
                }
            }
        } catch (Exception e) {
            Celular.LOGGER.error("Draft!: no se pudo leer la temática {}", tema, e);
        }
        DE_FABRICA.put(tema, new Tema(tema, "celular.draft.theme." + tema,
                java.util.stream.IntStream.range(0, PREGUNTAS).mapToObj(i -> "celular.draft.q." + tema + "." + i).toList(), l));
    }

    private static String objetoDe(String mob) {
        return switch (mob) {
            case "ender_dragon" -> "minecraft:dragon_head";
            case "wither" -> "minecraft:nether_star";
            case "iron_golem" -> "minecraft:iron_block";
            case "snow_golem" -> "minecraft:carved_pumpkin";
            case "creeper", "zombie" -> "minecraft:" + mob + "_head";
            case "skeleton", "wither_skeleton" -> "minecraft:" + mob + "_skull";
            default -> "minecraft:" + mob + "_spawn_egg";
        };
    }

    /** "Kevin De Bruyne" → "kevin_de_bruyne": así se llama el archivo de su imagen. */
    public static String archivo(String nombre) {
        String s = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        return s.isEmpty() ? "c" + Integer.toHexString(nombre.hashCode()) : s;
    }

    // ------------------------------------------------------------------ las del servidor

    public static synchronized Map<String, Tema> todos() {
        if (todos == null) {
            todos = new LinkedHashMap<>(DE_FABRICA);
            leer(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("celular").resolve("draft"));
        }
        return todos;
    }

    /** Se vuelven a leer la próxima vez (al abrir otro mundo). */
    public static synchronized void olvidar() {
        todos = null;
    }

    public static Tema tema(String id) {
        Tema t = todos().get(id);
        return t == null ? DE_FABRICA.get("mobs") : t;
    }

    private static void leer(Path dir) {
        try {
            Files.createDirectories(dir);
            // siempre el de esta versión (las instrucciones cambian)
            Files.writeString(dir.resolve("LEEME.txt"), """
                        Aquí puedes hacer tus propias temáticas de Draft! (una por archivo .json, por ejemplo mis_amigos.json):

                        { "nombre": "Mis amigos",
                          "preguntas": [ "¿Quién construye mejor?", "¿Quién se pierde más?" ],
                          "cartas": [ {"nombre": "Axelis", "puntos": [9500, 3000]}, {"nombre": "Odette", "puntos": [8200, 9100]} ] }

                        En el Duelo salen cinco de tus preguntas al azar (lo mejor es poner diez); en Clásico, una. "puntos" lleva un número
                        por pregunta, en el mismo orden, de 0 a 10000 (nadie los ve hasta que se voltea la carta). Pon al menos 12 cartas
                        (30 o más si van a jugar 6). Los archivos de antes, con puntos de 1 a 10, también sirven.
                        Imágenes: .minecraft/celular/draft/<archivo sin .json>/<nombre>.png (por ejemplo mis_amigos/odette.png).
                        """, StandardCharsets.UTF_8);
            try (var st = Files.list(dir)) {
                for (Path p : st.filter(q -> q.getFileName().toString().endsWith(".json")).sorted().limit(24).toList()) {
                    uno(p);
                }
            }
        } catch (Exception e) {
            Celular.LOGGER.warn("Draft!: no se pudieron leer las temáticas de {}", dir, e);
        }
    }

    private static int nota(int n) {
        return Math.max(0, Math.min(MAXIMO, n));
    }

    private static void uno(Path p) {
        try {
            JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
            String f = p.getFileName().toString(), id = archivo(f.substring(0, f.length() - 5));
            List<Carta> l = new ArrayList<>();
            List<String> qs = new ArrayList<>();
            for (JsonElement e : o.has("preguntas") ? o.getAsJsonArray("preguntas") : new JsonArray()) {
                String q = e.getAsString().trim();
                if (!q.isEmpty() && qs.size() < 40) {
                    qs.add(q.length() > 70 ? q.substring(0, 70) : q);
                }
            }
            if (qs.isEmpty()) {
                qs.add("celular.draft.q.best");
            }
            JsonArray todas = o.has("cartas") ? o.getAsJsonArray("cartas") : new JsonArray();
            // los archivos de antes iban de 1 a 10
            int mayor = 0;
            for (JsonElement e : todas) {
                JsonObject c = e.getAsJsonObject();
                mayor = Math.max(mayor, c.has("poder") ? c.get("poder").getAsInt() : 0);
                for (JsonElement q : c.has("puntos") && c.get("puntos").isJsonArray() ? c.getAsJsonArray("puntos") : new JsonArray()) {
                    mayor = Math.max(mayor, q.getAsInt());
                }
            }
            int por = mayor <= 10 ? 1000 : 1;
            for (JsonElement e : todas) {
                JsonObject c = e.getAsJsonObject();
                String n = c.get("nombre").getAsString().trim();
                if (!n.isEmpty() && l.size() < 120) {
                    // un número por pregunta; con "poder" (como antes), el mismo para todas
                    int[] pt = new int[qs.size()];
                    java.util.Arrays.fill(pt, nota(c.has("poder") ? c.get("poder").getAsInt() * por : MAXIMO / 2));
                    if (c.has("puntos") && c.get("puntos").isJsonArray()) {
                        JsonArray a = c.getAsJsonArray("puntos");
                        for (int i = 0; i < Math.min(pt.length, a.size()); i++) {
                            pt[i] = nota(a.get(i).getAsInt() * por);
                        }
                    }
                    l.add(new Carta(archivo(n), n.length() > 32 ? n.substring(0, 32) : n, c.has("objeto") ? c.get("objeto").getAsString() : "", pt));
                }
            }
            if (l.size() >= 10) {
                String n = o.has("nombre") ? o.get("nombre").getAsString() : id;
                todos.put(id, new Tema(id, n.length() > 24 ? n.substring(0, 24) : n, List.copyOf(qs), l));
            } else {
                Celular.LOGGER.warn("Draft!: la temática {} necesita al menos 10 cartas", p.getFileName());
            }
        } catch (Exception e) {
            Celular.LOGGER.warn("Draft!: no se pudo leer la temática {}", p.getFileName(), e);
        }
    }
}
