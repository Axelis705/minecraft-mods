package com.celular.client;

import com.celular.cartas.Reglas;
import com.celular.net.BoomNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/** Lo que el celular sabe de Boom!: la mesa donde estoy (o la lista de mesas), y cómo se dibuja una carta. */
public final class Boom {
    /** Mi mesa (null = no estoy en ninguna). */
    static JsonObject mesa;
    /** Lista de mesas abiertas (llega al pedirla). */
    static JsonObject lista;
    static int version;
    static long receivedAt;

    /** Colores de los cuatro mundos y del comodín. */
    static final int[] COLOR = {0xFF2FBF71, 0xFFF2B53C, 0xFF2D8CDB, 0xFFE5484D, 0xFF1F1D1B};
    /** El dibujito de cada mundo (en las cartas de número) y de cada carta especial. */
    static final String[] WORLD_ICON = {"minecraft:oak_sapling", "minecraft:cactus", "minecraft:tropical_fish", "minecraft:blaze_powder"};

    private Boom() {
    }

    public static void received(BoomNet.Datos m) {
        JsonObject o;
        try {
            o = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        if (Tiendas.bool(o, "list", false)) {
            lista = o;
        } else {
            boolean jugaba = mesa != null && Tiendas.bool(mesa, "started", false) && !Tiendas.bool(mesa, "over", false);
            boolean conocida = mesa != null;
            mesa = o.has("id") ? o : null;
            receivedAt = System.currentTimeMillis();
            // solo cuando empieza (si la cerraste, no se vuelve a abrir sola: se regresa desde la app)
            if (mesa != null && conocida && !jugaba && !Tiendas.bool(mesa, "over", false) && !(ClientHooks.screen() instanceof BoomScreen) && Tiendas.bool(mesa, "started", false)
                    && ClientHooks.screen() instanceof PhoneScreen) {
                ClientHooks.open(new BoomScreen(true));
            }
        }
        version++;
    }

    static void send(int what, long n, int color) {
        Net.toServer(new BoomNet.Pide(what, n, color));
    }

    static void send(int what) {
        send(what, 0, -1);
    }

    public static void reset() {
        mesa = null;
        lista = null;
    }

    static String iconOf(int card) {
        int v = Reglas.value(card);
        return switch (v) {
            case Reglas.SKIP -> "minecraft:ender_pearl";
            case Reglas.REVERSE -> "minecraft:turtle_helmet";
            case Reglas.DRAW2 -> "minecraft:creeper_head";
            case Reglas.TOTEM -> "minecraft:totem_of_undying";
            case Reglas.WITHER -> "minecraft:wither_skeleton_skull";
            default -> WORLD_ICON[Math.min(3, Reglas.color(card))];
        };
    }

    /** Lo que dice la carta en grande ("7", "+2", "+4") o "" si solo lleva el dibujo. */
    static String label(int card) {
        int v = Reglas.value(card);
        return v <= 9 ? String.valueOf(v) : v == Reglas.DRAW2 ? "+2" : v == Reglas.WITHER ? "+4" : "";
    }

    private static void item(G g, String id, float x, float y, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.renderItem(Tiendas.stack(id), 0, 0);
        g.pop();
    }

    private static void text(G g, String t, float x, float y, int color, float sc, boolean shadow) {
        Font f = Letra.get();
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(f, t, 0, 0, color, shadow);
        g.pop();
    }

    /** Una carta de frente: {@code w} de ancho, 1.45 veces de alto. {@code dim}: más oscura (no se puede tirar). */
    static void card(G g, int card, int x, int y, int w, boolean dim) {
        Font f = Letra.get();
        int h = Math.round(w * 1.45F);
        int r = Math.max(2, w / 7);
        int col = COLOR[Math.min(4, Reglas.color(card))];
        D.rr(g, x - 1, y - 1, x + w + 1, y + h + 1, r + 1, 0xFF0D0D10);
        D.rr(g, x, y, x + w, y + h, r, 0xFFFFFFFF);
        D.rr(g, x + 2, y + 2, x + w - 2, y + h - 2, Math.max(1, r - 1), col);
        boolean wild = Reglas.wild(card);
        if (wild) {
            // los cuatro colores en el centro
            int cx = x + w / 2, cy = y + h / 2, rr = w / 3;
            for (int q = 0; q < 4; q++) {
                int qx = q % 2 == 0 ? cx - rr : cx, qy = q < 2 ? cy - rr : cy;
                g.fill(qx, qy, qx + rr, qy + rr, COLOR[q]);
            }
        } else {
            // óvalo blanco inclinado (rombo suave)
            D.rr(g, x + w / 5, y + h / 5, x + w - w / 5, y + h - h / 5, w / 4, D.alpha(0xFFFFFFFF, 0.92F));
        }
        String lab = label(card);
        String icon = iconOf(card);
        float big = w / 26F;
        if (!lab.isEmpty() && Reglas.value(card) <= 9) {
            float sc = big * 1.5F;
            text(g, lab, x + w / 2F - f.width(lab) * sc / 2F + 0.5F, y + h / 2F - 3.5F * sc, col, sc, false);
            item(g, icon, x + 3, y + 3, Math.max(0.35F, w / 60F));
        } else {
            float isc = Math.max(0.5F, w / 32F);
            item(g, icon, x + w / 2F - 8 * isc, y + h / 2F - 8 * isc - (lab.isEmpty() ? 0 : 2 * big), isc);
            if (!lab.isEmpty()) {
                float sc = big * 0.9F;
                text(g, lab, x + w / 2F - f.width(lab) * sc / 2F, y + h - h / 5F - 4 * sc, wild ? 0xFFFFFFFF : col, sc, true);
            }
        }
        // números en las esquinas
        if (!lab.isEmpty() && w >= 18 && Reglas.value(card) <= 9) {
            float sc = Math.max(0.45F, w / 50F);
            text(g, lab, x + w - 3 - f.width(lab) * sc, y + h - 3 - 8 * sc, 0xFFFFFFFF, sc, true);
        }
        if (dim) {
            D.rr(g, x, y, x + w, y + h, r, 0x8C000000);
        }
    }

    /** El revés de una carta. */
    static void back(G g, int x, int y, int w) {
        int h = Math.round(w * 1.45F);
        int r = Math.max(2, w / 7);
        D.rr(g, x - 1, y - 1, x + w + 1, y + h + 1, r + 1, 0xFF0D0D10);
        D.rr(g, x, y, x + w, y + h, r, 0xFFFFFFFF);
        D.rr(g, x + 2, y + 2, x + w - 2, y + h - 2, Math.max(1, r - 1), 0xFF22252B);
        // cara de creeper
        int s = Math.max(1, w / 8), cx = x + w / 2, cy = y + h / 2;
        int green = 0xFF3FD16B;
        g.fill(cx - 3 * s, cy - 3 * s, cx - s, cy - s, green);
        g.fill(cx + s, cy - 3 * s, cx + 3 * s, cy - s, green);
        g.fill(cx - s, cy - s, cx + s, cy + s, green);
        g.fill(cx - 2 * s, cy, cx - s, cy + 3 * s, green);
        g.fill(cx + s, cy, cx + 2 * s, cy + 3 * s, green);
    }
}
