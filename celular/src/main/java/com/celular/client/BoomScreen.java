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

/**
 * Boom! en grande: el celular se pone de lado y crece hasta llenar la pantalla. Todos están sentados alrededor de una mesa: los demás con
 * sus cartas en la mano, en medio el mazo y las cartas tiradas, y tú abajo. Las cartas vuelan de un lado a otro. Antes de empezar es la
 * sala de espera; al terminar, el ganador y los puntos.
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
    public void removed() {
        Mano.soltar();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Font font() {
        return Letra.get();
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
        if (Boom.mesa == null || !Tiendas.bool(Boom.mesa, "started", false)) {
            g.fillGradient(sx0 + 4, sy0 + 4, sx1 - 4, sy1 - 4, 0x30FFFFFF, 0x00000000);
        }
        JsonObject m = Boom.mesa;
        if (m == null) {
            center(g, tr("celular.boom.no_table"), (sx0 + sx1) / 2F, (sy0 + sy1) / 2F - 4, 0xFFFFFFFF, 1F);
            button(g, (sx0 + sx1) / 2 - 40, (sy0 + sy1) / 2 + 10, (sx0 + sx1) / 2 + 40, (sy0 + sy1) / 2 + 26, tr("celular.boom.close"),
                    0xFF9A948C, mx, my, this::onClose);
            return;
        }
        if (!Tiendas.bool(m, "started", false)) {
            drawLobby(g, m, mx, my);
        } else {
            drawGame(g, m, mx, my);
            if (Tiendas.bool(m, "over", false)) {
                irse = false;
                drawOver(g, m, mx, my);
            } else if (irse) {
                preguntaIrse(g, mx, my);
                return;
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
                String name = D.cut(font(), Caras.nombre(p), (int) ((slotW - 8) / 0.7F));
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

    private void avatar(G g, JsonObject p, int x, int y, int size) {
        Caras.cara(g, p, x, y, size, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ la mesa

    static final net.minecraft.resources.ResourceLocation CUARTO = com.celular.plat.Ids.mod("textures/gui/cuarto_boom.jpg"),
            MESA = com.celular.plat.Ids.mod("textures/gui/mesa_boom.png");

    /** Una carta en el aire: {@code c} = -1 si va boca abajo. */
    private static final class Vuelo {
        int c;
        float ax, ay, bx, by, giro;
        long t0, dura;
    }

    private record Globo(String t, int color, long at) {
    }

    private final List<Vuelo> vuelos = new ArrayList<>();
    /** Las últimas cartas tiradas: carta y cuánto quedó chueca. */
    private final List<float[]> monton = new ArrayList<>();
    private final java.util.Map<Integer, Globo> globos = new java.util.HashMap<>();
    private int[] antes = new int[0];
    private int rondaAntes = -1, topAntes = -1, colorAntes = -1, versionAntes = -1;
    private String turnoAntes = "";
    private boolean irse;

    private float mx0, my0, rx, ry;

    /** Dónde está sentado el jugador {@code k} lugares después de mí (0 = yo) de {@code n}: la orilla de la mesa. */
    private float[] lugar(int k, int n) {
        if (k == 0) {
            return new float[]{mx0, sy1 - 20};
        }
        int m = n - 1;
        double a = Math.toRadians(m == 1 ? 270 : m == 2 ? 226 + 88 * (k - 1) : 194 + 152.0 / (m - 1) * (k - 1));
        return new float[]{mx0 + rx * (float) Math.cos(a), my0 + ry * (float) Math.sin(a)};
    }

    private int anchoCarta() {
        return Math.max(22, Math.min(40, (sy1 - sy0) / 7));
    }

    private float mazoX() {
        return mx0 - anchoCarta() / 2F - 8;
    }

    private float montonX() {
        return mx0 + anchoCarta() / 2F + 8;
    }

    private float centroY() {
        return my0 - (sy1 - sy0) * 0.055F;
    }

    /** Ve qué cambió desde la última vez: cartas que vuelan, lo que grita cada quien. */
    private void novedades(JsonObject m, JsonArray ps, int seat) {
        if (versionAntes == Boom.version) {
            return;
        }
        boolean primera = versionAntes < 0;
        versionAntes = Boom.version;
        int n = ps.size(), top = Tiendas.num(m, "top", -1), color = Tiendas.num(m, "color", 0), ronda = Tiendas.num(m, "round", 0);
        long now = System.currentTimeMillis();
        int[] c = new int[n];
        for (int i = 0; i < n; i++) {
            c[i] = Tiendas.num(ps.get(i).getAsJsonObject(), "count", 0);
        }
        boolean repartir = ronda != rondaAntes;
        if (repartir) {
            monton.clear();
            globos.clear();
            choosing = -1;
        }
        JsonArray log = Tiendas.arr(m, "log");
        String[] ult = log.isEmpty() ? new String[]{""} : log.get(log.size() - 1).getAsString().split("\\|");
        int va = 0;
        if (!primera || repartir && !Tiendas.bool(m, "over", false)) {
            boolean nuevaMano = repartir && !primera || repartir && java.util.Arrays.stream(c).allMatch(q -> q == Reglas.HAND);
            for (int i = 0; i < n; i++) {
                int mas = nuevaMano ? c[i] : antes.length == n ? c[i] - antes[i] : 0;
                float[] l = lugar(Math.floorMod(i - seat, n), n);
                for (int q = 0; q < Math.min(7, mas); q++) {
                    volar(-1, mazoX(), centroY(), l[0], l[1], now + (nuevaMano ? (q * n + i) * 45L : va++ * 110L), 300);
                }
                if (!repartir && mas < 0 && top >= 0) {
                    volar(top, l[0], l[1], montonX(), centroY(), now, 280);
                }
            }
        }
        // lo que dice cada quien
        for (int q = Math.max(0, log.size() - 2); q < log.size() && !primera; q++) {
            String[] p = log.get(q).getAsString().split("\\|");
            for (int i = 0; i < n && p.length > 1; i++) {
                if (Tiendas.str(ps.get(i).getAsJsonObject(), "name").equals(p[1])) {
                    Globo g = p[0].equals("boom") ? new Globo("¡BOOM!", 0xFFE5484D, now) : p[0].equals("noboom") ? new Globo("+2", 0xFF6B4FB3, now) : null;
                    if (g != null && (globos.get(i) == null || now - globos.get(i).at > 2500)) {
                        globos.put(i, g);
                    }
                }
            }
        }
        if (top >= 0 && (top != topAntes || ult[0].equals("play") && !primera && !turnName(ps).equals(turnoAntes) || monton.isEmpty())) {
            monton.add(new float[]{top, monton.isEmpty() ? 4 : (float) (Math.random() * 34 - 17), now + (primera || repartir ? 0 : 260)});
            while (monton.size() > 6) {
                monton.remove(0);
            }
        }
        antes = c;
        topAntes = top;
        colorAntes = color;
        rondaAntes = ronda;
        turnoAntes = turnName(ps);
    }

    private void volar(int c, float ax, float ay, float bx, float by, long t0, long dura) {
        Vuelo v = new Vuelo();
        v.c = c;
        v.ax = ax;
        v.ay = ay;
        v.bx = bx;
        v.by = by;
        v.t0 = t0;
        v.dura = dura;
        v.giro = (float) (Math.random() * 200 - 100);
        vuelos.add(v);
    }

    /** Una carta con giro alrededor de su centro ({@code c} = -1: el revés). */
    private void girada(G g, int c, float cx, float cy, int w, float grados, float esc) {
        g.push();
        g.translate(cx, cy, 0);
        g.rotate((float) Math.toRadians(grados));
        g.scale(esc, esc, 1);
        int h = Math.round(w * 1.45F);
        if (c < 0) {
            Boom.back(g, -w / 2, -h / 2, w);
        } else {
            Boom.card(g, c, -w / 2, -h / 2, w, false);
        }
        g.pop();
    }

    private void drawGame(G g, JsonObject m, int mx, int my) {
        JsonArray ps = Tiendas.arr(m, "players");
        int seat = Tiendas.num(m, "seat", 0), n = ps.size(), W = sx1 - sx0, H = sy1 - sy0, cw = anchoCarta();
        long now = System.currentTimeMillis();
        mx0 = (sx0 + sx1) / 2F;
        my0 = sy0 + H * 0.585F;
        rx = W * 0.385F;
        ry = H * 0.315F;
        novedades(m, ps, seat);
        Nitido.imagen(g, CUARTO, 0, 0, 1000, 480, sx0, sy0, W, H, 12, 0xFFFFFFFF);
        boolean myTurn = Tiendas.bool(m, "myTurn", false), drew = Tiendas.bool(m, "drew", false);
        int color = Math.min(3, Tiendas.num(m, "color", 0)), dir = Tiendas.num(m, "dir", 1);
        float left = Math.max(0, Math.min(1, (Tiendas.lng(m, "turnLeft") - (now - Boom.receivedAt)) / 30000F));
        // los rivales: primero los de más atrás
        List<Integer> orden = new ArrayList<>();
        for (int k = 1; k < n; k++) {
            orden.add(k);
        }
        orden.sort((a, b) -> Float.compare(lugar(a, n)[1], lugar(b, n)[1]));
        int cara = Math.max(18, Math.min(30, H / 8));
        for (int k : orden) {
            cuerpo(g, ps.get((seat + k) % n).getAsJsonObject(), lugar(k, n), cara, left, now);
        }
        Nitido.imagen(g, MESA, 0, 0, 1000, 480, sx0, sy0, W, H, 12, 0xFFFFFFFF);
        // el sentido del juego: puntitos del color en juego que corren alrededor de la mesa
        double vuelta = now / 9000.0 * dir;
        for (int i = 0; i < 26; i++) {
            double a = (i / 26.0 + vuelta) * Math.PI * 2;
            float k = 0.35F + 0.65F * (dir > 0 ? i % 13 : 12 - i % 13) / 12F;
            D.circle(g, mx0 + rx * 0.62F * (float) Math.cos(a), my0 + ry * 0.60F * (float) Math.sin(a), 0.8F + 1.1F * k, D.alpha(Boom.COLOR[color], 0.25F + 0.6F * k));
        }
        for (int k : orden) {
            rival(g, ps.get((seat + k) % n).getAsJsonObject(), lugar(k, n), cara, (seat + k) % n, now);
        }
        // el mazo
        float dx = mazoX(), cy = centroY();
        int alto = Math.round(cw * 1.45F), pisos = Math.min(4, 1 + Tiendas.num(m, "deck", 0) / 25);
        for (int i = 0; i < pisos; i++) {
            Boom.back(g, Math.round(dx - cw / 2F), Math.round(cy - alto / 2F) - i * 2, cw);
        }
        int bx0 = Math.round(dx - cw / 2F), by0 = Math.round(cy - alto / 2F) - (pisos - 1) * 2;
        if (myTurn && !drew) {
            float pulso = 0.35F + 0.35F * (float) Math.sin(now / 200.0);
            boolean h = in(mx, my, bx0, by0, bx0 + cw, by0 + alto + 6);
            D.rrLine(g, bx0 - 2, by0 - 2, bx0 + cw + 2, by0 + alto + 2, 5, 1.4F, D.alpha(0xFFFFD84A, h ? 1F : pulso));
            hits.add(new Hit(bx0, by0, bx0 + cw, by0 + alto + 6, () -> Boom.send(BoomNet.Pide.DRAW)));
        }
        // las cartas tiradas, unas encima de otras
        for (int i = 0; i < monton.size(); i++) {
            float[] c = monton.get(i);
            if (now >= (long) c[2] || i == 0) {
                girada(g, (int) c[0], montonX(), cy, cw, c[1], 1F);
            }
        }
        // el color en juego, si la de arriba es un comodín
        int top = Tiendas.num(m, "top", -1);
        if (top >= 0 && Reglas.wild(top)) {
            float q = montonX() + cw / 2F + 8;
            D.circle(g, q, cy - alto / 2F + 4, 6.5F, 0xFFFFFFFF);
            D.circle(g, q, cy - alto / 2F + 4, 5.2F, Boom.COLOR[color]);
        }
        // de quién es el turno y lo último que pasó
        JsonArray log = Tiendas.arr(m, "log");
        String dice = log.isEmpty() ? "" : logLine(log.get(log.size() - 1).getAsString(), ps);
        if (!myTurn) {
            D.fit(g, font(), dice, mx0, cy + alto / 2F + 5, 0.66F, 0.42F, (int) (rx * 1.1F), 0xFFD9F2E4, true, true);
        }
        // mi mano, el tiempo y los botones
        drawHand(g, m, mx, my, myTurn, top, color);
        JsonArray hand = Tiendas.arr(m, "hand");
        if (myTurn) {
            float y = sy1 - Math.round(manoAncho() * 1.45F) - 24;
            String t = ChatFormatting.BOLD + tr("celular.boom.your_turn");
            float tw = font().width(t) * 0.85F + 16;
            D.rr(g, mx0 - tw / 2, y, mx0 + tw / 2, y + 12, 6, 0xFFFFD84A);
            D.fit(g, font(), t, mx0, y + 2.6F, 0.85F, 0.6F, 120, 0xFF4A2D1C, false, true);
            D.rr(g, mx0 - tw / 2, y + 13.5F, mx0 + tw / 2, y + 15.5F, 1, 0x50000000);
            D.rr(g, mx0 - tw / 2, y + 13.5F, mx0 - tw / 2 + tw * left, y + 15.5F, 1, left < 0.25F ? 0xFFE5484D : 0xFFFFD84A);
        }
        int b1 = sx1 - 8, b0 = b1 - 58, by = sy1 - 22;
        if (myTurn) {
            button(g, b0, by, b1, by + 15, tr(drew ? "celular.boom.pass" : "celular.boom.draw"), drew ? 0xFF6B6B70 : 0xFF2D8CDB, mx, my,
                    () -> Boom.send(drew ? BoomNet.Pide.PASS : BoomNet.Pide.DRAW));
        }
        JsonObject yo = ps.get(seat).getAsJsonObject();
        if (hand.size() == 2 && !Tiendas.bool(yo, "boom", false)) {
            float p = 0.5F + 0.5F * (float) Math.sin(now / 120.0);
            button(g, b0, by - 22, b1, by - 4, "¡BOOM!", D.mix(0xFFE5484D, 0xFFFF8A3D, p), mx, my, () -> Boom.send(BoomNet.Pide.BOOM));
        }
        globo(g, seat, mx0 + 70, sy1 - Math.round(manoAncho() * 1.45F) - 14, now);
        button(g, sx0 + 8, by, sx0 + 62, by + 15, tr("celular.game.leave"), 0xB0604030, mx, my, () -> irse = true);
        volando(g, now, cw);
        if (choosing >= 0) {
            drawColorPicker(g, mx, my);
        }
    }

    /** Un rival sentado (la mesa se dibuja encima) y, si le toca, el tiempo alrededor de su cara. */
    private void cuerpo(G g, JsonObject p, float[] l, int cara, float left, long now) {
        boolean turno = Tiendas.bool(p, "turn", false);
        float baja = turno ? (float) Math.sin(now / 260.0) * 0.7F : 0;
        if (turno) {
            D.circle(g, l[0], l[1] - cara * 0.9F, cara * 1.05F, D.alpha(0xFFFFD84A, 0.16F + 0.08F * (float) Math.sin(now / 260.0)));
        }
        Caras.sentado(g, p, l[0], l[1] + baja, cara, turno ? 0xFFFFD84A : 0xFFFFFFFF);
        if (turno) {
            D.arc(g, l[0], l[1] + baja - cara * 0.77F, cara * 0.86F, 1.8F, Math.max(0.02F, left), left < 0.25F ? 0xFFFF6B5E : 0xFFFFD84A);
        }
    }

    /** Lo de un rival que va sobre la mesa: sus cartas, su nombre y lo que grita. */
    private void rival(G g, JsonObject p, float[] l, int cara, int i, long now) {
        int count = Tiendas.num(p, "count", 0);
        // sus cartas en abanico, hacia el centro de la mesa
        float ax = mx0 - l[0], ay = my0 - ry * 0.15F - l[1], d = Math.max(1, (float) Math.hypot(ax, ay));
        float fx = l[0] + ax / d * 13, fy = l[1] + 9 + ay / d * 5, giro = (float) Math.toDegrees(Math.atan2(-ax, Math.max(14, Math.abs(ay)))) * 0.35F;
        int ver = Math.min(9, count), w = Math.max(10, cara / 2);
        float abre = Math.min(11, 54F / Math.max(1, ver));
        for (int q = 0; q < ver; q++) {
            float r = (q - (ver - 1) / 2F) * abre;
            girada(g, -1, fx + r * 0.42F, fy + Math.abs(r) * 0.06F, w, r + giro, 1F);
        }
        // placa con su nombre y cuántas le quedan
        String nom = Caras.nombre(p);
        float py = fy + w * 0.95F, tw = Math.min(62, font().width(nom) * 0.62F + 10);
        if (Math.abs(l[0] - mx0) < 24) {              // el de enfrente: su nombre va junto a su cara (abajo está el mazo)
            fx = l[0] + cara * 0.9F + tw / 2;
            py = l[1] - cara * 0.95F;
        }
        D.rr(g, fx - tw / 2, py, fx + tw / 2, py + 9, 4.5F, 0xD02A1A10);
        D.fit(g, font(), nom, fx, py + 2, 0.62F, 0.4F, (int) tw - 6, 0xFFFFFFFF, false, true);
        float cx = fx + tw / 2 + 5;
        D.circle(g, cx, py + 4.5F, 5.4F, count <= 1 ? 0xFFE5484D : 0xFFFFFFFF);
        D.fit(g, font(), ChatFormatting.BOLD + "" + count, cx, py + 2, 0.66F, 0.5F, 10, count <= 1 ? 0xFFFFFFFF : 0xFF2A1A10, false, true);
        globo(g, i, l[0] + cara * 0.9F, l[1] - cara * 1.6F, now);
    }

    /** Lo que grita alguien, en un globito que brinca. */
    private void globo(G g, int i, float x, float y, long now) {
        Globo q = globos.get(i);
        if (q == null || now - q.at > 1900) {
            return;
        }
        float k = D.easeOut((now - q.at) / 180F), a = Math.min(1, (1900 - (now - q.at)) / 250F), sc = 0.4F + 0.6F * k;
        float w = font().width(q.t) * 1.1F + 12;
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        D.rr(g, -w / 2 - 1, -8, w / 2 + 1, 8, 8, D.alpha(0xFFFFFFFF, a));
        D.rr(g, -w / 2, -7, w / 2, 7, 7, D.alpha(q.color, a));
        D.fit(g, font(), ChatFormatting.BOLD + q.t, 0, -3.8F, 1.1F, 0.8F, 90, D.alpha(0xFFFFFFFF, a), false, true);
        g.pop();
    }

    private void volando(G g, long now, int cw) {
        vuelos.removeIf(v -> now > v.t0 + v.dura);
        for (Vuelo v : vuelos) {
            if (now < v.t0) {
                continue;
            }
            float k = D.easeOut((now - v.t0) / (float) v.dura);
            float x = v.ax + (v.bx - v.ax) * k, y = v.ay + (v.by - v.ay) * k - (float) Math.sin(k * Math.PI) * 12;
            girada(g, v.c, x, y, cw, v.giro * (1 - k), v.c >= 0 ? 0.7F + 0.3F * k : 1F - 0.45F * k);
        }
    }

    /** ¿Seguro que te vas? */
    private void preguntaIrse(G g, int mx, int my) {
        hits.clear();
        float cx = (sx0 + sx1) / 2F, cy = (sy0 + sy1) / 2F;
        g.push();
        g.translate(0, 0, 400);
        g.fill(sx0, sy0, sx1, sy1, 0x90000000);
        D.rr(g, cx - 88, cy - 34, cx + 88, cy + 34, 12, 0xFFFFF7EA);
        D.fit(g, font(), ChatFormatting.BOLD + tr("celular.game.leave_ask"), cx, cy - 24, 1F, 0.6F, 160, 0xFF2A1A10, false, true);
        D.fit(g, font(), tr("celular.game.leave_sub"), cx, cy - 9, 0.7F, 0.45F, 160, 0xFF7A6A5C, false, true);
        int a = Math.round(cx), b = Math.round(cy);
        button(g, a - 78, b + 8, a - 4, b + 24, tr("celular.game.stay"), 0xFF2F9E62, mx, my, () -> irse = false);
        button(g, a + 4, b + 8, a + 78, b + 24, tr("celular.game.leave"), 0xFFE5484D, mx, my, () -> {
            Boom.send(BoomNet.Pide.LEAVE);
            Boom.mesa = null;
            onClose();
        });
        g.pop();
    }

    private int manoAncho() {
        return Math.max(20, Math.min(36, (sy1 - sy0) / 6));
    }

    private static String ganador(JsonObject m) {
        String w = Tiendas.str(m, "winner");
        for (JsonElement e : Tiendas.arr(m, "players")) {
            if (Tiendas.str(e.getAsJsonObject(), "name").equals(w)) {
                return Caras.nombre(e.getAsJsonObject());
            }
        }
        return w;
    }

    private String turnName(JsonArray ps) {
        for (JsonElement e : ps) {
            if (Tiendas.bool(e.getAsJsonObject(), "turn", false)) {
                return Tiendas.str(e.getAsJsonObject(), "name");
            }
        }
        return "";
    }

    private String logLine(String l, JsonArray ps) {
        String[] p = l.split("\\|");
        for (JsonElement e : ps) {
            if (p.length > 1 && Tiendas.str(e.getAsJsonObject(), "name").equals(p[1])) {
                p[1] = Caras.nombre(e.getAsJsonObject());
            }
        }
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
        int maxW = sx1 - sx0 - 150;
        int cw = manoAncho();
        int step = Math.min(cw + 3, n > 1 ? (maxW - cw) / (n - 1) : cw);
        int total = step * (n - 1) + cw;
        int x0 = (sx0 + sx1) / 2 - total / 2;
        int y0 = sy1 - Math.round(cw * 1.45F) - 5;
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
            float q = n > 1 ? (i - (n - 1) / 2F) / ((n - 1) / 2F) : 0;       // en arco, como en la mano
            Boom.card(g, c, x0 + i * step, y0 - lift + Math.round(q * q * 3), cw, myTurn && !can);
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
        center(g, tr("celular.boom.winner", ganador(m)), cx, cy - 32, 0xFFFFFFFF, 0.9F);
        JsonArray ps = Tiendas.arr(m, "players");
        List<JsonObject> order = new ArrayList<>();
        for (JsonElement e : ps) {
            order.add(e.getAsJsonObject());
        }
        order.sort((a, b) -> Integer.compare(Tiendas.num(a, "points", 0), Tiendas.num(b, "points", 0)));
        int y = cy - 18;
        for (int i = 0; i < Math.min(6, order.size()); i++) {
            JsonObject p = order.get(i);
            text(g, (i + 1) + ". " + Caras.nombre(p), cx - 90, y, 0xFFFFFFFF, 0.65F, false);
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
            if (choosing >= 0 || irse) {
                choosing = -1;
                irse = false;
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

    void testIrse() {
        irse = true;
    }

    void testChoose(int idx) {
        choosing = idx;
    }
}
