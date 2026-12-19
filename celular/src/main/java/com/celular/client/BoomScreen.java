package com.celular.client;

import com.celular.cartas.Reglas;
import com.celular.net.BoomNet;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Boom! en grande: el celular se pone de lado y crece hasta llenar la pantalla. Arriba los rivales (con cuántas cartas tienen), en
 * medio el mazo y la última carta, abajo tu mano. Antes de empezar es la sala de espera; al terminar, el ganador y los puntos.
 */
public class BoomScreen extends BaseScreen {
    private final boolean animate;
    private final long openedAt = System.currentTimeMillis();
    private int px, py, pw, ph, sx0, sy0, sx1, sy1;
    /** Carta comodín elegida que espera el color (índice en la mano) o -1. */
    private int choosing = -1;

    private record Hit(int x0, int y0, int x1, int y1, Runnable run) {
    }

    private final List<Hit> hits = new ArrayList<>();

    public BoomScreen(boolean animate) {
        super(Component.literal("Boom!"));
        this.animate = animate;
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, Math.round((height - 16) * 2.05F));
        ph = Math.round(pw / 2.05F);
        px = width / 2 - pw / 2;
        py = height / 2 - ph / 2;
        sx0 = px + 9;
        sy0 = py + 5;
        sx1 = px + pw - 9;
        sy1 = py + ph - 5;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Font font() {
        return Minecraft.getInstance().font;
    }

    private void text(G g, String t, float x, float y, int color, float sc, boolean shadow) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, color, shadow);
        g.pop();
    }

    private void center(G g, String t, float cx, float y, int color, float sc) {
        text(g, t, cx - font().width(t) * sc / 2F, y, color, sc, true);
    }

    private boolean in(double x, double y, int x0, int y0, int x1, int y1) {
        return x >= x0 && x < x1 && y >= y0 && y < y1;
    }

    private void button(G g, int x0, int y0, int x1, int y1, String t, int color, int mx, int my, Runnable run) {
        boolean h = in(mx, my, x0, y0, x1, y1);
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2, h ? D.mix(color, 0xFFFFFFFF, 0.18F) : color);
        float sc = Math.min(1F, (x1 - x0 - 8) / (float) Math.max(1, font().width(t)));
        center(g, t, (x0 + x1) / 2F, (y0 + y1) / 2F - 4 * sc, 0xFFFFFFFF, sc);
        hits.add(new Hit(x0, y0, x1, y1, run));
    }

    private static String tr(String k, Object... a) {
        return Component.translatable(k, a).getString();
    }

    // ================================================================== dibujo

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(0, 0, width, height, 0x90000000);
        float k = animate ? D.easeOut((System.currentTimeMillis() - openedAt) / 420F) : 1F;
        if (k < 1F) {
            // el celular gira de parado a acostado y crece
            g.push();
            g.translate(width / 2F, height / 2F, 0);
            g.rotate((float) Math.toRadians(-90 * (1 - k)));
            float sc = 0.45F + 0.55F * k;
            g.scale(sc, sc, 1);
            D.rr(g, -pw / 2, -ph / 2, pw / 2, ph / 2, 18, 0xFF0B0B0E);
            D.rr(g, -pw / 2 + 9, -ph / 2 + 5, pw / 2 - 9, ph / 2 - 5, 12, 0xFF123A2A);
            g.pop();
            return;
        }
        D.rr(g, px, py, px + pw, py + ph, 18, 0xFF0B0B0E);
        D.rrLine(g, px, py, px + pw, py + ph, 18, 0xFF3A3A40);
        // la mesa: fieltro verde
        D.rr(g, sx0, sy0, sx1, sy1, 12, 0xFF14583C);
        g.fillGradient(sx0 + 4, sy0 + 4, sx1 - 4, sy1 - 4, 0x30FFFFFF, 0x00000000);
        JsonObject m = Boom.mesa;
        if (m == null) {
            center(g, tr("celular.boom.no_table"), (sx0 + sx1) / 2F, (sy0 + sy1) / 2F - 4, 0xFFFFFFFF, 1F);
            button(g, (sx0 + sx1) / 2 - 40, (sy0 + sy1) / 2 + 10, (sx0 + sx1) / 2 + 40, (sy0 + sy1) / 2 + 26, tr("celular.boom.close"),
                    0xFF8E8E93, mx, my, this::onClose);
            return;
        }
        if (!Tiendas.bool(m, "started", false)) {
            drawLobby(g, m, mx, my);
        } else {
            drawGame(g, m, mx, my);
            if (Tiendas.bool(m, "over", false)) {
                drawOver(g, m, mx, my);
            }
        }
        // cerrar (la mesa sigue: se puede volver desde la app)
        boolean hx = in(mx, my, sx1 - 18, sy0 + 3, sx1 - 4, sy0 + 17);
        D.circle(g, sx1 - 11, sy0 + 10, 7, hx ? 0xC0FFFFFF : 0x60FFFFFF);
        D.icon(g, D.CLOSE, sx1 - 16, sy0 + 5, 10, 0xFF14583C);
        hits.add(new Hit(sx1 - 18, sy0 + 3, sx1 - 4, sy0 + 17, this::onClose));
    }

    private void drawLobby(G g, JsonObject m, int mx, int my) {
        int cx = (sx0 + sx1) / 2;
        center(g, "BOOM!", cx, sy0 + 10, 0xFFFFD84A, 2F);
        center(g, tr("celular.boom.lobby", Tiendas.str(m, "name")), cx, sy0 + 30, 0xFFE0F2E9, 0.8F);
        JsonArray ps = Tiendas.arr(m, "players");
        int n = ps.size();
        int slotW = Math.min(64, (sx1 - sx0 - 20) / 6);
        int x = cx - (6 * slotW) / 2, y = sy0 + 44;
        for (int i = 0; i < 6; i++) {
            int x0 = x + i * slotW + 2;
            D.rr(g, x0, y, x0 + slotW - 4, y + 48, 8, i < n ? 0x40FFFFFF : 0x18FFFFFF);
            if (i < n) {
                JsonObject p = ps.get(i).getAsJsonObject();
                avatar(g, p, x0 + slotW / 2 - 10, y + 6, 16);
                String name = D.cut(font(), Tiendas.str(p, "name"), (int) ((slotW - 8) / 0.7F));
                center(g, name, x0 + (slotW - 4) / 2F, y + 28, 0xFFFFFFFF, 0.7F);
                if (Tiendas.num(p, "wins", 0) > 0) {
                    center(g, "★ " + Tiendas.num(p, "wins", 0), x0 + (slotW - 4) / 2F, y + 37, 0xFFFFD84A, 0.6F);
                }
            } else {
                center(g, "?", x0 + (slotW - 4) / 2F, y + 18, 0x60FFFFFF, 1.2F);
            }
        }
        y += 58;
        boolean host = Tiendas.bool(m, "host", false);
        if (host) {
            int bw = 82;
            button(g, cx - bw - bw / 2 - 6, y, cx - bw / 2 - 6, y + 16, tr("celular.boom.add_bot"), 0xFF2D8CDB, mx, my,
                    () -> Boom.send(BoomNet.Pide.ADD_BOT));
            button(g, cx - bw / 2, y, cx + bw / 2, y + 16, tr("celular.boom.start"), n >= 2 ? 0xFFE5484D : 0xFF6B6B70, mx, my,
                    () -> Boom.send(BoomNet.Pide.START));
            button(g, cx + bw / 2 + 6, y, cx + bw + bw / 2 + 6, y + 16, tr("celular.boom.remove_bot"), 0xFF6B6B70, mx, my,
                    () -> Boom.send(BoomNet.Pide.KICK_BOT));
            y += 22;
            center(g, tr(n >= 2 ? "celular.boom.ready" : "celular.boom.need_two"), cx, y, 0xFFE0F2E9, 0.7F);
        } else {
            center(g, tr("celular.boom.wait_host"), cx, y + 4, 0xFFE0F2E9, 0.8F);
        }
        button(g, sx0 + 8, sy1 - 22, sx0 + 70, sy1 - 8, tr("celular.boom.leave"), 0xFF6B6B70, mx, my, () -> {
            Boom.send(BoomNet.Pide.LEAVE);
            onClose();
        });
    }

    /** Cara del jugador (o el dibujo del bot). */
    private void avatar(G g, JsonObject p, int x, int y, int size) {
        if (Tiendas.bool(p, "bot", false)) {
            String name = Tiendas.str(p, "name");
            String icon = switch (name) {
                case "Creeper" -> "minecraft:creeper_head";
                case "Zombi" -> "minecraft:zombie_head";
                case "Esqueleto" -> "minecraft:skeleton_skull";
                case "Enderman" -> "minecraft:ender_eye";
                case "Ajolote" -> "minecraft:axolotl_bucket";
                case "Abeja" -> "minecraft:honeycomb";
                case "Golem" -> "minecraft:iron_block";
                default -> "minecraft:emerald";
            };
            float sc = size / 16F;
            g.push();
            g.translate(x, y, 0);
            g.scale(sc, sc, 1);
            g.renderItem(Tiendas.stack(icon), 0, 0);
            g.pop();
        } else {
            UUID id;
            try {
                id = UUID.fromString(Tiendas.str(p, "id"));
            } catch (Exception e) {
                id = new UUID(0, 0);
            }
            D.faceRound(g, id, x, y, size, 0xFFFFFFFF);
        }
    }

    private void drawGame(G g, JsonObject m, int mx, int my) {
        JsonArray ps = Tiendas.arr(m, "players");
        int seat = Tiendas.num(m, "seat", 0);
        int n = ps.size();
        int cx = (sx0 + sx1) / 2, W = sx1 - sx0, H = sy1 - sy0;
        // rivales arriba, en orden de juego a partir de mí
        int others = n - 1;
        int ow = Math.min(90, (W - 40) / Math.max(1, others));
        int ox = cx - others * ow / 2;
        for (int k = 1; k < n; k++) {
            JsonObject p = ps.get((seat + k) % n).getAsJsonObject();
            int x0 = ox + (k - 1) * ow, y0 = sy0 + 6;
            boolean turn = Tiendas.bool(p, "turn", false);
            D.rr(g, x0 + 2, y0, x0 + ow - 2, y0 + 30, 8, turn ? 0x70FFD84A : 0x30000000);
            avatar(g, p, x0 + 6, y0 + 4, 12);
            text(g, D.cut(font(), Tiendas.str(p, "name"), (int) ((ow - 28) / 0.65F)), x0 + 21, y0 + 5, 0xFFFFFFFF, 0.65F, true);
            int count = Tiendas.num(p, "count", 0);
            int cw = 7;
            int shown = Math.min(count, Math.max(1, (ow - 40) / 3));
            for (int i = 0; i < shown; i++) {
                Boom.back(g, x0 + 21 + i * 3, y0 + 14, cw);
            }
            text(g, "x" + count, x0 + ow - 18, y0 + 18, 0xFFFFFFFF, 0.65F, true);
            if (Tiendas.bool(p, "boom", false) && count <= 1) {
                D.rr(g, x0 + ow - 30, y0 - 3, x0 + ow - 2, y0 + 6, 4, 0xFFE5484D);
                text(g, "BOOM!", x0 + ow - 28, y0 - 1, 0xFFFFFFFF, 0.5F, false);
            }
        }
        // centro: mazo, carta de arriba, color en juego y sentido
        int cardW = Math.max(26, Math.min(40, H / 6));
        int midY = sy0 + 44 + (H - 44 - cardW * 2 - 30) / 2;
        int deckX = cx - cardW - 14;
        Boom.back(g, deckX, midY, cardW);
        Boom.back(g, deckX + 2, midY - 2, cardW);
        boolean myTurn = Tiendas.bool(m, "myTurn", false);
        boolean drew = Tiendas.bool(m, "drew", false);
        if (myTurn && !drew) {
            hits.add(new Hit(deckX, midY - 2, deckX + cardW + 2, midY + Math.round(cardW * 1.45F), () -> Boom.send(BoomNet.Pide.DRAW)));
            if (in(mx, my, deckX, midY, deckX + cardW, midY + Math.round(cardW * 1.45F))) {
                D.rrLine(g, deckX + 1, midY - 3, deckX + cardW + 3, midY + Math.round(cardW * 1.45F) - 1, 4, 0xFFFFD84A);
            }
        }
        center(g, tr("celular.boom.deck", Tiendas.num(m, "deck", 0)), deckX + cardW / 2F + 1, midY + cardW * 1.45F + 3, 0xFFBFE3D1, 0.55F);
        int top = Tiendas.num(m, "top", -1);
        if (top >= 0) {
            Boom.card(g, top, cx + 6, midY, cardW, false);
        }
        int color = Tiendas.num(m, "color", 0);
        D.circle(g, cx + 6 + cardW + 14, midY + 10, 7, 0xFFFFFFFF);
        D.circle(g, cx + 6 + cardW + 14, midY + 10, 6, Boom.COLOR[Math.min(3, color)]);
        text(g, Tiendas.num(m, "dir", 1) > 0 ? "»" : "«", cx + 6 + cardW + 10, midY + 20, 0xFFFFFFFF, 1.4F, true);
        // quién juega y el tiempo
        String who = myTurn ? tr("celular.boom.your_turn") : tr("celular.boom.turn_of", turnName(ps));
        center(g, who, cx, midY - 12, myTurn ? 0xFFFFD84A : 0xFFE0F2E9, 0.8F);
        long left = Tiendas.lng(m, "turnLeft") - (System.currentTimeMillis() - Boom.receivedAt);
        float tk = Math.max(0, Math.min(1, left / 30000F));
        g.fill(cx - 40, midY - 3, cx + 40, midY - 1, 0x40000000);
        g.fill(cx - 40, midY - 3, cx - 40 + Math.round(80 * tk), midY - 1, tk < 0.25F ? 0xFFE5484D : 0xFFFFD84A);
        // lo último que pasó
        JsonArray log = Tiendas.arr(m, "log");
        if (!log.isEmpty()) {
            center(g, logLine(log.get(log.size() - 1).getAsString()), cx, midY + cardW * 1.45F + 12, 0xFFBFE3D1, 0.6F);
        }
        // mi mano
        drawHand(g, m, mx, my, myTurn, top, color);
        // botones a la derecha
        int bx1 = sx1 - 8, bx0 = bx1 - 62;
        int by = sy1 - 60;
        JsonArray hand = Tiendas.arr(m, "hand");
        if (myTurn && drew) {
            button(g, bx0, by, bx1, by + 15, tr("celular.boom.pass"), 0xFF6B6B70, mx, my, () -> Boom.send(BoomNet.Pide.PASS));
        } else if (myTurn) {
            button(g, bx0, by, bx1, by + 15, tr("celular.boom.draw"), 0xFF2D8CDB, mx, my, () -> Boom.send(BoomNet.Pide.DRAW));
        }
        JsonObject me = null;
        for (JsonElement e : ps) {
            if (Tiendas.bool(e.getAsJsonObject(), "me", false)) {
                me = e.getAsJsonObject();
            }
        }
        if (hand.size() == 2 && me != null && !Tiendas.bool(me, "boom", false)) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 120.0);
            button(g, bx0, by + 19, bx1, by + 37, "¡BOOM!", D.mix(0xFFE5484D, 0xFFFF8A3D, pulse), mx, my, () -> Boom.send(BoomNet.Pide.BOOM));
        }
        if (choosing >= 0) {
            drawColorPicker(g, mx, my);
        }
    }

    private String turnName(JsonArray ps) {
        for (JsonElement e : ps) {
            if (Tiendas.bool(e.getAsJsonObject(), "turn", false)) {
                return Tiendas.str(e.getAsJsonObject(), "name");
            }
        }
        return "";
    }

    private String logLine(String l) {
        String[] p = l.split("\\|");
        return switch (p[0]) {
            case "play" -> {
                int c = Integer.parseInt(p[2]);
                yield tr("celular.boom.log.play", p[1], cardName(c, Integer.parseInt(p[3])));
            }
            case "draw" -> tr("celular.boom.log.draw", p[1]);
            case "boom" -> tr("celular.boom.log.boom", p[1]);
            case "noboom" -> tr("celular.boom.log.noboom", p[1]);
            case "join" -> tr("celular.boom.log.join", p[1]);
            case "left" -> tr("celular.boom.log.left", p[1]);
            case "win" -> tr("celular.boom.log.win", p[1]);
            case "start" -> tr("celular.boom.log.start");
            default -> "";
        };
    }

    private static String cardName(int c, int color) {
        int v = Reglas.value(c);
        String col = tr("celular.boom.color." + Math.min(3, Reglas.wild(c) ? color : Reglas.color(c)));
        return v <= 9 ? v + " " + col : tr("celular.boom.card." + v) + (Reglas.wild(c) ? " → " : " ") + col;
    }

    private void drawHand(G g, JsonObject m, int mx, int my, boolean myTurn, int top, int color) {
        JsonArray hand = Tiendas.arr(m, "hand");
        int n = hand.size();
        if (n == 0) {
            return;
        }
        int maxW = sx1 - sx0 - 90;
        int cw = Math.max(20, Math.min(36, (sy1 - sy0) / 6));
        int step = Math.min(cw + 3, n > 1 ? (maxW - cw) / (n - 1) : cw);
        int total = step * (n - 1) + cw;
        int x0 = (sx0 + sx1 - 70) / 2 - total / 2;
        int y0 = sy1 - Math.round(cw * 1.45F) - 6;
        int hover = -1;
        for (int i = n - 1; i >= 0; i--) {
            int x = x0 + i * step;
            int w = i == n - 1 ? cw : step;
            if (in(mx, my, x, y0 - 8, x + w, sy1)) {
                hover = i;
                break;
            }
        }
        for (int i = 0; i < n; i++) {
            int c = hand.get(i).getAsInt();
            boolean can = myTurn && Reglas.playable(c, top, color) && (!Tiendas.bool(m, "drew", false) || i == n - 1);
            int lift = i == hover && can ? 8 : can ? 3 : 0;
            Boom.card(g, c, x0 + i * step, y0 - lift, cw, myTurn && !can);
        }
        for (int i = 0; i < n; i++) {
            int c = hand.get(i).getAsInt();
            boolean can = myTurn && Reglas.playable(c, top, color) && (!Tiendas.bool(m, "drew", false) || i == n - 1);
            int x = x0 + i * step, w = i == n - 1 ? cw : step;
            int idx = i;
            if (can) {
                hits.add(new Hit(x, y0 - 8, x + w, sy1, () -> {
                    if (Reglas.wild(c)) {
                        choosing = idx;
                    } else {
                        Boom.send(BoomNet.Pide.PLAY, idx, -1);
                    }
                }));
            }
        }
    }

    private void drawColorPicker(G g, int mx, int my) {
        int cx = (sx0 + sx1) / 2, cy = (sy0 + sy1) / 2;
        g.push();
        g.translate(0, 0, 400);
        D.rr(g, cx - 70, cy - 30, cx + 70, cy + 30, 10, 0xF0101014);
        center(g, tr("celular.boom.choose_color"), cx, cy - 24, 0xFFFFFFFF, 0.8F);
        for (int q = 0; q < 4; q++) {
            int x = cx - 54 + q * 36, y = cy - 8;
            boolean h = in(mx, my, x - 12, y - 12, x + 12, y + 12);
            D.circle(g, x, y + 6, h ? 13 : 11, Boom.COLOR[q]);
            center(g, tr("celular.boom.color." + q), x, y + 21, 0xFFFFFFFF, 0.5F);
            int col = q;
            hits.add(new Hit(x - 13, y - 7, x + 13, y + 19, () -> {
                Boom.send(BoomNet.Pide.PLAY, choosing, col);
                choosing = -1;
            }));
        }
        g.pop();
    }

    private void drawOver(G g, JsonObject m, int mx, int my) {
        int cx = (sx0 + sx1) / 2, cy = (sy0 + sy1) / 2;
        g.push();
        g.translate(0, 0, 400);
        g.fill(sx0, sy0, sx1, sy1, 0xA0000000);
        D.rr(g, cx - 110, cy - 56, cx + 110, cy + 56, 12, 0xF0101014);
        center(g, "¡BOOM!", cx, cy - 50, 0xFFFFD84A, 1.6F);
        center(g, tr("celular.boom.winner", Tiendas.str(m, "winner")), cx, cy - 32, 0xFFFFFFFF, 0.9F);
        JsonArray ps = Tiendas.arr(m, "players");
        List<JsonObject> order = new ArrayList<>();
        for (JsonElement e : ps) {
            order.add(e.getAsJsonObject());
        }
        order.sort((a, b) -> Integer.compare(Tiendas.num(a, "points", 0), Tiendas.num(b, "points", 0)));
        int y = cy - 18;
        for (int i = 0; i < Math.min(6, order.size()); i++) {
            JsonObject p = order.get(i);
            text(g, (i + 1) + ". " + Tiendas.str(p, "name"), cx - 90, y, 0xFFFFFFFF, 0.65F, false);
            String pts = tr("celular.boom.points", Tiendas.num(p, "points", 0));
            text(g, pts, cx + 90 - font().width(pts) * 0.65F, y, 0xFFBFE3D1, 0.65F, false);
            y += 8;
        }
        if (Tiendas.bool(m, "host", false)) {
            button(g, cx - 92, cy + 34, cx - 4, cy + 50, tr("celular.boom.again"), 0xFFE5484D, mx, my, () -> Boom.send(BoomNet.Pide.START));
        } else {
            center(g, tr("celular.boom.wait_host"), cx - 48, cy + 38, 0xFFBFE3D1, 0.6F);
        }
        button(g, cx + 4, cy + 34, cx + 92, cy + 50, tr("celular.boom.leave"), 0xFF6B6B70, mx, my, () -> {
            Boom.send(BoomNet.Pide.LEAVE);
            onClose();
        });
        g.pop();
    }

    // ================================================================== entrada

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (choosing >= 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (in(x, y, h.x0(), h.y0(), h.x1(), h.y1())) {
                    ClientHooks.tap();
                    h.run().run();
                    return true;
                }
            }
            choosing = -1;
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (in(x, y, h.x0(), h.y0(), h.x1(), h.y1())) {
                ClientHooks.tap();
                h.run().run();
                return true;
            }
        }
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 256) {
            if (choosing >= 0) {
                choosing = -1;
                return true;
            }
            onClose();
            return true;
        }
        if (key == 32 && Boom.mesa != null && Tiendas.bool(Boom.mesa, "myTurn", false)) {
            Boom.send(Tiendas.bool(Boom.mesa, "drew", false) ? BoomNet.Pide.PASS : BoomNet.Pide.DRAW);
            return true;
        }
        if (key == 66) {     // B = ¡Boom!
            Boom.send(BoomNet.Pide.BOOM);
            return true;
        }
        return superKey(key, scan, mods);
    }

    // ================================================================== para la prueba automática

    void testChoose(int idx) {
        choosing = idx;
    }
}
