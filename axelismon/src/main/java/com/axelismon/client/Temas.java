package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los estilos de las ventanas: normal (el claro), morado y pokemon. Se cambian al instante: cuando el juego pide la textura de una ventana, aquí
 * se le da la del estilo elegido. Las ventanas que no tienen dibujo propio (yunque, pociones, encantamientos...) se pintan con sus colores.
 */
public final class Temas {
    private Temas() {
    }

    public static final List<String> NOMBRES = List.of("normal", "morado", "pokemon");
    /** Las que tienen dibujo propio en cada estilo. */
    private static final Set<String> PROPIAS = Set.of("inventory", "generic_54", "shulker_box", "furnace", "blast_furnace", "smoker",
            "crafting_table", "dispenser", "hopper");
    /** El Pokémon de cada ventana. */
    private static final Map<String, String> ELEMENTO = Map.ofEntries(Map.entry("inventory", "bulbasaur"), Map.entry("generic_54", "squirtle"),
            Map.entry("shulker_box", "mimikyu"), Map.entry("furnace", "charmander"), Map.entry("blast_furnace", "charmander"),
            Map.entry("smoker", "charmander"), Map.entry("crafting_table", "pikachu"), Map.entry("dispenser", "geodude"),
            Map.entry("hopper", "geodude"), Map.entry("anvil", "aron"), Map.entry("brewing_stand", "koffing"),
            Map.entry("enchanting_table", "abra"), Map.entry("grindstone", "machop"), Map.entry("smithing", "tinkatink"),
            Map.entry("stonecutter", "roggenrola"), Map.entry("cartography_table", "hoothoot"), Map.entry("loom", "wooloo"),
            Map.entry("beacon", "staryu"), Map.entry("villager", "meowth"), Map.entry("horse", "ponyta"), Map.entry("crafter", "porygon"));
    /** Donde el botón de la esquina taparía algo de la ventana. */
    private static final Set<String> SIN_BOTON = Set.of("enchanting_table", "loom", "beacon", "crafter");

    /** Los colores del estilo Pokémon en las ventanas que se pintan solas: panel arriba, panel abajo, casillas, luz y contorno. */
    private record Paleta(int arriba, int abajo, int casilla, int luz, int borde) {
    }

    private static final Paleta AZUL = new Paleta(0x4E96D6, 0x2654A0, 0x1C4180, 0xA0C4E8, 0x0C1A3A);
    private static final Map<String, Paleta> PALETAS = Map.ofEntries(
            Map.entry("anvil", new Paleta(0x8C9CB0, 0x4E5C74, 0x333E52, 0xDCE6F0, 0x161C28)),
            Map.entry("brewing_stand", new Paleta(0xA664BE, 0x643080, 0x43205A, 0xE2B4EE, 0x220E30)),
            Map.entry("enchanting_table", new Paleta(0xE06C98, 0x983666, 0x662048, 0xFFC4D8, 0x340C24)),
            Map.entry("grindstone", new Paleta(0xCC6E48, 0x843A2A, 0x58241C, 0xF6C09C, 0x2C100C)),
            Map.entry("smithing", new Paleta(0xEA86AC, 0xA84874, 0x702C50, 0xFFD2E2, 0x38122A)),
            Map.entry("stonecutter", new Paleta(0xA88C62, 0x6C5236, 0x483624, 0xE8D4AC, 0x241A10)),
            Map.entry("cartography_table", new Paleta(0xAA8460, 0x6A4A34, 0x483022, 0xEAD0AC, 0x24160E)),
            Map.entry("loom", new Paleta(0x74B490, 0x3C7460, 0x264E42, 0xCCEED6, 0x10261E)),
            Map.entry("villager", new Paleta(0xD8A648, 0x966622, 0x644216, 0xFFE8A8, 0x301E08)),
            Map.entry("horse", new Paleta(0xE67E42, 0xA24226, 0x6C2A1C, 0xFFD09C, 0x34120A)),
            Map.entry("crafter", new Paleta(0x5CB4C4, 0x2C6C88, 0x1E485E, 0xBEECF2, 0x0C222E)));

    private static int[] rgb(int c) {
        return new int[]{c >> 16 & 255, c >> 8 & 255, c & 255};
    }

    private static Paleta paleta() {
        return ventana == null ? AZUL : PALETAS.getOrDefault(ventana, AZUL);
    }
    private static final String CARPETA = "textures/gui/container/";

    private static final Map<ResourceLocation, ResourceLocation> CAMBIOS = new HashMap<>();
    private static String temaDeCambios = "";
    /** La ventana con casillas que se está dibujando: cuál es y si sus letras deben ir claras. */
    private static String ventana;
    private static boolean letrasClaras;
    private static boolean dentro;

    public static String actual() {
        Config c = Config.actual;
        // la primera vez de cada jugador siempre es la de Pokémon
        if (!Minecraft.getInstance().getUser().getName().equals(c.estiloDe)) {
            return "pokemon";
        }
        String t = c.estiloVentanas;
        return t != null && NOMBRES.contains(t) ? t : "pokemon";
    }

    public static boolean normal() {
        return "normal".equals(actual());
    }

    public static void poner(String tema) {
        Config.actual.estiloVentanas = tema;
        Config.actual.estiloDe = Minecraft.getInstance().getUser().getName();
        Config.guardar();
    }

    public static void siguiente() {
        poner(NOMBRES.get((NOMBRES.indexOf(actual()) + 1) % NOMBRES.size()));
    }

    public static String bonito(String tema) {
        return switch (tema) {
            case "morado" -> "Morado";
            case "pokemon" -> "Pokémon";
            default -> "Normal";
        };
    }

    // ---- mientras se dibuja una ventana

    public static void empieza() {
        ventana = null;
        letrasClaras = false;
        dentro = true;
    }

    public static void termina() {
        dentro = false;
        letrasClaras = false;
    }

    /** El nombre de la ventana si es una de las que llevan nuestro dibujo (inventory, furnace...), o null. */
    public static String ventana() {
        return ventana != null && PROPIAS.contains(ventana) ? ventana : null;
    }

    /** La ventana que se ve, si lleva el botón para cambiar de estilo. */
    public static boolean conBoton(String v) {
        return v != null && ELEMENTO.containsKey(v) && !SIN_BOTON.contains(v);
    }

    /** El nombre de la ventana si tiene un Pokémon, o null. */
    public static String conPokemon() {
        return ventana != null && ELEMENTO.containsKey(ventana) ? ventana : null;
    }

    /** Los colores de la ventana que se ve, para lo que se le pega: fondo (abajo), contorno, luz, sombra y letras. */
    public static int[] colores() {
        String v = ventana();
        if (normal()) {
            return new int[]{0xFFBCB8B4, 0xFF1C1921, 0xFFFCFAF6, 0xFF5C5660, 0xFF3F3A46};
        }
        if (actual().equals("morado")) {
            return v == null ? new int[]{0xFF3A2266, 0xFF160A2A, 0xFF9670D2, 0xFF160A2A, 0xFFFFFFFF} : new int[]{0xFF3A2266, 0xFF160A2A, 0xFFECBC5C, 0xFFA06A34, 0xFFFFFFFF};
        }
        if (v == null) {
            Paleta p = paleta();
            int o = 0xFF000000;
            return new int[]{o | p.abajo(), o | p.borde(), o | p.luz(), o | p.borde(), 0xFFFFFFFF};
        }
        return switch (v) {
            case "inventory" -> new int[]{0xFF226852, 0xFF0C2622, 0xFFF6FAEC, 0xFFB2CAB0, 0xFFFFFFFF};
            case "generic_54" -> new int[]{0xFF2654A0, 0xFF0C1A3A, 0xFFF2FAFF, 0xFFA6BEDE, 0xFFFFFFFF};
            case "furnace", "blast_furnace", "smoker" -> new int[]{0xFFA83434, 0xFF360E16, 0xFFFFF8E8, 0xFFE8B8A0, 0xFFFFFFFF};
            case "crafting_table" -> new int[]{0xFF9E621E, 0xFF341E0A, 0xFFFFFCE4, 0xFFE8D096, 0xFFFFFFFF};
            case "shulker_box" -> new int[]{0xFF7C3680, 0xFF2E0E30, 0xFFFFF0FA, 0xFFE2B2D4, 0xFFFFFFFF};
            default -> new int[]{0xFF62544E, 0xFF221C1E, 0xFFFAF6EE, 0xFFCABEB0, 0xFFFFFFFF};
        };
    }

    /** Lo mismo, para lo que se pega arriba (el panel es más claro en esa parte). */
    public static int[] coloresArriba() {
        int[] c = colores().clone();
        String v = ventana();
        c[0] = normal() ? 0xFFD2CFCB : actual().equals("morado") ? 0xFF68449E : "inventory".equals(v) ? 0xFF52A460 : 0xFF000000 | paleta().arriba();
        if (v == null && !normal()) {
            c[2] = actual().equals("morado") ? 0xFF9670D2 : 0xFF000000 | paleta().luz();
        }
        return c;
    }

    /** La flecha y la llama del horno se cambian por las nuestras, que no traen fondo. */
    public static ResourceLocation sprite(ResourceLocation r) {
        if (!dentro || r == null || !r.getNamespace().equals("minecraft")) {
            return r;
        }
        return switch (r.getPath()) {
            case "container/furnace/burn_progress", "container/blast_furnace/burn_progress", "container/smoker/burn_progress" -> FLECHA;
            case "container/furnace/lit_progress", "container/blast_furnace/lit_progress", "container/smoker/lit_progress" -> LLAMA;
            default -> r;
        };
    }

    private static final ResourceLocation FLECHA = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "horno/burn_progress");
    private static final ResourceLocation LLAMA = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "horno/lit_progress");

    public static String pokemonDe(String ventana) {
        return ELEMENTO.get(ventana);
    }

    /** Las letras grises oscuras de siempre no se leen sobre un panel oscuro. */
    public static int letra(int color) {
        return dentro && letrasClaras && (color & 0xFFFFFF) == 0x404040 ? 0xFFF6EEFF : color;
    }

    /** La textura que de verdad se va a usar. */
    public static ResourceLocation cambiar(ResourceLocation r) {
        if (r == null) {
            return null;
        }
        String ruta = r.getPath();
        boolean contenedor = dentro && ruta.startsWith(CARPETA) && ruta.indexOf('/', CARPETA.length()) < 0 && ruta.endsWith(".png");
        if (contenedor && ventana == null) {
            ventana = r.getNamespace().equals("minecraft") ? ruta.substring(CARPETA.length(), ruta.length() - 4) : "";
        }
        boolean npc = dentro && r.getNamespace().equals("customnpcs") && ruta.startsWith("textures/gui/");
        if (!contenedor && !npc && !(r.getNamespace().equals("cobbledollars") && ruta.startsWith("textures/gui/"))) {
            return r;
        }
        String tema = actual();
        if (!tema.equals(temaDeCambios)) {
            CAMBIOS.clear();
            temaDeCambios = tema;
        }
        ResourceLocation n = CAMBIOS.get(r);
        if (n == null) {
            n = npc ? pintada(Minecraft.getInstance(), r, tema) : buscar(r, tema, contenedor);
            CAMBIOS.put(r, n);
        }
        if ((contenedor || npc) && n != r && !normal()) {
            letrasClaras = true;
        }
        return n;
    }

    private static ResourceLocation buscar(ResourceLocation r, String tema, boolean contenedor) {
        String archivo = r.getPath().substring(r.getPath().lastIndexOf('/') + 1);
        String nuestra = contenedor ? archivo : "cobbledollars/" + r.getPath().substring("textures/gui/".length());
        ResourceLocation n = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/temas/" + tema + "/" + nuestra);
        Minecraft mc = Minecraft.getInstance();
        if ((!contenedor || r.getNamespace().equals("minecraft")) && mc.getResourceManager().getResource(n).isPresent()) {
            return n;
        }
        return contenedor ? pintada(mc, r, tema) : r;
    }

    /** Una ventana sin dibujo propio: se lee su textura y se cambian sus grises por los colores del estilo. */
    private static ResourceLocation pintada(Minecraft mc, ResourceLocation r, String tema) {
        try {
            Resource res = mc.getResourceManager().getResource(r).orElse(null);
            if (res == null) {
                return r;
            }
            try (InputStream in = res.open()) {
                NativeImage im = NativeImage.read(in);
                boolean m = tema.equals("morado");
                Paleta p = paleta();
                boolean n0 = tema.equals("normal");
                int[] panelA = n0 ? new int[]{210, 207, 203} : m ? new int[]{104, 68, 158} : rgb(p.arriba());
                int[] panelB = n0 ? new int[]{188, 184, 180} : m ? new int[]{58, 34, 102} : rgb(p.abajo());
                int[] casilla = n0 ? new int[]{139, 135, 146} : m ? new int[]{46, 28, 79} : rgb(p.casilla());
                int[] luz = n0 ? new int[]{255, 255, 255} : m ? new int[]{150, 112, 210} : rgb(p.luz());
                int[] borde = n0 ? new int[]{52, 48, 58} : m ? new int[]{22, 10, 42} : rgb(p.borde());
                int alto = Math.max(1, im.getHeight() * 166 / 256);
                for (int y = 0; y < im.getHeight(); y++) {
                    for (int x = 0; x < im.getWidth(); x++) {
                        int c = im.getPixelRGBA(x, y);
                        int a = c >>> 24;
                        int rr = c & 255;
                        int gg = c >> 8 & 255;
                        int bb = c >> 16 & 255;
                        if (a == 0 || Math.max(rr, Math.max(gg, bb)) - Math.min(rr, Math.min(gg, bb)) > 8) {
                            continue;
                        }
                        int[] n;
                        if (rr >= 240) {
                            n = luz;
                        } else if (rr >= 170) {
                            float t = Math.min(1f, y / (float) alto);
                            n = new int[]{(int) (panelA[0] + (panelB[0] - panelA[0]) * t), (int) (panelA[1] + (panelB[1] - panelA[1]) * t),
                                    (int) (panelA[2] + (panelB[2] - panelA[2]) * t)};
                        } else if (rr >= 100) {
                            n = casilla;
                        } else {
                            n = borde;
                        }
                        im.setPixelRGBA(x, y, a << 24 | n[2] << 16 | n[1] << 8 | n[0]);
                    }
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "pintada/" + tema + "/" + r.getNamespace() + "/" + r.getPath());
                mc.getTextureManager().register(id, new DynamicTexture(im));
                return id;
            }
        } catch (Exception e) {
            Axelismon.LOG.warn("[Axelismon] No se pudo pintar {}", r, e);
            return r;
        }
    }

    public static boolean hayCobblemon() {
        return FabricLoader.getInstance().isModLoaded("cobblemon");
    }
}
