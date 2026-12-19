package com.celular.client;

import com.celular.net.MascotaNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

/** Lo que el celular sabe de Petcraft: mi equipo y su mascota (llega del servidor en JSON), y cómo se dibuja la mascota. */
public final class Mascota {
    public static final ResourceLocation ATLAS = Ids.mod("textures/gui/mascota.png");
    public static final ResourceLocation FONDOS = Ids.mod("textures/gui/mascota_fondos.png");
    static final int C = 48, AW = 16 * 48, AH = 10 * 48, FW = 120, FH = 160, FONDOS_N = 7;
    static final String[] MOODS = {"feliz", "normal", "triste", "parpadeo", "dormido", "comiendo", "enamorado"};

    /** Mi equipo (null = todavía no llega; objeto vacío = no tengo mascota). */
    static JsonObject team;
    static int version;
    /** Diferencia entre el reloj del servidor y el mío. */
    static long clockSkew;

    private Mascota() {
    }

    public static void received(MascotaNet.Datos m) {
        try {
            team = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            team = new JsonObject();
        }
        if (team.has("now")) {
            clockSkew = Tiendas.lng(team, "now") - System.currentTimeMillis();
        }
        version++;
    }

    static void ask() {
        Net.toServer(new MascotaNet.Pide(MascotaNet.Pide.STATE));
    }

    static void send(int what, String text, long n) {
        Net.toServer(new MascotaNet.Pide(what, text, n));
    }

    static boolean has() {
        return team != null && team.has("code");
    }

    static JsonObject pet() {
        return Tiendas.obj(team, "pet");
    }

    public static void reset() {
        team = null;
    }

    /** ¿Pasó algo ({@code what}: eat, love, play, sleep...) hace menos de {@code ms}? */
    static boolean recent(String what, long ms) {
        String a = Tiendas.str(pet(), "lastAct");
        int i = a.indexOf('|');
        if (i < 0 || !a.substring(0, i).equals(what)) {
            return false;
        }
        try {
            long t = Long.parseLong(a.substring(i + 1)) - clockSkew;
            return System.currentTimeMillis() - t < ms;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** La cara según cómo está. */
    static int mood(JsonObject pet) {
        if (Tiendas.bool(pet, "sleeping", false)) {
            return 4;
        }
        if (recent("eat", 1800)) {
            return 5;
        }
        if (recent("love", 1600)) {
            return 6;
        }
        if (recent("play", 2000)) {
            return 0;
        }
        double h = Tiendas.flt(pet, "hunger"), j = Tiendas.flt(pet, "happy"), e = Tiendas.flt(pet, "energy");
        double avg = (h + j + e) / 3;
        if (h < 20 || j < 20 || avg < 32) {
            return 2;
        }
        // parpadea un momento cada 3.4 segundos
        if (System.currentTimeMillis() % 3400 < 140) {
            return 3;
        }
        return avg > 66 ? 0 : 1;
    }

    private static void cell(G g, int idx, int row0, int x, int y, int size) {
        int col = idx % 16, row = row0 + idx / 16;
        g.blit(ATLAS, x, y, size, size, col * C, row * C, C, C, AW, AH);
    }

    /**
     * Dibuja la mascota en (x, y) de {@code size} píxeles: cuerpo (con su cuadro de "respirar"), cara, marca de estilo y ropa. Si
     * {@code hop} > 0 se levanta del suelo esos píxeles (cuando juega).
     */
    static void draw(G g, JsonObject pet, int x, int y, int size, float hop) {
        int stage = Math.max(0, Math.min(3, Tiendas.num(pet, "stage", 0)));
        int color = Math.floorMod(Tiendas.num(pet, "color", 0), 8);
        boolean sleeping = Tiendas.bool(pet, "sleeping", false);
        long t = System.currentTimeMillis();
        int frame = (t / (sleeping ? 900 : 520)) % 2 == 0 ? 0 : 1;
        if (stage == 0) {
            frame = (t / 260) % 6 == 0 ? 1 : 0;      // el huevo se mueve de vez en cuando
        }
        float px = size / (float) C;
        int dy = frame == 1 ? Math.round(2 * px) : 0;
        int yy = y - Math.round(hop);
        // la capa va detrás del cuerpo
        String body = Tiendas.str(pet, "body");
        if (stage > 0 && body.equals("capa")) {
            cell(g, prenda(body) * 3 + stage - 1, 6, x, yy + dy, size);
        }
        cell(g, color * 8 + stage * 2 + frame, 0, x, yy, size);
        if (stage == 0) {
            return;
        }
        String style = Tiendas.str(pet, "style");
        if (stage == 3 && !style.isEmpty()) {
            int si = java.util.Arrays.asList(com.celular.mascota.Catalogo.ESTILOS).indexOf(style);
            if (si >= 0) {
                cell(g, si, 9, x, yy + dy, size);
            }
        }
        cell(g, (stage - 1) * 7 + mood(pet), 4, x, yy + dy, size);
        for (String slot : new String[]{"face", "body", "hat"}) {
            String id = Tiendas.str(pet, slot);
            if (!id.isEmpty() && !id.equals("capa")) {
                int pi = prenda(id);
                if (pi >= 0) {
                    cell(g, pi * 3 + stage - 1, 6, x, yy + dy, size);
                }
            }
        }
        if (sleeping) {
            cell(g, 15, 9, x + size / 6, yy - size / 6 + (int) ((t / 300) % 4), size);
        }
    }

    /** Una prenda sola (para la tienda), del tamaño de un adulto. */
    static void drawItem(G g, String id, JsonObject pet, int x, int y, int size) {
        int pi = prenda(id);
        if (pi < 0) {
            return;
        }
        JsonObject p = pet == null ? new JsonObject() : pet;
        int stage = Math.max(1, Math.min(3, Tiendas.num(p, "stage", 3)));
        int color = Math.floorMod(Tiendas.num(p, "color", 0), 8);
        cell(g, color * 8 + stage * 2, 0, x, y, size);
        cell(g, (stage - 1) * 7 + 1, 4, x, y, size);
        cell(g, pi * 3 + stage - 1, 6, x, y, size);
    }

    static int prenda(String id) {
        com.celular.mascota.Catalogo.Cosa c = com.celular.mascota.Catalogo.get(id);
        return c == null || c.kind() < com.celular.mascota.Catalogo.HAT || c.kind() > com.celular.mascota.Catalogo.FACE ? -1 : c.sprite();
    }

    /** Un fondo del cuarto recortado para llenar el rectángulo. */
    static void background(G g, int idx, int x0, int y0, int x1, int y1) {
        int w = x1 - x0, h = y1 - y0;
        float uw = FW, vh = FH;
        if (w / (float) h > FW / (float) FH) {
            vh = FW * h / (float) w;
        } else {
            uw = FH * w / (float) h;
        }
        g.blit(FONDOS, x0, y0, w, h, idx * FW + (FW - uw) / 2F, FH - vh, Math.round(uw), Math.round(vh), FW * FONDOS_N, FH);
    }
}
