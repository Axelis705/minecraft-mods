package com.celular.client;

import com.celular.net.DoodleNet;
import com.celular.plat.client.G;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Doodle! en el celular: jugar solo, crear una sala, unirse a una o dibujar libre. Se juega con el celular de lado ({@link DoodleScreen}). */
final class DoodleApp extends App {
    static final int CREMA = 0xFFFFF4E2, TINTA = 0xFF2B2420, CORAL = 0xFFFF6B5E, CIELO = 0xFF3E9BE8, PASTO = 0xFF3FAE72;
    private long askedAt;

    DoodleApp(PhoneScreen s) {
        super(s, D.APP_DOODLE, "doodle");
    }

    @Override
    int bg() {
        return CREMA;
    }

    @Override
    boolean lightStatus() {
        return true;
    }

    @Override
    void enter() {
        Doodle.send(DoodleNet.Pide.STATE);
        Doodle.send(DoodleNet.Pide.LIST);
        askedAt = System.currentTimeMillis();
    }

    private static String tr(String k, Object... a) {
        return Component.translatable("celular.doodle." + k, a).getString();
    }

    private void opcion(G g, int x0, int x1, int y, int icono, String t, String sub, int color, int mx, int my, Runnable run) {
        boolean h = s.in(mx, my, x0, y, x1, y + 25);
        D.shadow(g, x0 + 1, y + 2, x1 - 1, y + 26, 9, 2, 0x28402010);
        D.rr(g, x0, y, x1, y + 25, 9, h ? D.mix(color, 0xFFFFFFFF, 0.14F) : color);
        D.icon(g, icono, x0 + 7, y + 6, 13, 0xFFFFFFFF);
        D.fit(g, font(), ChatFormatting.BOLD + t, x0 + 25, y + 5, 0.85F, 0.5F, x1 - x0 - 30, 0xFFFFFFFF, false, false);
        D.fit(g, font(), sub, x0 + 25, y + 14.5F, 0.58F, 0.4F, x1 - x0 - 30, 0xE0FFFFFF, false, false);
        hit(x0, y, x1, y + 25, run);
    }

    /** El nombre del juego con cada letra de un color y un poquito chueca. */
    static void logo(G g, float cx, float y, float sc) {
        String t = "Doodle!";
        int[] c = {CORAL, 0xFFF2A32B, PASTO, CIELO, 0xFF8F6BD6, 0xFFE8619A, CORAL};
        var f = Letra.get();
        float w = 0;
        for (int i = 0; i < t.length(); i++) {
            w += f.width(ChatFormatting.BOLD + t.substring(i, i + 1)) * sc;
        }
        float x = cx - w / 2;
        for (int i = 0; i < t.length(); i++) {
            String q = ChatFormatting.BOLD + t.substring(i, i + 1);
            float sube = (float) Math.sin(System.currentTimeMillis() / 420.0 + i * 0.9) * 0.9F * sc;
            g.push();
            g.translate(x, y + sube, 0);
            g.scale(sc, sc, 1);
            g.drawString(f, q, 0, 0, c[i], false);
            g.pop();
            x += f.width(q) * sc;
        }
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, CREMA);
        if (System.currentTimeMillis() - askedAt > 3000) {
            askedAt = System.currentTimeMillis();
            Doodle.send(DoodleNet.Pide.LIST);
        }
        int x0 = s.dx0 + 7, x1 = s.dx1 - 7, cx = (s.dx0 + s.dx1) / 2, y = s.cy0 + 6;
        logo(g, cx, y, 2F);
        y += 19;
        for (FormattedCharSequence l : font().split(Component.literal(tr("subtitle")), (int) ((x1 - x0) / 0.6F))) {
            g.push();
            g.translate(cx - font().width(l) * 0.3F, y, 0);
            g.scale(0.6F, 0.6F, 1);
            g.drawString(font(), l, 0, 0, 0xFF8A7B6C, false);
            g.pop();
            y += 7;
        }
        y += 4;
        if (Doodle.sala != null && !Tiendas.bool(Doodle.sala, "solo", false)) {
            opcion(g, x0, x1, y, D.PLAY, tr("back"), tr("back_sub", Tiendas.str(Doodle.sala, "name")), CORAL, mx, my, () -> ClientHooks.open(new DoodleScreen(false)));
            y += 29;
            opcion(g, x0, x1, y, D.CLOSE, tr("leave"), tr("leave_sub"), 0xFFB3A494, mx, my, () -> {
                Doodle.send(DoodleNet.Pide.LEAVE);
                Doodle.sala = null;
            });
            y += 29;
        } else {
            opcion(g, x0, x1, y, D.USER, tr("solo"), tr("solo_sub"), CORAL, mx, my, () -> {
                Doodle.send(DoodleNet.Pide.CREATE, 1, "");
                ClientHooks.open(new DoodleScreen(false));
            });
            y += 29;
            opcion(g, x0, x1, y, D.PEOPLE, tr("create"), tr("create_sub"), CIELO, mx, my, () -> {
                Doodle.send(DoodleNet.Pide.CREATE);
                ClientHooks.open(new DoodleScreen(false));
            });
            y += 29;
        }
        opcion(g, x0, x1, y, D.PALETTE, tr("free"), tr("free_sub"), PASTO, mx, my, () -> ClientHooks.open(new DoodleScreen(true)));
        y += 32;
        small(g, tr("rooms"), x0 + 1, y, 0xFF8A7B6C, 0.65F);
        y += 9;
        int n = 0;
        if (Doodle.lista != null) {
            for (JsonElement e : Tiendas.arr(Doodle.lista, "rooms")) {
                JsonObject r = e.getAsJsonObject();
                if (y > s.cy1 - 17) {
                    break;
                }
                boolean mia = Doodle.sala != null && Tiendas.num(Doodle.sala, "id", -1) == Tiendas.num(r, "id", -2);
                boolean h = s.in(mx, my, x0, y, x1, y + 18);
                D.rr(g, x0, y, x1, y + 18, 7, h && !mia ? 0xFFFFE6C4 : 0xFFFFFFFF);
                D.fit(g, font(), tr("room_of", Tiendas.str(r, "name")), x0 + 6, y + 3, 0.7F, 0.45F, x1 - x0 - 12, TINTA, false, false);
                D.fit(g, font(), tr(Tiendas.bool(r, "playing", false) ? "playing" : "waiting", Tiendas.num(r, "players", 0)), x0 + 6, y + 11, 0.52F, 0.4F, x1 - x0 - 12,
                        0xFF8A7B6C, false, false);
                if (!mia) {
                    int id = Tiendas.num(r, "id", 0);
                    hit(x0, y, x1, y + 18, () -> {
                        Doodle.send(DoodleNet.Pide.JOIN, id, "");
                        ClientHooks.open(new DoodleScreen(false));
                    });
                }
                y += 21;
                n++;
            }
        }
        if (n == 0) {
            small(g, D.cut(font(), tr("no_rooms"), (int) ((x1 - x0) / 0.55F)), x0 + 1, y, 0xFFB3A494, 0.55F);
        }
    }

    @Override
    boolean click(double x, double y, int b) {
        return clickHits(x, y);
    }
}
