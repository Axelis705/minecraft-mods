package com.celular.dibujo;

/**
 * Las palabras de Doodle!: cosas de Minecraft, por su clave de traducción (así cada jugador las ve en su idioma). Las que tienen
 * textura también las puede "pintar" el robot píxel por píxel.
 */
public final class Palabras {
    private static final String[] ENTIDADES = {"creeper", "pig", "cow", "sheep", "chicken", "wolf", "cat", "fox", "bee", "axolotl", "panda", "polar_bear",
            "rabbit", "horse", "llama", "turtle", "frog", "dolphin", "squid", "bat", "parrot", "villager", "zombie", "skeleton", "spider", "enderman",
            "ghast", "slime", "blaze", "witch", "wither", "ender_dragon", "iron_golem", "snow_golem", "goat", "camel", "phantom", "guardian", "warden",
            "allay", "mooshroom", "strider"};
    /** clave|textura */
    private static final String[] COSAS = {
            "item.minecraft.diamond_sword|item/diamond_sword", "item.minecraft.iron_pickaxe|item/iron_pickaxe", "item.minecraft.golden_apple|item/golden_apple",
            "item.minecraft.apple|item/apple", "item.minecraft.bread|item/bread", "item.minecraft.carrot|item/carrot", "item.minecraft.cookie|item/cookie",
            "item.minecraft.pumpkin_pie|item/pumpkin_pie", "item.minecraft.cooked_beef|item/cooked_beef", "item.minecraft.melon_slice|item/melon_slice",
            "item.minecraft.egg|item/egg", "item.minecraft.bucket|item/bucket", "item.minecraft.water_bucket|item/water_bucket",
            "item.minecraft.lava_bucket|item/lava_bucket", "item.minecraft.bow|item/bow", "item.minecraft.arrow|item/arrow",
            "item.minecraft.fishing_rod|item/fishing_rod", "item.minecraft.shears|item/shears", "item.minecraft.book|item/book", "item.minecraft.bone|item/bone",
            "item.minecraft.feather|item/feather", "item.minecraft.string|item/string", "item.minecraft.stick|item/stick", "item.minecraft.diamond|item/diamond",
            "item.minecraft.emerald|item/emerald", "item.minecraft.coal|item/coal", "item.minecraft.ender_pearl|item/ender_pearl",
            "item.minecraft.blaze_rod|item/blaze_rod", "item.minecraft.totem_of_undying|item/totem_of_undying", "item.minecraft.trident|item/trident",
            "item.minecraft.elytra|item/elytra", "item.minecraft.saddle|item/saddle", "item.minecraft.snowball|item/snowball",
            "item.minecraft.painting|item/painting", "item.minecraft.minecart|item/minecart", "item.minecraft.oak_boat|item/oak_boat",
            "item.minecraft.name_tag|item/name_tag", "item.minecraft.map|item/map", "item.minecraft.pufferfish|item/pufferfish",
            "item.minecraft.nether_star|item/nether_star", "item.minecraft.honey_bottle|item/honey_bottle", "item.minecraft.spyglass|item/spyglass",
            "block.minecraft.tnt|block/tnt_side", "block.minecraft.crafting_table|block/crafting_table_front", "block.minecraft.furnace|block/furnace_front",
            "block.minecraft.bookshelf|block/bookshelf", "block.minecraft.torch|block/torch", "block.minecraft.ladder|block/ladder",
            "block.minecraft.cactus|block/cactus_side", "block.minecraft.cake|item/cake", "block.minecraft.bell|item/bell",
            "block.minecraft.jack_o_lantern|block/jack_o_lantern", "block.minecraft.poppy|block/poppy", "block.minecraft.sunflower|block/sunflower_front",
            "block.minecraft.red_mushroom|block/red_mushroom", "block.minecraft.cobweb|block/cobweb", "block.minecraft.lantern|item/lantern",
            "block.minecraft.campfire|item/campfire", "block.minecraft.melon|block/melon_side", "block.minecraft.sponge|block/sponge",
            "block.minecraft.anvil", "block.minecraft.chest", "block.minecraft.beacon", "block.minecraft.brewing_stand", "block.minecraft.enchanting_table",
            "block.minecraft.lever", "block.minecraft.rail", "block.minecraft.dragon_egg", "block.minecraft.end_portal_frame", "block.minecraft.flower_pot"};

    private static final String[] CLAVE = new String[ENTIDADES.length + COSAS.length];
    private static final String[] TEXTURA = new String[CLAVE.length];

    static {
        int k = 0;
        for (String e : ENTIDADES) {
            CLAVE[k++] = "entity.minecraft." + e;
        }
        for (String c : COSAS) {
            String[] p = c.split("\\|");
            CLAVE[k] = p[0];
            TEXTURA[k++] = p.length > 1 ? p[1] : null;
        }
    }

    private Palabras() {
    }

    public static int total() {
        return CLAVE.length;
    }

    public static String clave(int i) {
        return CLAVE[i];
    }

    /** Textura para que la pinte el robot (null = esta palabra solo la dibujan personas). */
    public static String textura(int i) {
        return TEXTURA[i];
    }

    static int alAzar(java.util.Random r, boolean robot, java.util.Collection<Integer> usadas) {
        for (int k = 0; k < 400; k++) {
            int i = r.nextInt(CLAVE.length);
            if ((!robot || TEXTURA[i] != null) && !usadas.contains(i)) {
                return i;
            }
        }
        usadas.clear();
        int i;
        do {
            i = r.nextInt(CLAVE.length);
        } while (robot && TEXTURA[i] == null);
        return i;
    }

    /** Minúsculas, sin acentos, guiones ni espacios de más (para comparar lo que escriben). */
    public static String limpiar(String s) {
        String t = java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                b.append(c);
            }
        }
        return b.toString();
    }

    /** Cuántas letras de diferencia hay entre dos palabras. */
    public static int distancia(String a, String b) {
        int[] v = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            v[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int prev = v[0];
            v[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int t = v[j];
                v[j] = Math.min(Math.min(v[j] + 1, v[j - 1] + 1), prev + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                prev = t;
            }
        }
        return v[b.length()];
    }
}
