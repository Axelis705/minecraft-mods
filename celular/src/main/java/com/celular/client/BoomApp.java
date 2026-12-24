package com.celular.client;

import com.celular.net.BoomNet;
import com.celular.plat.client.G;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;

/**
 * Boom! en el celular: crear una mesa (con amigos o contra bots), unirse a una que esté abierta en el servidor o volver a la tuya. La
 * partida se juega con el celular de lado y en grande ({@link BoomScreen}).
 */
final class BoomApp extends App {
    static final int RED = 0xFFE5484D, GREEN = 0xFF14583C;
    private final Scroll scroll = new Scroll();
    private long askedAt;

    BoomApp(PhoneScreen s) {
        super(s, D.APP_BOOM, "boom");
    }

    @Override
    int bg() {
        return GREEN;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    @Override
    void enter() {
        Boom.send(BoomNet.Pide.STATE);
        Boom.send(BoomNet.Pide.LIST);
        askedAt = System.currentTimeMillis();
    }

    private static String tr(String k, Object... a) {
        return Component.translatable(k, a).getString();
    }

    private void text(G g, String t, float x, float y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, color, false);
        g.pop();
    }

    private void pill(G g, int x0, int y0, int x1, int y1, String t, int color, int mx, int my, Runnable run) {
        boolean h = s.in(mx, my, x0, y0, x1, y1);
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2, h ? D.mix(color, 0xFFFFFFFF, 0.15F) : color);
        float sc = Math.min(0.75F, (x1 - x0 - 6) / (float) Math.max(1, font().width(t)));
        text(g, t, (x0 + x1) / 2F - font().width(t) * sc / 2F, (y0 + y1) / 2F - 4 * sc, 0xFFFFFFFF, sc);
        hit(x0, y0, x1, y1, run);
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, GREEN);
        g.fillGradient(s.dx0, s.dy0, s.dx1, s.dy0 + 90, 0x40FFFFFF, 0x00FFFFFF);
        // las mesas se actualizan solas cada 3 segundos
        if (System.currentTimeMillis() - askedAt > 3000) {
            askedAt = System.currentTimeMillis();
            Boom.send(BoomNet.Pide.LIST);
        }
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6, cx = (s.dx0 + s.dx1) / 2;
        int y = s.cy0 + 6;
        // logo: tres cartas en abanico y el nombre
        int cw = 18;
        g.push();
        Boom.card(g, com.celular.cartas.Reglas.card(3, 7), cx - 26, y + 3, cw, false);
        Boom.card(g, com.celular.cartas.Reglas.card(0, com.celular.cartas.Reglas.DRAW2), cx - 9, y, cw, false);
        Boom.card(g, com.celular.cartas.Reglas.card(4, com.celular.cartas.Reglas.WITHER), cx + 8, y + 3, cw, false);
        g.pop();
        y += 32;
        String title = "BOOM!";
        text(g, title, cx - font().width(title) * 0.9F, y, 0xFFFFD84A, 1.8F);
        y += 18;
        String sub = tr("celular.boom.subtitle");
        for (var l : font().split(Component.literal(sub), (int) ((x1 - x0) / 0.55F))) {
            g.push();
            g.translate(cx - font().width(l) * 0.55F / 2F, y, 0);
            g.scale(0.55F, 0.55F, 1);
            g.drawString(font(), l, 0, 0, 0xFFBFE3D1, false);
            g.pop();
            y += 6;
        }
        y += 6;
        if (Boom.mesa != null) {
            pill(g, x0, y, x1, y + 16, tr("celular.boom.back_table"), RED, mx, my, () -> ClientHooks.open(new BoomScreen(true)));
            y += 20;
            pill(g, x0, y, x1, y + 16, tr("celular.game.leave"), 0x50FFFFFF, mx, my, () -> {
                Boom.send(BoomNet.Pide.LEAVE);
                Boom.mesa = null;
            });
            y += 22;
        } else {
            pill(g, x0, y, x1, y + 16, tr("celular.boom.vs_bots"), RED, mx, my, () -> {
                Boom.send(BoomNet.Pide.CREATE, 3, -1);
                ClientHooks.open(new BoomScreen(true));
            });
            y += 20;
            pill(g, x0, y, x1, y + 16, tr("celular.boom.create"), 0xFF2D8CDB, mx, my, () -> {
                Boom.send(BoomNet.Pide.CREATE, 0, -1);
                ClientHooks.open(new BoomScreen(true));
            });
            y += 22;
        }
        text(g, tr("celular.boom.open_tables"), x0, y, 0xFFBFE3D1, 0.6F);
        y += 9;
        int count = 0;
        if (Boom.lista != null) {
            for (JsonElement e : Tiendas.arr(Boom.lista, "tables")) {
                JsonObject t = e.getAsJsonObject();
                if (y > s.cy1 - 18) {
                    break;
                }
                boolean started = Tiendas.bool(t, "started", false);
                boolean mine = Boom.mesa != null && Tiendas.num(Boom.mesa, "id", -1) == Tiendas.num(t, "id", -2);
                boolean h = s.in(mx, my, x0, y, x1, y + 18);
                D.rr(g, x0, y, x1, y + 18, 6, h && !started ? 0x50FFFFFF : 0x30000000);
                Boom.back(g, x0 + 4, y + 3, 8);
                text(g, D.cut(font(), tr("celular.boom.table_of", Tiendas.str(t, "name")), (int) ((x1 - x0 - 50) / 0.65F)), x0 + 16, y + 3,
                        0xFFFFFFFF, 0.65F);
                text(g, tr(started ? "celular.boom.playing" : "celular.boom.waiting", Tiendas.num(t, "players", 0)), x0 + 16, y + 11,
                        started ? 0xFFFF9F9F : 0xFFBFE3D1, 0.5F);
                if (!started && !mine) {
                    int id = Tiendas.num(t, "id", 0);
                    hit(x0, y, x1, y + 18, () -> {
                        Boom.send(BoomNet.Pide.JOIN, id, -1);
                        ClientHooks.open(new BoomScreen(true));
                    });
                }
                y += 21;
                count++;
            }
        }
        if (count == 0) {
            text(g, tr("celular.boom.no_tables"), x0 + 2, y + 2, 0xFF8FC7AC, 0.55F);
        }
        drawPress(g);
    }

    @Override
    boolean click(double x, double y, int b) {
        return clickHits(x, y);
    }
}
