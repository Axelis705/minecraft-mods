package com.celular.client;

import com.celular.net.DraftNet;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * La subasta de Draft! con el celular de lado: la carta en el escenario, los demás a los lados con su dinero y su equipo, y abajo mi dinero,
 * mis cartas y cuánto doy. Arriba está la pregunta de la partida: al final se descubre cuánto vale cada carta para esa pregunta, una por
 * una, y gana el equipo con más puntos.
 */
public class DraftScreen extends BaseScreen {
    private static final net.minecraft.resources.ResourceLocation ESCENARIO = com.celular.plat.Ids.mod("textures/gui/escenario_draft.jpg");
    private static final int SALA = 0, OFERTAS = 1, GOLPE = 2, FIN = 3, PREGUNTA = 4, ORO = DraftApp.ORO, ROSA = DraftApp.ROSA, PANEL = 0xD8241038;

    private final long openedAt = System.currentTimeMillis();
    private int px, py, pw, ph, x0, y0, x1, y1;
    private final Confeti confeti = new Confeti();
    /** Cuánto voy a ofrecer. */
    private int doy = 1;
    private boolean irse;

    private int faseAntes = -1, logsAntes = -1, cartaAntes = -1, ofertaAntes, versionAntes = -1, reveladas;
    private long cartaAt, golpeAt, finAt, ofertaAt, preguntaAt;

    private record Globo(String t, int color, long at) {
    }

    private final Map<String, Globo> globos = new HashMap<>();

    private record Hit(int x0, int y0, int x1, int y1, Runnable run) {
    }

    private final List<Hit> hits = new ArrayList<>();
    /** Dónde quedó el siguiente lugar vacío de cada jugador (ahí vuela la carta vendida). */
    private final Map<String, float[]> lugares = new HashMap<>();

    public DraftScreen() {
        super(Component.literal("Draft!"));
    }

    @Override
    protected void init() {
        pw = Math.min(width - 12, Math.round((height - 12) * 2.05F));
        ph = Math.round(pw / 2.05F);
        px = width / 2 - pw / 2;
        py = height / 2 - ph / 2;
        x0 = px + 5;
        y0 = py + 5;
        x1 = px + pw - 5;
        y1 = py + ph - 5;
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

    private static Font font() {
        return Letra.get();
    }

    private static String tr(String k, Object... a) {
        return DraftApp.tr(k, a);
    }

    private static String neg(String t) {
        return ChatFormatting.BOLD + t;
    }

    private boolean in(double x, double y, float a, float b, float c, float d) {
        return x >= a && x < c && y >= b && y < d;
    }

    private void centro(G g, String t, float cx, float y, int c, float sc, float w) {
        D.fit(g, font(), t, cx, y, sc, sc * 0.5F, (int) w, c, false, true);
    }

    private void boton(G g, float a, float b, float c, float d, String t, int col, int mx, int my, Runnable run) {
        boolean h = run != null && in(mx, my, a, b, c, d);
        D.rr(g, a, b, c, d, (d - b) / 2F, h ? D.mix(col, 0xFFFFFFFF, 0.16F) : col);
        centro(g, neg(t), (a + c) / 2F, (b + d) / 2F - 3.2F, 0xFFFFFFFF, 0.9F, c - a - 8);
        if (run != null) {
            hits.add(new Hit(Math.round(a), Math.round(b), Math.round(c), Math.round(d), run));
        }
    }

    // ================================================================== dibujo

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        hits.clear();
        int[] fu = FundasApp.actual();
        int aro = fu[0] == 0 ? PhoneScreen.CASE[ClientHooks.lastColor][1] : FundasApp.borde(fu[0], fu[1]);
        g.fill(0, 0, width, height, 0x90000000);
        float k = D.easeOut((System.currentTimeMillis() - openedAt) / 380F);
        if (k < 1F) {
            g.push();
            g.translate(width / 2F, height / 2F, 0);
            g.rotate((float) Math.toRadians(-90 * (1 - k)));
            float sc = 0.45F + 0.55F * k;
            g.scale(sc, sc, 1);
            D.rr(g, -pw / 2F, -ph / 2F, pw / 2F, ph / 2F, 18, aro);
            D.rr(g, -pw / 2F + 3, -ph / 2F + 3, pw / 2F - 3, ph / 2F - 3, 15, 0xFF0B0A09);
            D.rr(g, -pw / 2F + 6, -ph / 2F + 6, pw / 2F - 6, ph / 2F - 6, 12, 0xFF5A1B50);
            g.pop();
            return;
        }
        D.shadow(g, px, py + 4, px + pw, py + ph + 3, 18, 6, 0x70000000);
        D.rr(g, px, py, px + pw, py + ph, 18, aro);
        D.rr(g, px + 2.4F, py + 2.4F, px + pw - 2.4F, py + ph - 2.4F, 15.8F, 0xFF0B0A09);
        Nitido.imagen(g, ESCENARIO, 0, 0, 1000, 480, x0, y0, x1 - x0, y1 - y0, 13, 0xFFFFFFFF);
        JsonObject m = Draft.sala;
        if (m == null) {
            centro(g, Component.translatable("celular.doodle.connecting").getString(), width / 2F, height / 2F - 4, 0xFFFFFFFF, 1F, 200);
        } else {
            novedades(m);
            int f = Draft.fase();
            if (f == SALA) {
                espera(g, m, mx, my);
            } else if (f == PREGUNTA) {
                laPregunta(g, m);
            } else if (f == FIN) {
                finales(g, m, mx, my);
            } else {
                subasta(g, m, f, mx, my);
            }
            if (irse && f != SALA && f != FIN) {
                preguntaIrse(g, mx, my);
            }
        }
        if (!irse) {
            boolean hx = in(mx, my, x1 - 17, y0 + 3, x1 - 3, y0 + 17);
            D.circle(g, x1 - 10, y0 + 10, 6.5F, hx ? 0xFFFFFFFF : 0xC0FFFFFF);
            D.icon(g, D.CLOSE, x1 - 14, y0 + 6, 8, 0xFF5A1B50);
            hits.add(new Hit(x1 - 17, y0 + 3, x1 - 3, y0 + 17, this::onClose));
        }
        confeti.draw(g);
        Peligro.draw(g, width, height);
    }

    /** Qué cambió: carta nueva, alguien dio más, se vendió, se acabó. */
    private void novedades(JsonObject m) {
        if (versionAntes == Draft.version) {
            return;
        }
        boolean primera = versionAntes < 0;
        versionAntes = Draft.version;
        long now = System.currentTimeMillis();
        int f = Draft.fase(), num = Tiendas.num(m, "number", 0) * 100 + Tiendas.num(m, "round", 0), of = Tiendas.num(m, "bid", 0);
        if (num != cartaAntes) {
            cartaAntes = num;
            cartaAt = now;
            globos.clear();
            if (!primera) {
                ClientHooks.play(com.celular.CelularReg.TAP.get(), 0.6F, 0.7F);
            }
        }
        if (of != ofertaAntes) {
            ofertaAt = now;
            ofertaAntes = of;
        }
        doy = Math.max(doy, of + 1);
        if (f != faseAntes) {
            if (f == GOLPE) {
                golpeAt = now;
                ClientHooks.play(com.celular.CelularReg.TAP.get(), 0.5F, 1F);
            } else if (f == PREGUNTA) {
                preguntaAt = now;
                ClientHooks.play(com.celular.CelularReg.UNLOCK.get(), 0.8F, 0.7F);
            } else if (f == FIN) {
                finAt = now;
                reveladas = 0;
            }
            if (f == OFERTAS) {
                doy = of + 1;
                irse = irse && faseAntes != FIN;
            }
            faseAntes = f;
        }
        JsonArray log = Tiendas.arr(m, "log");
        int n = Tiendas.num(m, "logN", 0), nuevos = primera ? 0 : Math.min(log.size(), Math.max(0, n - logsAntes));
        logsAntes = n;
        for (int i = log.size() - nuevos; i < log.size(); i++) {
            String[] p = log.get(i).getAsString().split("\\|");
            if (p[0].equals("bid")) {
                globos.put(p[1], new Globo("$" + p[2], 0xFF2F9E62, now));
                ClientHooks.play(com.celular.CelularReg.TAP.get(), 1.2F + 0.05F * Integer.parseInt(p[2]), 0.6F);
            } else if (p[0].equals("pass")) {
                globos.put(p[1], new Globo(tr("says_pass"), 0xFF7A6A86, now));
            }
        }
    }

    // ------------------------------------------------------------------ sala de espera

    private void espera(G g, JsonObject m, int mx, int my) {
        float cx = (x0 + x1) / 2F;
        g.fill(x0 + 13, y0, x1 - 13, y1, 0x00000000);
        D.rr(g, x0, y0, x1, y1, 13, 0x9A1C0A30);
        centro(g, neg("Draft!"), cx, y0 + 7, 0xFFFFFFFF, 1.9F, 200);
        centro(g, Component.translatable("celular.doodle.room_of", Tiendas.str(m, "name")).getString(), cx, y0 + 25, 0xFFE9CFE0, 0.8F, 200);
        boolean host = Tiendas.bool(m, "host", false);
        // la temática, con flechitas para cambiarla
        String t = Draft.nombre(m, "themeName");
        float tw = Math.max(110, font().width(t) + 50);
        D.rr(g, cx - tw / 2, y0 + 37, cx + tw / 2, y0 + 53, 8, ORO);
        centro(g, neg(t), cx, y0 + 41.6F, 0xFF4A1B4A, 1F, tw - 36);
        if (host) {
            for (int q = -1; q <= 1; q += 2) {
                int paso = q;
                float a = cx + q * (tw / 2 - 9);
                D.circle(g, a, y0 + 45, 6, in(mx, my, a - 7, y0 + 38, a + 7, y0 + 52) ? 0xFFFFFFFF : 0xFFFFE6A6);
                D.icon(g, q < 0 ? D.BACK : D.NEXT, Math.round(a - 4), y0 + 41, 8, 0xFF4A1B4A);
                hits.add(new Hit(Math.round(a - 9), y0 + 36, Math.round(a + 9), y0 + 54, () -> cambiar(m, paso)));
            }
        }
        JsonArray ps = Tiendas.arr(m, "players");
        int w = Math.min(54, (x1 - x0 - 16) / 6), n = ps.size();
        float ax = cx - 3 * w;
        int y = y0 + 62;
        for (int i = 0; i < 6; i++) {
            float c = ax + i * w + w / 2F;
            if (i < n) {
                JsonObject p = ps.get(i).getAsJsonObject();
                Caras.cara(g, p, Math.round(c) - 12, y + 1, 24, 0xFFFFFFFF);
                centro(g, Caras.nombre(p), c, y + 30, 0xFFFFFFFF, 0.7F, w - 3);
                if (Tiendas.num(p, "wins", 0) > 0) {
                    centro(g, "★ " + Tiendas.num(p, "wins", 0), c, y + 38, ORO, 0.62F, w);
                }
            } else {
                D.rr(g, c - 13, y, c + 13, y + 26, 7, 0x30FFFFFF);
                centro(g, "+", c, y + 9, 0x90FFFFFF, 1F, w);
            }
        }
        y += 48;
        if (host) {
            boton(g, cx - 132, y, cx - 50, y + 17, Component.translatable("celular.boom.add_bot").getString(), 0xFF3E7BE8, mx, my, () -> Draft.send(DraftNet.Pide.ADD_BOT));
            boton(g, cx - 45, y, cx + 45, y + 17, Component.translatable("celular.doodle." + (n >= 2 ? "start" : "need_two")).getString(), n >= 2 ? ROSA : 0xFF6A5A76, mx, my,
                    n >= 2 ? () -> Draft.send(DraftNet.Pide.START) : null);
            boton(g, cx + 50, y, cx + 132, y + 17, Component.translatable("celular.boom.remove_bot").getString(), 0xFF6A5A76, mx, my, () -> Draft.send(DraftNet.Pide.KICK_BOT));
        } else {
            centro(g, Component.translatable("celular.doodle.wait_host").getString(), cx, y + 5, 0xFFE9CFE0, 0.85F, 220);
        }
        centro(g, tr("rules"), cx, y + 24, 0xFFE9CFE0, 0.66F, x1 - x0 - 40);
        boton(g, x0 + 7, y1 - 21, x0 + 62, y1 - 7, Component.translatable("celular.doodle.leave").getString(), 0xFF6A5A76, mx, my, this::salir);
    }

    private void cambiar(JsonObject m, int paso) {
        JsonArray t = Draft.lista == null ? new JsonArray() : Tiendas.arr(Draft.lista, "themes");
        for (int i = 0; i < t.size(); i++) {
            if (Tiendas.str(t.get(i).getAsJsonObject(), "id").equals(Tiendas.str(m, "theme"))) {
                Draft.send(DraftNet.Pide.THEME, 0, Tiendas.str(t.get(Math.floorMod(i + paso, t.size())).getAsJsonObject(), "id"));
                return;
            }
        }
    }

    private void salir() {
        Draft.send(DraftNet.Pide.LEAVE);
        Draft.sala = null;
        onClose();
    }

    // ------------------------------------------------------------------ la pregunta de la partida

    /** Antes de la primera carta: la pregunta en grande, en el centro del escenario; al final sube a su lugar de arriba. */
    private void laPregunta(G g, JsonObject m) {
        long d = System.currentTimeMillis() - preguntaAt, queda = Tiendas.lng(m, "left") - (System.currentTimeMillis() - Draft.receivedAt);
        float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F - 6, k = Math.min(1, d / 420F), e = 1 - (1 - k) * (1 - k) * (1 - k);
        float sale = Math.max(0, Math.min(1, 1 - (queda - 60) / 340F));
        sale = sale * sale * (3 - 2 * sale);
        D.rr(g, x0, y0, x1, y1, 13, D.alpha(0xFF1C0A30, 0.62F * e * (1 - sale)));
        // tres cartas de la temática en abanico, asomadas por detrás del letrero
        String q = Draft.pregunta();
        float w = Math.min(x1 - x0 - 60, 300), h = 62, sc = (0.6F + 0.4F * e) * (1 - 0.62F * sale), y = cy + (y0 + 11 - cy) * sale;
        g.push();
        g.translate(cx, y, 0);
        g.scale(sc, sc, 1);
        JsonArray ts = Draft.lista == null ? new JsonArray() : Tiendas.arr(Draft.lista, "themes");
        for (JsonElement t : ts) {
            JsonObject o = t.getAsJsonObject();
            if (sale < 0.05F && Tiendas.str(o, "id").equals(Tiendas.str(m, "theme"))) {
                JsonArray c = Tiendas.arr(o, "cards");
                for (int i = 0; i < Math.min(3, c.size()); i++) {
                    float sube = D.easeOut(Math.max(0, Math.min(1, (d - 250 - i * 90) / 380F)));
                    g.push();
                    g.translate((i - 1) * 50, -h / 2 + 18 - 36 * sube + Math.abs(i - 1) * 5, 0);
                    g.rotate((float) Math.toRadians((i - 1) * 12));
                    Draft.carta(g, Tiendas.str(m, "theme"), c.get(i).getAsJsonObject(), -19, -26, 38, 0xFFFFFFFF);
                    g.pop();
                }
            }
        }
        D.shadow(g, -w / 2, -h / 2 + 2, w / 2, h / 2 + 3, 14, 5, D.alpha(0xFF000000, 0.4F * (1 - sale)));
        D.rr(g, -w / 2 - 2, -h / 2 - 2, w / 2 + 2, h / 2 + 2, 16, ORO);
        D.rr(g, -w / 2, -h / 2, w / 2, h / 2, 14, 0xFF4A1B62);
        centro(g, tr("question"), 0, -h / 2 + 8, 0xFFFFE6A6, 0.78F, w - 24);
        centro(g, neg(q), 0, -6.5F, 0xFFFFFFFF, 1.75F, w - 22);
        centro(g, tr("question_sub"), 0, h / 2 - 15, 0xFFE9CFE0, 0.68F, w - 24);
        g.pop();
    }

    /** Durante la subasta, la pregunta se queda arriba en su letrero. */
    private void letrero(G g, float cx, float w) {
        String q = Draft.pregunta();
        if (q.isEmpty()) {
            return;
        }
        float t = Math.min(w, font().width(neg(q)) * 0.98F + 18);
        D.rr(g, cx - t / 2 - 1.2F, y0 + 2.8F, cx + t / 2 + 1.2F, y0 + 19.2F, 8.2F, ORO);
        D.rr(g, cx - t / 2, y0 + 4, cx + t / 2, y0 + 18, 7, 0xFF4A1B62);
        centro(g, neg(q), cx, y0 + 7.4F, 0xFFFFFFFF, 0.98F, t - 12);
    }

    // ------------------------------------------------------------------ la subasta

    private void subasta(G g, JsonObject m, int f, int mx, int my) {
        long now = System.currentTimeMillis();
        JsonArray ps = Tiendas.arr(m, "players");
        int yo = 0, n = ps.size();
        for (int i = 0; i < n; i++) {
            yo = Tiendas.bool(ps.get(i).getAsJsonObject(), "me", false) ? i : yo;
        }
        float left = Math.max(0, Tiendas.lng(m, "left") - (now - Draft.receivedAt)) / (float) Math.max(1, Tiendas.lng(m, "total"));
        int abajo = 48, of = Tiendas.num(m, "bid", 0);
        // los demás: a la izquierda y a la derecha
        int otros = n - 1, izq = (otros + 1) / 2, alto = Math.min(46, (y1 - y0 - abajo - 14) / Math.max(1, izq)), aw = Math.min(112, (x1 - x0) / 4 + 4);
        for (int k = 1; k < n; k++) {
            JsonObject p = ps.get((yo + k) % n).getAsJsonObject();
            boolean der = k > izq;
            int fila = der ? k - izq - 1 : k - 1, filas = der ? otros - izq : izq;
            float a = der ? x1 - aw - 6 : x0 + 6, b = y0 + (der ? 20 : 10) + ((y1 - y0 - abajo - 14) - filas * alto) / 3F * (der ? 0.6F : 1) + fila * alto;
            panel(g, m, p, a, b, aw, alto - 4, left, now, der);
        }
        JsonObject mio = ps.get(yo).getAsJsonObject();
        miBarra(g, m, mio, f, of, left, now, abajo, mx, my);
        // la carta en el escenario
        float cx = (x0 + x1) / 2F, cw = Math.min(74, (y1 - y0 - abajo) * 0.47F), ch = Draft.alto(cw), cy = y0 + 23 + ch / 2;
        if (m.has("card")) {
            JsonObject c = Tiendas.obj(m, "card");
            float e = Math.min(1, (now - cartaAt) / 420F), en = D.easeOut(e);
            float gx = cx, gy = cy - (1 - en) * 70 + (float) Math.sin(now / 700.0) * 0.8F, sc = 1, giro = (1 - en) * 14 ;
            String gana = "";
            for (JsonElement q : ps) {
                gana = Tiendas.bool(q.getAsJsonObject(), "lead", false) ? Tiendas.str(q.getAsJsonObject(), "name") : gana;
            }
            boolean vendida = f == GOLPE && !gana.isEmpty();
            if (f == GOLPE && now - golpeAt > (vendida ? 1500 : 1000)) {
                // vuela al equipo de quien la compró (o se cae del escenario)
                float q = Math.min(1, (now - golpeAt - (vendida ? 1500 : 1000)) / 500F);
                q = q * q * (3 - 2 * q);
                float[] l = vendida ? lugares.get(gana) : null;
                if (l != null) {
                    gx += (l[0] - gx) * q;
                    gy += (l[1] - gy) * q;
                    sc = 1 - 0.78F * q;
                } else {
                    gy += q * 120;
                    giro += q * 40;
                    sc = 1 - 0.5F * q;
                }
            }
            if (!(vendida && now - golpeAt > 2000)) {
                g.push();
                g.translate(gx, gy, 0);
                g.rotate((float) Math.toRadians(giro));
                g.scale(sc, sc, 1);
                Draft.carta(g, Tiendas.str(m, "theme"), c, -cw / 2, -ch / 2, cw, 0xFFFFFFFF);
                g.pop();
            }
            // el precio de ahora
            if (of > 0 && f == OFERTAS) {
                float q = 1 + 0.35F * Math.max(0, 1 - (now - ofertaAt) / 220F);
                g.push();
                g.translate(cx + cw / 2 + 4, cy - ch / 2 + 8, 0);
                g.rotate(0.14F);
                g.scale(q, q, 1);
                D.circle(g, 0, 0, 13.5F, 0xFF8A5A10);
                D.circle(g, 0, -0.8F, 12.8F, ORO);
                D.circle(g, 0, -0.8F, 10.6F, 0xFFFFDD85);
                centro(g, neg("$" + of), 0, -5.4F, 0xFF6B3A08, 1.25F, 20);
                g.pop();
            }
            String abajoT = f == GOLPE ? "" : of == 0 ? tr("start_bid") : tr("leads", quien(ps, gana));
            if (!abajoT.isEmpty()) {
                float w = Math.min(150, font().width(abajoT) * 0.74F + 14);
                D.rr(g, cx - w / 2, cy + ch / 2 + 5, cx + w / 2, cy + ch / 2 + 16, 5.5F, PANEL);
                centro(g, abajoT, cx, cy + ch / 2 + 7.8F, of == 0 ? 0xFFFFFFFF : ORO, 0.74F, w - 8);
            }
            if (f == GOLPE) {
                sello(g, vendida ? tr("sold") : tr("nobody"), vendida ? tr("sold_to", quien(ps, gana), of) : "", cx, cy, vendida ? ROSA : 0xFF6A5A76, now);
            }
        }
        letrero(g, cx, x1 - x0 - 2 * aw - 26);
        // cuántas van
        String num = tr("card_n", Tiendas.num(m, "number", 1));
        float nw = font().width(num) * 0.6F + 12;
        float nx = cx - cw / 2 - nw / 2 - 6, ny = y0 + 24;
        D.rr(g, nx - nw / 2, ny, nx + nw / 2, ny + 9, 4.5F, PANEL);
        centro(g, num, nx, ny + 2.2F, 0xFFFFE6A6, 0.6F, 90);
    }

    private static String quien(JsonArray ps, String nombre) {
        for (JsonElement e : ps) {
            if (Tiendas.str(e.getAsJsonObject(), "name").equals(nombre)) {
                return Tiendas.bool(e.getAsJsonObject(), "me", false) ? tr("you") : Caras.nombre(e.getAsJsonObject());
            }
        }
        return nombre;
    }

    private void sello(G g, String t, String sub, float cx, float cy, int col, long now) {
        float d = now - golpeAt, k = Math.min(1, d / 170F), a = Math.min(1, Math.max(0, (vuela(d) - d) / 200F));
        if (a <= 0.02F) {
            return;
        }
        float sc = 2.4F - 1.4F * k, w = font().width(neg(t)) * 1.5F + 20;
        g.push();
        g.translate(cx, cy, 0);
        g.rotate(-0.16F);
        g.scale(sc, sc, 1);
        D.rr(g, -w / 2 - 2, -14, w / 2 + 2, 14, 7, D.alpha(0xFFFFFFFF, a * k));
        D.rr(g, -w / 2, -12, w / 2, 12, 6, D.alpha(col, a * k));
        centro(g, neg(t), 0, -5.6F, D.alpha(0xFFFFFFFF, Math.max(0.03F, a * k)), 1.5F, w - 10);
        g.pop();
        if (!sub.isEmpty() && k >= 1) {
            float q = font().width(sub) * 0.8F + 16;
            D.rr(g, cx - q / 2, cy + 22, cx + q / 2, cy + 34, 6, D.alpha(PANEL, a));
            centro(g, sub, cx, cy + 25, D.alpha(ORO, a), 0.8F, q - 8);
        }
    }

    private static float vuela(float d) {
        return 1550;
    }

    /** Un lugar del equipo: la carta que compró o el hueco. */
    private void equipo(G g, JsonObject m, JsonObject p, float a, float y, float w, float paso, boolean precio) {
        JsonArray cs = Tiendas.arr(p, "cards");
        int n = Tiendas.num(m, "slots", 5);
        float h = Draft.alto(w);
        boolean gano = Draft.fase() == GOLPE && Tiendas.bool(p, "lead", false) && System.currentTimeMillis() - golpeAt < 1950;
        int hay = cs.size() - (gano ? 1 : 0);
        for (int i = 0; i < n; i++) {
            float x = a + i * paso;
            if (i < hay) {
                JsonObject c = cs.get(i).getAsJsonObject();
                Draft.carta(g, Tiendas.str(m, "theme"), c, x, y, w, 0xFFFFFFFF);
                if (precio) {
                    centro(g, neg("$" + Tiendas.num(c, "paid", 0)), x + w / 2, y + h + 1.5F, ORO, 0.55F, w + 2);
                }
            } else {
                D.rr(g, x, y, x + w, y + h, w * 0.14F, 0x38FFFFFF);
                if (i == hay) {
                    lugares.put(Tiendas.str(p, "name"), new float[]{x + w / 2, y + h / 2});
                }
            }
        }
    }

    private void panel(G g, JsonObject m, JsonObject p, float a, float b, float w, float h, float left, long now, boolean der) {
        boolean turno = Tiendas.bool(p, "turn", false), va = Tiendas.bool(p, "lead", false), paso = Tiendas.bool(p, "passed", false);
        if (turno || va) {
            D.rr(g, a - 1.6F, b - 1.6F, a + w + 1.6F, b + h + 1.6F, 10, turno ? ORO : 0xFF4CC586);
        }
        D.rr(g, a, b, a + w, b + h, 8.6F, turno ? 0xF04A2262 : PANEL);
        int cara = Math.round(Math.min(17, h * 0.42F));
        Caras.cara(g, p, Math.round(a + 5), Math.round(b + 4), cara, turno ? ORO : 0xFFFFFFFF);
        D.fit(g, font(), neg(Caras.nombre(p)), a + cara + 10, b + 4, 0.72F, 0.45F, (int) (w - cara - 38), paso ? 0xFFA998B4 : 0xFFFFFFFF, false, false);
        String est = turno ? tr("thinking") : va ? tr("winning") : paso && Tiendas.arr(p, "cards").size() < 5 ? tr("passed") : "";
        D.fit(g, font(), est, a + cara + 10, b + 12, 0.55F, 0.4F, (int) (w - cara - 38), turno ? ORO : va ? 0xFF7FE0AC : 0xFFA998B4, false, false);
        String d = neg("$" + Tiendas.num(p, "money", 0));
        float dw = font().width(d) * 0.95F;
        D.rr(g, a + w - dw - 9, b + 4, a + w - 4, b + 15, 5.5F, 0xFF2F9E62);
        D.fit(g, font(), d, a + w - dw / 2 - 6.5F, b + 6, 0.95F, 0.6F, 30, 0xFFFFFFFF, false, true);
        float cw = Math.min((w - 10 - 8) / 5F, (h - cara - 9) / 1.38F);
        equipo(g, m, p, a + 5, b + cara + 7, cw, (w - 10 - cw) / 4F, false);
        if (turno) {
            D.rr(g, a + 6, b + h - 2, a + 6 + (w - 12) * left, b + h - 0.6F, 0.7F, left < 0.3F ? 0xFFFF6B5E : ORO);
        }
        globo(g, Tiendas.str(p, "name"), der ? a - 5 : a + w + 5, b + 9, der ? -1 : 1, now);
    }

    /** El globito de lo que dijo alguien; {@code lado}: 1 = sale hacia la derecha de x, -1 = hacia la izquierda. */
    private void globo(G g, String quien, float x, float y, int lado, long now) {
        Globo q = globos.get(quien);
        if (q == null || now - q.at > 1700) {
            return;
        }
        float k = D.easeOut((now - q.at) / 160F), a = Math.min(1, (1700 - (now - q.at)) / 220F), sc = 0.4F + 0.6F * k, w = font().width(neg(q.t)) * 1.05F + 12;
        g.push();
        g.translate(x + lado * w / 2, y, 0);
        g.scale(sc, sc, 1);
        D.rr(g, -w / 2 - 1, -8, w / 2 + 1, 8, 8, D.alpha(0xFFFFFFFF, a));
        D.rr(g, -w / 2, -7, w / 2, 7, 7, D.alpha(q.color, a));
        centro(g, neg(q.t), 0, -3.7F, D.alpha(0xFFFFFFFF, Math.max(0.03F, a)), 1.05F, w - 8);
        g.pop();
    }

    /** Abajo: mi dinero, mi equipo y cuánto doy. */
    private void miBarra(G g, JsonObject m, JsonObject p, int f, int of, float left, long now, int abajo, int mx, int my) {
        boolean turno = Tiendas.bool(p, "turn", false);
        float a = x0 + 5, b = y1 - abajo, c = x1 - 5, d = y1 - 5;
        if (turno) {
            D.rr(g, a - 1.5F, b - 1.5F, c + 1.5F, d + 1.5F, 11.5F, D.alpha(ORO, 0.75F + 0.25F * (float) Math.sin(now / 170.0)));
        }
        D.rr(g, a, b, c, d, 10, 0xF0241038);
        Caras.cara(g, p, Math.round(a + 6), Math.round(b + 5), 16, turno ? ORO : 0xFFFFFFFF);
        centro(g, neg("$" + Tiendas.num(p, "money", 0)), a + 14, b + 26, 0xFF7FE0AC, 1.15F, 30);
        float cw = 22;
        equipo(g, m, p, a + 34, b + 3, cw, cw + 3, true);
        float bx = a + 34 + 5 * (cw + 3) + 8, max = Tiendas.num(p, "max", 0);
        int tope = (int) max;
        if (turno && f == OFERTAS) {
            doy = Math.max(of + 1, Math.min(tope, doy));
            float cy = (b + d) / 2;
            D.rr(g, bx, b + 3, bx + (c - bx - 6) * left, b + 4.6F, 0.8F, left < 0.3F ? 0xFFFF6B5E : ORO);
            float ancho = c - bx - 6, bw = Math.min(62, ancho * 0.30F);
            // menos, cuánto, más
            redondo(g, bx + 9, cy + 1, "−", doy > of + 1, mx, my, () -> doy--);
            centro(g, neg("$" + doy), bx + 32, cy - 5.6F, 0xFFFFFFFF, 1.6F, 30);
            redondo(g, bx + 55, cy + 1, "+", doy < tope, mx, my, () -> doy++);
            boton(g, bx + 70, cy - 8, bx + 70 + bw + 14, cy + 10, tr("bid", doy), 0xFF2F9E62, mx, my, () -> Draft.send(DraftNet.Pide.BID, doy, ""));
            boton(g, bx + 88 + bw, cy - 8, c - 6, cy + 10, tr("pass"), 0xFF7A6A86, mx, my, () -> Draft.send(DraftNet.Pide.PASS));
        } else {
            String t = Tiendas.arr(p, "cards").size() >= 5 && f == OFERTAS ? tr("team_full") : f == GOLPE ? "" : Tiendas.bool(p, "lead", false) ? tr("you_lead")
                    : Tiendas.bool(p, "passed", false) ? tr("you_passed") : tr("wait_turn");
            float w = c - bx - 66;
            centro(g, t, bx + w / 2, (b + d) / 2 - 3, Tiendas.bool(p, "lead", false) ? 0xFF7FE0AC : 0xFFE9CFE0, 0.85F, w);
            boton(g, c - 60, b + 14, c - 6, b + 29, Component.translatable("celular.game.leave").getString(), 0xFF7A3A58, mx, my, () -> irse = true);
        }
        globo(g, Tiendas.str(p, "name"), a + 6, b - 8, 1, now);
    }

    private void redondo(G g, float cx, float cy, String t, boolean on, int mx, int my, Runnable run) {
        boolean h = on && in(mx, my, cx - 9, cy - 9, cx + 9, cy + 9);
        D.circle(g, cx, cy, 8.5F, !on ? 0x30FFFFFF : h ? 0xFFFFFFFF : 0xFFFFE6A6);
        centro(g, neg(t), cx, cy - 5F, on ? 0xFF4A1B4A : 0x60FFFFFF, 1.4F, 14);
        if (on) {
            hits.add(new Hit(Math.round(cx - 9), Math.round(cy - 9), Math.round(cx + 9), Math.round(cy + 9), run));
        }
    }

    // ------------------------------------------------------------------ el final

    private void finales(G g, JsonObject m, int mx, int my) {
        long now = System.currentTimeMillis();
        D.rr(g, x0, y0, x1, y1, 13, 0xB41C0A30);
        List<JsonObject> l = new ArrayList<>();
        Tiendas.arr(m, "players").forEach(e -> l.add(e.getAsJsonObject()));
        int van = (int) Math.min(6, (now - finAt) / 800);
        if (van > reveladas) {
            reveladas = van;
            ClientHooks.play(com.celular.CelularReg.TAP.get(), 0.9F + 0.12F * van, 0.8F);
            if (van == 6) {
                confeti.lanzar(width / 2.0, height * 0.4, 100);
                ClientHooks.play(com.celular.CelularReg.UNLOCK.get(), 1.3F, 0.8F);
            }
        }
        boolean ya = van >= 6;
        String gana = Tiendas.str(m, "winner");
        if (ya) {
            // si empatan, arriba quien ganó (al que le quedó más dinero)
            l.sort((a, b) -> suma(b, 9) != suma(a, 9) ? suma(b, 9) - suma(a, 9) : Boolean.compare(Tiendas.str(b, "name").equals(gana), Tiendas.str(a, "name").equals(gana)));
        }
        float cx = (x0 + x1) / 2F;
        centro(g, neg(ya ? tr("winner", quien(Tiendas.arr(m, "players"), gana)) : tr("reveal")), cx, y0 + 5, ya ? ORO : 0xFFFFFFFF, 1.2F, x1 - x0 - 60);
        centro(g, Draft.pregunta(), cx, y0 + 17, 0xFFFFE6A6, 0.82F, x1 - x0 - 70);
        int n = l.size(), alto = Math.min(33, (y1 - y0 - 50) / n);
        float w = Math.min(x1 - x0 - 16, 330), a = cx - w / 2, y = y0 + 27 + (y1 - y0 - 50 - n * alto) / 2F;
        int mejor = l.stream().mapToInt(p -> suma(p, 9)).max().orElse(1);
        for (JsonObject p : l) {
            boolean es = ya && Tiendas.str(p, "name").equals(gana);
            D.rr(g, a, y, a + w, y + alto - 2.5F, 8, es ? 0xF0A0306A : 0xD0341850);
            int cara = Math.min(18, alto - 9);
            Caras.cara(g, p, Math.round(a + 6), Math.round(y + (alto - 2.5F - cara) / 2), cara, es ? ORO : 0xFFFFFFFF);
            D.fit(g, font(), neg(Caras.nombre(p)), a + cara + 12, y + alto / 2F - 7.4F, 0.78F, 0.45F, 62, 0xFFFFFFFF, false, false);
            D.fit(g, font(), tr("left_money", Tiendas.num(p, "money", 0)), a + cara + 12, y + alto / 2F + 0.6F, 0.55F, 0.4F, 62, 0xFFD5B9CF, false, false);
            JsonArray cs = Tiendas.arr(p, "cards");
            float cw = Math.min(22, (alto - 6) / 1.38F), ax = a + cara + 80, paso = Math.min(cw + 14, (w - cara - 80 - 44) / 5F);
            for (int i = 0; i < cs.size(); i++) {
                JsonObject c = cs.get(i).getAsJsonObject();
                float bx = ax + i * paso, by = y + (alto - 2.5F - Draft.alto(cw)) / 2;
                Draft.carta(g, Tiendas.str(m, "theme"), c, bx, by, cw, 0xFFFFFFFF);
                if (i < van) {
                    int q = Tiendas.num(c, "p", 0);
                    float s = 1 + 0.6F * Math.max(0, 1 - (now - finAt - (i + 1) * 800) / 200F);
                    g.push();
                    g.translate(bx + cw + 1, by + Draft.alto(cw) - 5, 0);
                    g.scale(s, s, 1);
                    D.circle(g, 0, 0, 6.2F, 0xFFFFFFFF);
                    D.circle(g, 0, 0, 5.3F, q >= 9 ? 0xFFE0407A : q >= 7 ? 0xFFF08A2C : q >= 5 ? 0xFF3E7BE8 : 0xFF7A6A86);
                    centro(g, neg("" + q), 0, -2.9F, 0xFFFFFFFF, 0.76F, 9);
                    g.pop();
                }
            }
            centro(g, neg("" + suma(p, van)), a + w - 21, y + alto / 2F - 7.4F, es ? ORO : 0xFFFFFFFF, 1.7F, 34);
            y += alto;
        }
        if (ya) {
            boton(g, x0 + 8, y1 - 20, x0 + 66, y1 - 6, Component.translatable("celular.doodle.leave").getString(), 0xFF6A5A76, mx, my, this::salir);
            if (Tiendas.bool(m, "host", false)) {
                boton(g, cx - 44, y1 - 20, cx + 44, y1 - 5, Component.translatable("celular.doodle.again").getString(), ROSA, mx, my, () -> Draft.send(DraftNet.Pide.START));
                String t = Draft.nombre(m, "themeName");
                boton(g, x1 - 104, y1 - 20, x1 - 8, y1 - 6, t + " »", 0xFF8A5A10, mx, my, () -> cambiar(m, 1));
            } else {
                centro(g, Component.translatable("celular.doodle.wait_host").getString(), cx, y1 - 15, 0xFFE9CFE0, 0.75F, 150);
            }
        }
    }

    private static int suma(JsonObject p, int hasta) {
        int t = 0;
        JsonArray cs = Tiendas.arr(p, "cards");
        for (int i = 0; i < Math.min(hasta, cs.size()); i++) {
            t += Tiendas.num(cs.get(i).getAsJsonObject(), "p", 0);
        }
        return t;
    }

    private void preguntaIrse(G g, int mx, int my) {
        hits.clear();
        float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F;
        g.push();
        g.translate(0, 0, 400);
        D.rr(g, x0, y0, x1, y1, 13, 0x90000000);
        D.rr(g, cx - 88, cy - 34, cx + 88, cy + 34, 12, 0xFFFFF7EA);
        centro(g, neg(Component.translatable("celular.game.leave_ask").getString()), cx, cy - 24, 0xFF2A1A10, 1F, 160);
        centro(g, tr("leave_sub"), cx, cy - 9, 0xFF7A6A5C, 0.7F, 160);
        boton(g, cx - 78, cy + 8, cx - 4, cy + 24, Component.translatable("celular.game.stay").getString(), 0xFF2F9E62, mx, my, () -> irse = false);
        boton(g, cx + 4, cy + 8, cx + 78, cy + 24, Component.translatable("celular.game.leave").getString(), 0xFFE5484D, mx, my, this::salir);
        g.pop();
    }

    // ================================================================== entrada

    private boolean miTurno() {
        if (Draft.fase() == OFERTAS && !irse) {
            for (JsonElement e : Tiendas.arr(Draft.sala, "players")) {
                if (Tiendas.bool(e.getAsJsonObject(), "me", false)) {
                    return Tiendas.bool(e.getAsJsonObject(), "turn", false);
                }
            }
        }
        return false;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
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
    protected boolean onScroll(double x, double y, double d) {
        if (miTurno()) {
            doy += d > 0 ? 1 : -1;                 // al dibujar se queda entre lo mínimo y lo que puedo dar
        }
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 256) {
            if (irse) {
                irse = false;
            } else {
                onClose();
            }
            return true;
        }
        if (miTurno()) {
            if (key == 257 || key == 335) {
                Draft.send(DraftNet.Pide.BID, doy, "");
                return true;
            }
            if (key == 265 || key == 262) {
                doy++;
                return true;
            }
            if (key == 264 || key == 263) {
                doy--;
                return true;
            }
            if (key == 32) {
                Draft.send(DraftNet.Pide.PASS);
                return true;
            }
        }
        return superKey(key, scan, mods);
    }

    /** Para la prueba automática. */
    void testIrse() {
        irse = !irse;
    }

    void testDoy(int n) {
        doy = n;
    }
}
