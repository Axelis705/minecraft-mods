package com.celular.client;

import com.celular.net.DraftNet;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Draft! en el celular: escoger la temática, jugar contra bots o con amigos y unirse a una sala. La subasta es {@link DraftScreen}. */
final class DraftApp extends App {
    static final int MORADO = 0xFF35154F, ROSA = 0xFFE0407A, ORO = 0xFFFFC94D;
    private final Scroll scroll = new Scroll();
    private long askedAt;

    DraftApp(PhoneScreen s) {
        super(s, D.APP_DRAFT, "draft");
    }

    @Override
    int bg() {
        return MORADO;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    @Override
    void enter() {
        Draft.send(DraftNet.Pide.STATE);
        Draft.send(DraftNet.Pide.LIST);
        askedAt = System.currentTimeMillis();
        scroll.reset();
    }

    static String tr(String k, Object... a) {
        return Component.translatable("celular.draft." + k, a).getString();
    }

    private void boton(G g, int x0, int y0, int x1, int y1, String t, String abajo, int color, int top, int mx, int my, Runnable run) {
        boolean h = my >= top && s.in(mx, my, x0, y0, x1, y1);
        D.rr(g, x0, y0, x1, y1, 8, h ? D.mix(color, 0xFFFFFFFF, 0.14F) : color);
        boolean dos = !abajo.isEmpty();
        D.fit(g, font(), ChatFormatting.BOLD + t, (x0 + x1) / 2F, y0 + (dos ? 4 : (y1 - y0) / 2F - 3.4F), 0.88F, 0.55F, x1 - x0 - 10, 0xFFFFFFFF, false, true);
        if (dos) {
            D.fit(g, font(), abajo, (x0 + x1) / 2F, y0 + 13.5F, 0.58F, 0.42F, x1 - x0 - 10, 0xD0FFFFFF, false, true);
        }
        hitIn(x0, y0, x1, y1, top, s.cy1, run);
    }

    private JsonArray temas() {
        return Draft.lista == null ? new JsonArray() : Tiendas.arr(Draft.lista, "themes");
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, MORADO);
        g.fillGradient(s.dx0, s.dy0, s.dx1, s.dy0 + 120, 0x90C0306E, 0x00C0306E);
        if (System.currentTimeMillis() - askedAt > 3000) {
            askedAt = System.currentTimeMillis();
            Draft.send(DraftNet.Pide.LIST);
        }
        int x0 = s.dx0 + 7, x1 = s.dx1 - 7, cx = (s.dx0 + s.dx1) / 2, top = s.cy0;
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int y = top + 5 - scroll.off(), y0 = y;
        D.fit(g, font(), ChatFormatting.BOLD + "Draft!", cx, y, 2F, 1F, x1 - x0, 0xFFFFFFFF, true, true);
        y += 18;
        D.fit(g, font(), tr("subtitle"), cx, y, 0.62F, 0.45F, x1 - x0, 0xFFE9CFE0, false, true);
        y += 11;
        boolean jugando = Draft.sala != null;
        if (jugando) {
            boton(g, x0, y, x1, y + 22, tr("back"), Draft.nombre(Draft.sala, "themeName"), ROSA, top, mx, my, () -> ClientHooks.open(new DraftScreen()));
            y += 25;
            boton(g, x0, y, x1, y + 15, Component.translatable("celular.game.leave").getString(), "", 0x50FFFFFF, top, mx, my, () -> {
                Draft.send(DraftNet.Pide.LEAVE);
                Draft.sala = null;
            });
            y += 21;
        } else {
            // la temática: una tarjeta por cada una, de dos en dos
            D.fit(g, font(), ChatFormatting.BOLD + tr("pick_theme"), x0 + 1, y, 0.75F, 0.5F, x1 - x0, 0xFFFFFFFF, false, false);
            y += 10;
            JsonArray ts = temas();
            int w = (x1 - x0 - 4) / 2, h = 40;
            for (int i = 0; i < ts.size(); i++) {
                JsonObject t = ts.get(i).getAsJsonObject();
                String id = Tiendas.str(t, "id");
                int ax = x0 + i % 2 * (w + 4), ay = y + i / 2 * (h + 4);
                if (ay > s.cy1 || ay + h < top) {
                    hitIn(ax, ay, ax + w, ay + h, top, s.cy1, () -> Draft.tema = id);
                    continue;
                }
                boolean on = id.equals(Draft.tema), enc = my >= top && s.in(mx, my, ax, ay, ax + w, ay + h);
                D.rr(g, ax, ay, ax + w, ay + h, 8, on ? ORO : 0x40FFFFFF);
                D.rr(g, ax + 1.2F, ay + 1.2F, ax + w - 1.2F, ay + h - 1.2F, 7, on ? 0xFF6B2A6E : enc ? 0xFF5B2C72 : 0xFF4A2262);
                JsonArray c = Tiendas.arr(t, "cards");
                for (int q = 0; q < Math.min(3, c.size()); q++) {
                    g.push();
                    g.translate(ax + w / 2F + (q - 1) * 11, ay + 15, 0);
                    g.rotate((float) Math.toRadians((q - 1) * 11));
                    Draft.carta(g, id, c.get(q).getAsJsonObject(), -7, -10, 14, 0xFFFFFFFF);
                    g.pop();
                }
                D.fit(g, font(), ChatFormatting.BOLD + Draft.nombre(t, "name"), ax + w / 2F, ay + h - 11, 0.64F, 0.42F, w - 6, on ? ORO : 0xFFFFFFFF, false, true);
                hitIn(ax, ay, ax + w, ay + h, top, s.cy1, () -> Draft.tema = id);
            }
            y += (ts.size() + 1) / 2 * (h + 4) + 3;
            boton(g, x0, y, x1, y + 22, tr("bots"), tr("bots_sub"), ROSA, top, mx, my, () -> {
                Draft.send(DraftNet.Pide.CREATE, 3, Draft.tema);
                Draft.send(DraftNet.Pide.START);
                ClientHooks.open(new DraftScreen());
            });
            y += 25;
            boton(g, x0, y, x1, y + 22, tr("friends"), tr("friends_sub"), 0xFF3E7BE8, top, mx, my, () -> {
                Draft.send(DraftNet.Pide.CREATE, 0, Draft.tema);
                ClientHooks.open(new DraftScreen());
            });
            y += 28;
        }
        D.fit(g, font(), ChatFormatting.BOLD + tr("rooms"), x0 + 1, y, 0.75F, 0.5F, x1 - x0, 0xFFFFFFFF, false, false);
        y += 10;
        int n = 0;
        for (JsonElement e : Draft.lista == null ? new JsonArray() : Tiendas.arr(Draft.lista, "rooms")) {
            JsonObject r = e.getAsJsonObject();
            boolean corre = Tiendas.bool(r, "playing", false), mia = Draft.sala != null && Tiendas.num(Draft.sala, "id", -1) == Tiendas.num(r, "id", -2);
            D.rr(g, x0, y, x1, y + 19, 7, 0x38FFFFFF);
            D.fit(g, font(), Component.translatable("celular.doodle.room_of", Tiendas.str(r, "name")).getString(), x0 + 6, y + 3.5F, 0.7F, 0.45F, x1 - x0 - 12, 0xFFFFFFFF, false, false);
            D.fit(g, font(), Component.translatable("celular.doodle." + (corre ? "playing" : "waiting"), Tiendas.num(r, "players", 0)).getString(), x0 + 6, y + 11.5F, 0.54F, 0.4F,
                    x1 - x0 - 12, 0xFFE9CFE0, false, false);
            if (!corre && !mia) {
                int id = Tiendas.num(r, "id", 0);
                hitIn(x0, y, x1, y + 19, top, s.cy1, () -> {
                    Draft.send(DraftNet.Pide.JOIN, id, "");
                    ClientHooks.open(new DraftScreen());
                });
            }
            y += 22;
            n++;
        }
        if (n == 0) {
            D.fit(g, font(), Component.translatable("celular.doodle.no_rooms").getString(), x0 + 1, y, 0.6F, 0.42F, x1 - x0, 0xFFC9A6C2, false, false);
            y += 10;
        }
        g.noScissor();
        scroll.update(y - y0 + 6, s.cy1 - top);
    }

    private boolean apretado;
    private double movido;

    @Override
    boolean click(double x, double y, int b) {
        apretado = true;
        movido = 0;
        return true;
    }

    @Override
    boolean release(double x, double y, int b) {
        if (apretado && movido < 4) {
            clickHits(x, y);
        }
        apretado = false;
        return true;
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        movido += Math.abs(dy) + Math.abs(dx);
        scroll.drag(dy);
        return true;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        scroll.wheel(d);
        return true;
    }

    void prueba(int baja) {
        scroll.target = baja;
    }
}
