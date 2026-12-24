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
 * Las temáticas de Draft!: cada una es una lista de cartas y diez preguntas ("¿Cuál nadaría más rápido?"). En cada partida sale una
 * pregunta y cada carta vale de 1 a 10 según qué tan buena respuesta es (secreto hasta el final): por eso el Ender Dragon a veces vale
 * menos que un ajolote. Las dos primeras son de Minecraft (los nombres salen del juego); las imágenes están en
 * {@code textures/gui/draft/<tema>/<carta>.png|jpg}. El dueño del servidor puede agregar las suyas en {@code config/celular/draft/*.json}.
 */
public final class Temas {
    /**
     * Una carta: su clave (nombre del archivo de su imagen), su nombre (texto o clave de traducción), el objeto que la dibuja y cuántos
     * puntos da en cada pregunta de su temática (de 1 a 10).
     */
    public record Carta(String id, String nombre, String objeto, int[] puntos) {
        public int puntos(int pregunta) {
            return puntos.length == 0 ? 5 : puntos[Math.floorMod(pregunta, puntos.length)];
        }
    }

    /** {@code preguntas}: textos o claves de traducción, en el orden de los puntos de cada carta. */
    public record Tema(String id, String nombre, List<String> preguntas, List<Carta> cartas) {
        /** Cuánto vale en promedio una carta con esa pregunta (los bots lo usan para saber si una es buena). */
        public double promedio(int pregunta) {
            return cartas.stream().mapToInt(c -> c.puntos(pregunta)).average().orElse(5);
        }
    }

    private Temas() {
    }

    private static final Map<String, Tema> DE_FABRICA = new LinkedHashMap<>();
    private static Map<String, Tema> todos;

    public static final int PREGUNTAS = 10;

    // Cada carta: nombre y sus puntos en las diez preguntas (celular.draft.q.<tema>.0 a .9), una cifra por pregunta; A = 10.

    // nadar, pelear, volar, dar miedo, mascota, correr, aguantar golpes, esconderse, cuidar la casa, vivir en el Nether
    private static final String[] MOBS = {"ender_dragon 2AA929A166", "wither 1A9A16A15A", "warden 3A1A17A585", "iron_golem 18137391A4",
            "elder_guardian 9718118571", "ravager 2818279174", "evoker 2717144573", "enderman 1739296758", "creeper 3718244863", "ghast 168723225A",
            "blaze 167614436A", "wither_skeleton 271816447A", "piglin_brute 3816267389", "hoglin 2716277269", "zoglin 271817725A",
            "witch 3617245563", "vindicator 3717165473", "guardian 9616216661", "shulker 1624317982", "skeleton 3516243462", "zombie 3416134342",
            "spider 4427273742", "slime 3312624422", "magma_cube 241433533A", "phantom 2598283333", "drowned 8518144641", "wolf 6513A84592",
            "polar_bear 8614576471", "snow_golem 1211721541", "bee 1272862842", "axolotl A311A23721", "goat 4421673352", "llama 4311655252",
            "chicken 5131641711", "silverfish 2115152A12", "bat 1164471912"};
    // caída, daño, isla desierta, Nether, difícil de conseguir, broma, fondo del mar, regalo, escapar, protegerte
    private static final String[] ITEMS = {"netherite_sword 1A78923927", "elytra A1564422A2", "totem_of_undying 8189838959",
            "enchanted_golden_apple 4179A29A38", "trident 197484A985", "bow 1786351516", "crossbow 1867452516", "shield 115822342A",
            "diamond_pickaxe 2597625843", "netherite_chestplate 3159A1392A", "diamond_helmet 2146625718", "ender_pearl 52566816A4",
            "ender_chest 1155652712", "shulker_box 1176852912", "beacon 1143A35934", "golden_apple 3167527627", "cooked_beef 2195133422",
            "water_bucket A281272266", "lava_bucket 18533A1217", "tnt 193433242A", "obsidian 1137452218", "flint_and_steel 1588191224",
            "red_bed 5681161412", "oak_boat 81A1157272", "fishing_rod 11A2275311", "spyglass 1142432511", "compass 1151222321", "torch 1182124115",
            "iron_sword 1776222416", "leather_boots 2132122213", "wooden_hoe 1141141111", "poisonous_potato 1221491111", "cake 1162482811",
            "end_crystal 1A15872613", "respawn_anchor 1919761412", "firework_rocket 3443381781", "netherite_axe 1A98923826", "milk_bucket 1143141214"};
    // volar, sin poderes, inteligente, carrera, cargar, mejor amigo, chistes, misterio, bucear, colarse
    private static final String[] HEROES = {"Iron Man 82A7769853", "Spider-Man 35978AA738", "Batman 3AA3442A4A", "Superman A379A94693",
            "Wonder Woman 8978994664", "Hulk 4285A54461", "Thor 9857987351", "Captain America 18766A4635", "Flash 338A499947",
            "Black Panther 2997674839", "Doctor Strange 7396656968", "Wolverine 1955644625", "Deadpool 184555A435", "Aquaman 37578754A3",
            "Green Lantern 9568876683", "Scarlet Witch 7365852555", "Ant-Man 258389963A", "Hawkeye 1953377627", "Black Widow 1A8436493A",
            "Robin 1883387938", "Cyborg 5496786862", "Groot 3332896132", "Star-Lord 6654279434", "Captain Marvel A769965572", "Vision 82A7872879",
            "Daredevil 1974374939", "Shazam 9139988262", "Batgirl 1893386938", "Falcon 6765395525", "Rocket 5493158536", "Storm 7676472544",
            "Nightwing 1984398939", "Miles Morales 348779863A", "Professor X 11A1183A16", "Silver Surfer A38A951582", "Ghost Rider 3648722431"};
    // plan, miedo, pelea, disfraz, dinero, robar un banco, volverse bueno, estilo, escapar de la cárcel, broma
    private static final String[] VILLAINS = {"Thanos A9A1763891", "Joker 8A4749199A", "Loki 857A8899A9", "Darkseid 8AA1951691", "Venom 3988169885",
            "Green Goblin 7867874677", "Magneto 86936A88A2", "Ultron 7894382693", "Lex Luthor A434A63773", "Harley Quinn 4456379A8A",
            "Doctor Octopus 8563588673", "Bane 7783483782", "Deathstroke 8786784881", "Hela 6993741A82", "Red Skull 8954751451",
            "Mystique 755A497898", "Sandman 3578289394", "Two-Face 5632686753", "Riddler 8324474668", "Penguin 7321983754", "Catwoman 62476A9986",
            "Doomsday 19A1141271", "Brainiac 9795461481", "Kingpin 8651A73771", "Carnage 3A87151785", "Mysterio 8439474679", "Rhino 1461266242",
            "Electro 3583285594", "Scarecrow 6A25342556", "Poison Ivy 6464348964", "Doctor Doom A7A5A44991", "Galactus 59A13136A1",
            "Killmonger 8574676951", "Vulture 6442495462"};
    // comer, correr, examen, pelea, mejor amigo, enojarse, guardar un secreto, perderse, estilo, sin poderes
    private static final String[] ANIME = {"Goku A92A933869", "Vegeta 99694A6488", "Naruto 9829A73766", "Sasuke 3899369297", "Luffy A719A51976",
            "Zoro 6728858A99", "Saitama 6A3A646749", "Gojo 6A9A7162A7", "Sukuna 897A165298", "Levi 387766919A", "Eren 5648598475",
            "Mikasa 488685928A", "Tanjiro 6767A32378", "Nezuko 273685A682", "Ichigo 6989877487", "Light Yagami 33A5149184", "L 94A551A377",
            "Gon 8726A53558", "Killua 8957948299", "Hisoka 37681262A8", "Edward Elric 86A78A6487", "Roy Mustang 4587758297", "Deku 6898A34454",
            "Bakugo 57974A6377", "All Might 5969928293", "Todoroki 5787737386", "Itachi 38A951A1A8", "Kakashi 4898729598", "Madara 398A147199",
            "Frieza 2979185276", "Piccolo 1887859188", "Gohan 89A9954256", "Pikachu 7836A43584", "Seiya 5948855476", "Sailor Moon 9418932892",
            "Inuyasha 7827694376"};
    // saltar, correr, pelea, manejar, zombis, comer, construir, miedo, acertijo, nadar
    private static final String[] GAMES = {"Mario 977A687169", "Luigi A669567167", "Bowser 5488895735", "Yoshi 97585A2136", "Link 56969882A8",
            "Zelda 34756661A4", "Ganondorf 5594853963", "Sonic 8A77871141", "Tails 7848648194", "Shadow 8A98921562", "Kratos 87A3A65987",
            "Master Chief 7699924563", "Lara Croft 86688451A9", "Kirby 84888A3247", "Donkey Kong 8678795425", "Samus 9798933385",
            "Mega Man 6576815163", "Pac-Man 56384A1163", "Steve 236498A176", "Creeper 2451511713", "Crash 9859582222", "Ryu 7582843254",
            "Scorpion 7784912943", "Sub-Zero 7784924756", "Cloud 9699842264", "Sephiroth A8A3A12975", "Geralt 5592A74597",
            "Arthur Morgan 3465888454", "CJ 465A793337", "Leon Kennedy 4678A43185", "Ezio 8874753377", "Charizard 7681881621", "Mewtwo 98A2A26894",
            "Sans 4791693881", "Freddy Fazbear 2551971A31", "Among Us 2436234672"};
    // tiro libre, correr, penal, cabeza, portero, regate, pase, defender, festejar, final
    private static final String[] SOCCER = {"Messi A7732AA27A", "Cristiano Ronaldo 899A4862A9", "Mbappé 5A85297289", "Haaland 3999354387",
            "Neymar 98943A9298", "Vinícius Jr. 3A541973A8", "Bellingham 5777388798", "Lamine Yamal 6863199388", "Modrić 857328A749",
            "Kevin De Bruyne 967427A446", "Salah 5984287377", "Lewandowski 66A8366367", "Harry Kane 54A7568345", "Pedri 4553199658",
            "Rodri 4467269939", "Van Dijk 5869448A48", "Courtois 1318A15549", "Dibu Martínez 1327A255AA", "Griezmann 76562786A8", "Son 6974287486",
            "Pelé 79896A929A", "Maradona 98745AA28A", "Ronaldinho A8842AA1A8", "Ronaldo Nazário 6A862A618A", "Zidane 85972AA46A",
            "Cruyff 68752A9457", "Beckham A57426A577", "Maldini 2848357A39", "Buffon 1318A15559", "Iniesta 55521AA57A", "Xavi 845218A549",
            "Roberto Carlos AA75277868", "Hugo Sánchez 77A93752A7", "Chicharito 2859244365", "Memo Ochoa 1318914568", "Cuauhtémoc Blanco 93A63992A7"};
    // pica, llena, saludable, frío, fiesta, ensucia, desayuno, dulce, cine, difícil de preparar
    private static final String[] FOOD = {"Tacos al pastor 8856A93237", "Pizza 3936A62166", "Hamburguesa 2935881155", "Sushi 3581621249",
            "Hot dog 3625861292", "Papas fritas 2514851183", "Helado 1221871975", "Chocolate 1337763996", "Tamales 595973A319", "Pozole 7A7A832119",
            "Enchiladas 8857558116", "Quesadillas 4756548132", "Ramen 686A341218", "Lasaña 1948531118", "Pastel 1513A54A28", "Donas 1414778966",
            "Palomitas 22627413A1", "Nachos 75249811A2", "Burrito 6957456134", "Alitas 96459A1345", "Pollo frito 4836891146", "Ensalada 13A1212211",
            "Brócoli 12A2111111", "Churros 1419787966", "Pan dulce 152855A848", "Sopa 258A112114", "Ceviche 7491732115", "Waffles 163534A824",
            "Galletas 1327637884", "Elote 7576892452", "Sandía 13A1686721", "Mole 787876251A", "Chilaquiles 884732A114", "Flan 1322612917",
            "Torta 5945666143", "Mango con chile 8381693741"};

    static {
        List<Carta> l = new ArrayList<>();
        for (String s : MOBS) {
            String k = clave(s);
            l.add(new Carta(k, "entity.minecraft." + k, objetoDe(k), puntos(s)));
        }
        fabrica("mobs", l);
        l = new ArrayList<>();
        for (String s : ITEMS) {
            String k = clave(s);
            boolean bloque = Arrays.asList("ender_chest", "shulker_box", "beacon", "tnt", "obsidian", "red_bed", "torch", "cake", "respawn_anchor").contains(k);
            l.add(new Carta(k, (bloque ? "block" : "item") + ".minecraft." + k, "minecraft:" + k, puntos(s)));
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
        DE_FABRICA.put(id, new Tema(id, "celular.draft.theme." + id,
                java.util.stream.IntStream.range(0, PREGUNTAS).mapToObj(i -> "celular.draft.q." + id + "." + i).toList(), l));
    }

    private static void nombres(String id, String[] lista) {
        List<Carta> l = new ArrayList<>();
        for (String s : lista) {
            String n = clave(s);
            l.add(new Carta(archivo(n), n, "", puntos(s)));
        }
        fabrica(id, l);
    }

    private static String clave(String s) {
        return s.substring(0, s.lastIndexOf(' '));
    }

    private static int[] puntos(String s) {
        return s.substring(s.lastIndexOf(' ') + 1).chars().map(c -> Character.digit(c, 16)).toArray();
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
                          "cartas": [ {"nombre": "Axelis", "puntos": [10, 3]}, {"nombre": "Odette", "puntos": [8, 9]} ] }

                        En cada partida sale una de tus preguntas. "puntos" lleva un número por pregunta, en el mismo orden, de 1 a 10
                        (nadie los ve hasta el final). Pon al menos 12 cartas (30 o más si van a jugar 6).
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
        return Math.max(1, Math.min(10, n));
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
            for (JsonElement e : o.has("cartas") ? o.getAsJsonArray("cartas") : new JsonArray()) {
                JsonObject c = e.getAsJsonObject();
                String n = c.get("nombre").getAsString().trim();
                if (!n.isEmpty() && l.size() < 120) {
                    // un número por pregunta; con "poder" (como antes), el mismo para todas
                    int[] pt = new int[qs.size()];
                    java.util.Arrays.fill(pt, nota(c.has("poder") ? c.get("poder").getAsInt() : 5));
                    if (c.has("puntos") && c.get("puntos").isJsonArray()) {
                        JsonArray a = c.getAsJsonArray("puntos");
                        for (int i = 0; i < Math.min(pt.length, a.size()); i++) {
                            pt[i] = nota(a.get(i).getAsInt());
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
