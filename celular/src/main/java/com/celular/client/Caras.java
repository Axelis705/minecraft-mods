package com.celular.client;

import com.celular.plat.Ids;
import com.celular.plat.client.G;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Las caras de quienes juegan en el celular: la skin de los jugadores y, para los bots, la cara de su criatura (de las texturas del juego). */
final class Caras {
    private Caras() {
    }

    /** textura, dónde empieza la cara (x, y), cuánto mide, tamaño de la textura, objeto de repuesto, clave de su nombre y color de ropa. */
    private record Bot(String tex, int u, int v, int w, int h, int tw, int th, String repuesto, String nombre, int ropa) {
    }

    private static final Map<String, Bot> BOTS = new HashMap<>();
    private static final Map<String, Boolean> HAY = new HashMap<>();

    static {
        BOTS.put("Creeper", new Bot("creeper/creeper", 8, 8, 8, 8, 64, 32, "creeper_head", "creeper", 0xFF4FA045));
        BOTS.put("Zombi", new Bot("zombie/zombie", 8, 8, 8, 8, 64, 64, "zombie_head", "zombie", 0xFF2E9AA0));
        BOTS.put("Aldeano", new Bot("villager/villager", 8, 8, 8, 10, 64, 64, "emerald", "villager", 0xFF6E4A34));
        BOTS.put("Enderman", new Bot("enderman/enderman", 8, 8, 8, 8, 64, 32, "ender_eye", "enderman", 0xFF1C1720));
        BOTS.put("Esqueleto", new Bot("skeleton/skeleton", 8, 8, 8, 8, 64, 32, "skeleton_skull", "skeleton", 0xFFBEBEBE));
        BOTS.put("Ajolote", new Bot("axolotl/axolotl_lucy", 5, 6, 8, 5, 64, 64, "axolotl_bucket", "axolotl", 0xFFF7A9C4));
        BOTS.put("Abeja", new Bot("bee/bee", 10, 10, 7, 7, 64, 64, "honeycomb", "bee", 0xFFEDB93A));
        BOTS.put("Golem", new Bot("iron_golem/iron_golem", 8, 8, 8, 10, 128, 128, "iron_block", "iron_golem", 0xFFD9D2C8));
    }

    private static ResourceLocation tex(Bot b) {
        return Ids.rl("minecraft", "textures/entity/" + b.tex + ".png");
    }

    private static boolean hay(Bot b) {
        return HAY.computeIfAbsent(b.tex, k -> Minecraft.getInstance().getResourceManager().getResource(tex(b)).isPresent());
    }

    /** Para la prueba: bots a los que les falta su textura en esta versión. */
    static String faltan() {
        StringBuilder s = new StringBuilder();
        BOTS.forEach((k, b) -> s.append(hay(b) ? "" : k + " "));
        return s.toString();
    }

    /** El nombre: el del jugador o el de la criatura en el idioma del juego. */
    static String nombre(JsonObject p) {
        String n = Tiendas.str(p, "name");
        Bot b = Tiendas.bool(p, "bot", false) ? BOTS.get(n) : null;
        return b == null ? n : Component.translatable("entity.minecraft." + b.nombre).getString();
    }

    private static UUID id(JsonObject p) {
        try {
            return UUID.fromString(Tiendas.str(p, "id"));
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }

    /** Solo la cara, cuadrada con esquinas redondas y su aro. */
    static void cara(G g, JsonObject p, int x, int y, int size, int aro) {
        Bot b = Tiendas.bool(p, "bot", false) ? BOTS.get(Tiendas.str(p, "name")) : null;
        if (b == null) {
            D.faceRound(g, id(p), x, y, size, aro);
            return;
        }
        D.rr(g, x - 1, y - 1, x + size + 1, y + size + 1, Math.max(2, size / 4F), aro);
        g.fill(x, y, x + size, y + size, D.mix(b.ropa, 0xFF000000, 0.15F));
        if (hay(b)) {
            float e = size / (float) Math.max(b.w, b.h);
            int w = Math.round(b.w * e), h = Math.round(b.h * e);
            g.blit(tex(b), x + (size - w) / 2, y + size - h - (size - h) / 2, w, h, b.u, b.v, b.w, b.h, b.tw, b.th);
        } else {
            float sc = size / 18F;
            g.push();
            g.translate(x + size / 2F - 8 * sc, y + size / 2F - 8 * sc, 0);
            g.scale(sc, sc, 1);
            g.renderItem(Tiendas.stack("minecraft:" + b.repuesto), 0, 0);
            g.pop();
        }
        D.round(g, x, y, x + size, y + size, Math.max(2, size / 4F), aro);
    }

    /** Sentado a la mesa: hombros, cuello y cara ({@code cx}: centro; {@code abajo}: dónde empieza la mesa). */
    static void sentado(G g, JsonObject p, float cx, float abajo, int size, int aro) {
        Bot b = Tiendas.bool(p, "bot", false) ? BOTS.get(Tiendas.str(p, "name")) : null;
        int ropa = b != null ? b.ropa : D.hsv(Math.floorMod(id(p).hashCode(), 360), 0.45F, 0.72F);
        float w = size * 1.5F, y = abajo - size * 0.55F;
        // la silla y los hombros
        D.rr(g, cx - w * 0.44F, y - size * 0.62F, cx + w * 0.44F, abajo + 4, 6, 0xFF4A2D1C);
        D.rr(g, cx - w * 0.4F, y - size * 0.56F, cx + w * 0.4F, abajo + 4, 5, 0xFF6B4329);
        D.rr(g, cx - w / 2, y, cx + w / 2, abajo + 6, size * 0.38F, D.mix(ropa, 0xFF000000, 0.3F));
        D.rr(g, cx - w / 2 + 1, y, cx + w / 2 - 1, abajo + 5, size * 0.36F, ropa);
        cara(g, p, Math.round(cx - size / 2F), Math.round(y - size * 0.72F), size, aro);
    }
}
