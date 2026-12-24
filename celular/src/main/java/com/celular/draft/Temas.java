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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Las temáticas de Draft!: cada una es una lista de cartas con su nombre y su poder (de 1 a 10, secreto hasta el final). Las dos primeras
 * son de Minecraft (nombres e imágenes salen del juego); las demás usan imágenes de {@code textures/gui/draft/<tema>/<carta>.png}. El
 * dueño del servidor puede agregar las suyas en {@code config/celular/draft/*.json}.
 */
public final class Temas {
    /** Una carta: su clave (nombre del archivo de su imagen), su nombre (texto o clave de traducción), el objeto que la dibuja y su poder. */
    public record Carta(String id, String nombre, String objeto, int poder) {
    }

    public record Tema(String id, String nombre, List<Carta> cartas) {
    }

    private Temas() {
    }

    private static final Map<String, Tema> DE_FABRICA = new LinkedHashMap<>();
    private static Map<String, Tema> todos;

    private static final String[] MOBS = {"ender_dragon 10", "wither 10", "warden 10", "iron_golem 8", "elder_guardian 8", "ravager 7", "evoker 7",
            "enderman 7", "creeper 7", "ghast 6", "blaze 6", "wither_skeleton 7", "piglin_brute 7", "hoglin 6",
            "zoglin 6", "witch 5", "vindicator 6", "guardian 6", "shulker 6", "skeleton 5", "zombie 4",
            "spider 4", "slime 3", "magma_cube 4", "phantom 5", "drowned 4", "wolf 5", "polar_bear 5",
            "snow_golem 3", "bee 3", "axolotl 4", "goat 3", "llama 2", "chicken 1", "silverfish 1",
            "bat 1"};
    private static final String[] ITEMS = {"netherite_sword 10", "elytra 10", "totem_of_undying 10", "enchanted_golden_apple 10", "trident 8", "bow 7", "crossbow 7",
            "shield 7", "diamond_pickaxe 8", "netherite_chestplate 9", "diamond_helmet 7", "ender_pearl 8", "ender_chest 9", "shulker_box 9",
            "beacon 8", "golden_apple 7", "cooked_beef 5", "water_bucket 8", "lava_bucket 6", "tnt 7", "obsidian 6",
            "flint_and_steel 5", "red_bed 6", "oak_boat 3", "fishing_rod 4", "spyglass 3", "compass 4", "torch 5",
            "iron_sword 5", "leather_boots 2", "wooden_hoe 1", "poisonous_potato 1", "cake 3", "end_crystal 8", "respawn_anchor 7",
            "firework_rocket 6", "netherite_axe 9", "milk_bucket 4"};
    private static final String[] HEROES = {"Iron Man 9", "Spider-Man 9", "Batman 9", "Superman 10", "Wonder Woman 9", "Hulk 9", "Thor 10",
            "Captain America 8", "Flash 9", "Black Panther 8", "Doctor Strange 9", "Wolverine 8", "Deadpool 8", "Aquaman 7",
            "Green Lantern 8", "Scarlet Witch 10", "Ant-Man 6", "Hawkeye 4", "Black Widow 5", "Robin 4", "Cyborg 7",
            "Groot 6", "Star-Lord 5", "Captain Marvel 9", "Vision 8", "Daredevil 6", "Shazam 9", "Batgirl 4",
            "Falcon 5", "Rocket 5", "Storm 8", "Nightwing 6", "Miles Morales 8", "Professor X 9", "Silver Surfer 10",
            "Ghost Rider 8"};
    private static final String[] VILLAINS = {"Thanos 10", "Joker 7", "Loki 8", "Darkseid 10", "Venom 8", "Green Goblin 7", "Magneto 9",
            "Ultron 9", "Lex Luthor 7", "Harley Quinn 5", "Doctor Octopus 6", "Bane 7", "Deathstroke 7", "Hela 9",
            "Red Skull 6", "Mystique 5", "Sandman 6", "Two-Face 4", "Riddler 4", "Penguin 3", "Catwoman 5",
            "Doomsday 10", "Brainiac 8", "Kingpin 6", "Carnage 8", "Mysterio 6", "Rhino 5", "Electro 7",
            "Scarecrow 5", "Poison Ivy 6", "Doctor Doom 10", "Galactus 10", "Killmonger 7", "Vulture 4"};
    private static final String[] ANIME = {"Goku 10", "Vegeta 9", "Naruto 9", "Sasuke 9", "Luffy 9", "Zoro 8", "Saitama 10",
            "Gojo 10", "Sukuna 10", "Levi 7", "Eren 8", "Mikasa 6", "Tanjiro 7", "Nezuko 6",
            "Ichigo 9", "Light Yagami 5", "L 5", "Gon 6", "Killua 7", "Hisoka 7", "Edward Elric 7",
            "Roy Mustang 7", "Deku 8", "Bakugo 7", "All Might 9", "Todoroki 7", "Itachi 9", "Kakashi 8",
            "Madara 10", "Frieza 9", "Piccolo 7", "Gohan 9", "Pikachu 6", "Seiya 7", "Sailor Moon 8",
            "Inuyasha 6"};
    private static final String[] GAMES = {"Mario 8", "Luigi 7", "Bowser 8", "Yoshi 6", "Link 9", "Zelda 8", "Ganondorf 9",
            "Sonic 8", "Tails 5", "Shadow 8", "Kratos 10", "Master Chief 9", "Lara Croft 6", "Kirby 9",
            "Donkey Kong 7", "Samus 8", "Mega Man 7", "Pac-Man 5", "Steve 8", "Creeper 5", "Crash 6",
            "Ryu 7", "Scorpion 8", "Sub-Zero 8", "Cloud 9", "Sephiroth 10", "Geralt 8", "Arthur Morgan 6",
            "CJ 5", "Leon Kennedy 6", "Ezio 7", "Charizard 8", "Mewtwo 10", "Sans 8", "Freddy Fazbear 6",
            "Among Us 2"};
    private static final String[] SOCCER = {"Messi 10", "Cristiano Ronaldo 10", "Mbappé 9", "Haaland 9", "Neymar 8", "Vinícius Jr. 9", "Bellingham 9",
            "Lamine Yamal 9", "Modrić 8", "Kevin De Bruyne 8", "Salah 9", "Lewandowski 8", "Harry Kane 9", "Pedri 8",
            "Rodri 9", "Van Dijk 8", "Courtois 8", "Dibu Martínez 7", "Griezmann 7", "Son 8", "Pelé 10",
            "Maradona 10", "Ronaldinho 9", "Ronaldo Nazário 10", "Zidane 10", "Cruyff 9", "Beckham 8", "Maldini 9",
            "Buffon 8", "Iniesta 9", "Xavi 9", "Roberto Carlos 8", "Hugo Sánchez 8", "Chicharito 5", "Memo Ochoa 6",
            "Cuauhtémoc Blanco 6"};
    private static final String[] FOOD = {"Tacos al pastor 10", "Pizza 9", "Hamburguesa 9", "Sushi 8", "Hot dog 6", "Papas fritas 8", "Helado 8",
            "Chocolate 8", "Tamales 8", "Pozole 9", "Enchiladas 8", "Quesadillas 8", "Ramen 8", "Lasaña 8",
            "Pastel 7", "Donas 7", "Palomitas 6", "Nachos 7", "Burrito 7", "Alitas 8", "Pollo frito 9",
            "Ensalada 3", "Brócoli 1", "Churros 8", "Pan dulce 7", "Sopa 4", "Ceviche 7", "Waffles 7",
            "Galletas 7", "Elote 8", "Sandía 6", "Mole 8", "Chilaquiles 9", "Flan 6", "Torta 7",
            "Mango con chile 8"};

    static {
        List<Carta> l = new ArrayList<>();
        for (String s : MOBS) {
            String k = clave(s);
            l.add(new Carta(k, "entity.minecraft." + k, objetoDe(k), poder(s)));
        }
        fabrica("mobs", l);
        l = new ArrayList<>();
        for (String s : ITEMS) {
            String k = clave(s);
            boolean bloque = Arrays.asList("ender_chest", "shulker_box", "beacon", "tnt", "obsidian", "red_bed", "torch", "cake", "respawn_anchor").contains(k);
            l.add(new Carta(k, (bloque ? "block" : "item") + ".minecraft." + k, "minecraft:" + k, poder(s)));
        }
        fabrica("items", l);
        nombres("heroes", HEROES);
        nombres("villains", VILLAINS);
        nombres("anime", ANIME);
        nombres("games", GAMES);
        nombres("soccer", SOCCER);
        nombres("food", FOOD);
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

    private static void fabrica(String id, List<Carta> l) {
        DE_FABRICA.put(id, new Tema(id, "celular.draft.theme." + id, l));
    }

    private static void nombres(String id, String[] lista) {
        List<Carta> l = new ArrayList<>();
        for (String s : lista) {
            String n = clave(s);
            l.add(new Carta(archivo(n), n, "", poder(s)));
        }
        fabrica(id, l);
    }

    private static String clave(String s) {
        return s.substring(0, s.lastIndexOf(' '));
    }

    private static int poder(String s) {
        return Integer.parseInt(s.substring(s.lastIndexOf(' ') + 1));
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
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("LEEME.txt"), """
                        Aquí puedes hacer tus propias temáticas de Draft! (una por archivo .json, por ejemplo mis_amigos.json):

                        { "nombre": "Mis amigos",
                          "cartas": [ {"nombre": "Axelis", "poder": 10}, {"nombre": "Odette", "poder": 9} ] }

                        Pon al menos 12 cartas (30 o más si van a jugar 6). El poder va de 1 a 10 y nadie lo ve hasta el final.
                        Imágenes: .minecraft/celular/draft/<archivo sin .json>/<nombre>.png (por ejemplo mis_amigos/odette.png).
                        """, StandardCharsets.UTF_8);
            }
            try (var st = Files.list(dir)) {
                for (Path p : st.filter(q -> q.getFileName().toString().endsWith(".json")).sorted().limit(24).toList()) {
                    uno(p);
                }
            }
        } catch (Exception e) {
            Celular.LOGGER.warn("Draft!: no se pudieron leer las temáticas de {}", dir, e);
        }
    }

    private static void uno(Path p) {
        try {
            JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
            String f = p.getFileName().toString(), id = archivo(f.substring(0, f.length() - 5));
            List<Carta> l = new ArrayList<>();
            for (JsonElement e : o.has("cartas") ? o.getAsJsonArray("cartas") : new JsonArray()) {
                JsonObject c = e.getAsJsonObject();
                String n = c.get("nombre").getAsString().trim();
                if (!n.isEmpty() && l.size() < 120) {
                    l.add(new Carta(archivo(n), n.length() > 32 ? n.substring(0, 32) : n, c.has("objeto") ? c.get("objeto").getAsString() : "",
                            Math.max(1, Math.min(10, c.has("poder") ? c.get("poder").getAsInt() : 5))));
                }
            }
            if (l.size() >= 10) {
                String n = o.has("nombre") ? o.get("nombre").getAsString() : id;
                todos.put(id, new Tema(id, n.length() > 24 ? n.substring(0, 24) : n, l));
            } else {
                Celular.LOGGER.warn("Draft!: la temática {} necesita al menos 10 cartas", p.getFileName());
            }
        } catch (Exception e) {
            Celular.LOGGER.warn("Draft!: no se pudo leer la temática {}", p.getFileName(), e);
        }
    }
}
