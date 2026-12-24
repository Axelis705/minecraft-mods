package com.celular.client;

import com.celular.dibujo.Palabras;
import com.celular.dibujo.Trazo;
import com.celular.net.DoodleNet;
import com.celular.plat.Ids;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Doodle! con el celular de lado: a la izquierda los jugadores, al centro el lienzo y a la derecha lo que van diciendo. Quien dibuja
 * tiene colores, gruesos, bote de pintura, deshacer y borrar. También es la pantalla del dibujo libre.
 */
public class DoodleScreen extends BaseScreen {
    private static final int CREMA = DoodleApp.CREMA, TINTA = DoodleApp.TINTA, GRIS = 0xFF8A7B6C, CORAL = DoodleApp.CORAL;
    private static final int SALA = 0, ELIGE = 1, DIBUJA = 2, MUESTRA = 3, FIN = 4;

    private final boolean libre;
    private final long openedAt = System.currentTimeMillis();
    private int px, py, pw, ph, x0, y0, x1, y1;
    /** Lienzo en pantalla. */
    private int lx, ly, lw, lh;
    private EditBox caja;
    private final Confeti confeti = new Confeti();

    private int color, grueso = 1;
    private boolean bote;
    private boolean pintando;
    private int ultX, ultY;

    private String aviso = "";
    private long avisoAt;
    private int avisoColor;
    private int faseAntes = -1;
    private boolean adivinoAntes;
    private int segundoAntes = -1;

    private record Hit(int x0, int y0, int x1, int y1, Runnable run) {
    }

    private final List<Hit> hits = new ArrayList<>();

    public DoodleScreen(boolean libre) {
        super(Component.literal("Doodle!"));
        this.libre = libre;
    }

    @Override
    protected void init() {
        pw = Math.min(width - 12, Math.round((height - 12) * 2.05F));
        ph = Math.round(pw / 2.05F);
        px = width / 2 - pw / 2;
        py = height / 2 - ph / 2;
        x0 = px + 10;
        y0 = py + 6;
        x1 = px + pw - 10;
        y1 = py + ph - 6;
        int izq = libre ? 8 : Math.max(66, (x1 - x0) / 6), der = libre ? 8 : Math.max(86, (x1 - x0) / 5);
        int aw = x1 - x0 - izq - der - 12, ah = y1 - y0 - 24 - 30;
        lw = Math.min(aw, Math.round(ah * 1.6F));
        lh = Math.round(lw / 1.6F);
        lx = x0 + izq + 6 + (aw - lw) / 2;
        ly = y0 + 22;
        if (!libre) {
            String v = caja == null ? "" : caja.getValue();
            caja = new EditBox(Letra.get(), x1 - der + 5, y1 - 15, der - 24, 9, Component.translatable("celular.doodle.type"));
            caja.setMaxLength(40);
            caja.setBordered(false);
            caja.setValue(v);
            addWidget(caja);
            setFocused(caja);
            caja.setFocused(true);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        Mano.soltar();
        Doodle.mandar(true);
        super.removed();
    }

    // ------------------------------------------------------------------ ayudas

    private static Font font() {
        return Letra.get();
    }

    private static String tr(String k, Object... a) {
        return Component.translatable("celular.doodle." + k, a).getString();
    }

    private static String neg(String t) {
        return ChatFormatting.BOLD + t;
    }

    private boolean in(double x, double y, int a, int b, int c, int d) {
        return x >= a && x < c && y >= b && y < d;
    }

    private void centro(G g, String t, float cx, float y, int c, float sc, int w) {
        D.fit(g, font(), t, cx, y, sc, sc * 0.5F, w, c, false, true);
    }

    private void boton(G g, int a, int b, int c, int d, String t, int col, int mx, int my, Runnable run) {
        boolean h = in(mx, my, a, b, c, d);
        D.shadow(g, a + 1, b + 1.5F, c - 1, d + 1, (d - b) / 2F, 2, 0x30402010);
        D.rr(g, a, b, c, d, (d - b) / 2F, h ? D.mix(col, 0xFFFFFFFF, 0.16F) : col);
        centro(g, neg(t), (a + c) / 2F, (b + d) / 2F - 3, 0xFFFFFFFF, 0.88F, c - a - 8);
        hits.add(new Hit(a, b, c, d, run));
    }

    private void avisar(String t, int c) {
        aviso = t;
        avisoColor = c;
        avisoAt = System.currentTimeMillis();
    }

    private boolean mio() {
        return !libre && Doodle.sala != null && Tiendas.bool(Doodle.sala, "mine", false) && Doodle.fase() == DIBUJA;
    }

    /** ¿Puedo pintar ahora? */
    private boolean pinto() {
        return libre || mio();
    }

    private Lienzo lienzo() {
        return libre ? Doodle.LIBRE : Doodle.LIENZO;
    }

    private void trazo(Trazo t) {
        if (libre) {
            Doodle.LIBRE.aplicar(t);
        } else {
            Doodle.trazar(t);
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
            // el celular gira de parado a acostado y crece
            g.push();
            g.translate(width / 2F, height / 2F, 0);
            g.rotate((float) Math.toRadians(-90 * (1 - k)));
            float sc = 0.45F + 0.55F * k;
            g.scale(sc, sc, 1);
            D.rr(g, -pw / 2F, -ph / 2F, pw / 2F, ph / 2F, 18, aro);
            D.rr(g, -pw / 2F + 3, -ph / 2F + 3, pw / 2F - 3, ph / 2F - 3, 15, 0xFF0B0A09);
            D.rr(g, -pw / 2F + 6, -ph / 2F + 6, pw / 2F - 6, ph / 2F - 6, 12, CREMA);
            g.pop();
            return;
        }
        D.shadow(g, px, py + 4, px + pw, py + ph + 3, 18, 6, 0x70000000);
        D.rr(g, px, py, px + pw, py + ph, 18, aro);
        D.rr(g, px + 2.4F, py + 2.4F, px + pw - 2.4F, py + ph - 2.4F, 15.8F, 0xFF0B0A09);
        D.rr(g, px + 5, py + 5, px + pw - 5, py + ph - 5, 13, CREMA);
        JsonObject m = Doodle.sala;
        if (libre) {
            drawLibre(g, mx, my);
        } else if (m == null) {
            centro(g, tr("connecting"), width / 2F, height / 2F - 4, TINTA, 1F, 200);
        } else {
            sonidos(m);
            int f = Doodle.fase();
            if (f == SALA) {
                drawSala(g, m, mx, my);
            } else {
                drawJuego(g, m, f, mx, my);
            }
        }
        // cerrar (la sala sigue: se puede volver desde la app)
        boolean hx = in(mx, my, x1 - 13, y0 + 1, x1 + 1, y0 + 15);
        D.circle(g, x1 - 6, y0 + 8, 6.5F, hx ? 0xFFE9D8BF : 0xFFF5E6CE);
        D.icon(g, D.CLOSE, x1 - 10, y0 + 4, 8, TINTA);
        hits.add(new Hit(x1 - 13, y0 + 1, x1 + 1, y0 + 15, this::onClose));
        drawAviso(g);
        confeti.draw(g);
        Peligro.draw(g, width, height);
        if (!libre) {
            Doodle.mandar(false);
        }
    }

    /** Sonidos y fiesta cuando cambia algo: le atiné, se acabó el turno, últimos segundos. */
    private void sonidos(JsonObject m) {
        int f = Doodle.fase();
        boolean ya = Tiendas.bool(m, "guessed", false);
        if (ya && !adivinoAntes) {
            confeti.lanzar(lx + lw / 2.0, ly + lh * 0.6, 60);
            ClientHooks.play(com.celular.CelularReg.NOTIFY.get(), 1.6F, 0.6F);
        }
        adivinoAntes = ya;
        if (f != faseAntes) {
            if (f == FIN) {
                confeti.lanzar(width / 2.0, height * 0.55, 90);
                ClientHooks.play(com.celular.CelularReg.UNLOCK.get(), 1.3F, 0.7F);
            } else if (f == DIBUJA && faseAntes >= 0 || f == ELIGE) {
                ClientHooks.play(com.celular.CelularReg.TAP.get(), 1.4F, 0.6F);
            }
            if (f != DIBUJA) {
                pintando = false;
            } else if (caja != null) {
                caja.setValue("");              // lo que quedó a medio escribir era de la palabra anterior
            }
            faseAntes = f;
        }
        int seg = (int) (Doodle.falta() / 1000);
        if (f == DIBUJA && seg < 10 && seg != segundoAntes) {
            ClientHooks.play(com.celular.CelularReg.TAP.get(), 0.8F, 0.35F);
        }
        segundoAntes = seg;
    }

    private void drawAviso(G g) {
        long d = System.currentTimeMillis() - avisoAt;
        if (d > 1700 || aviso.isEmpty()) {
            return;
        }
        float a = Math.min(1, (1700 - d) / 300F), en = D.easeOut(d / 160F);
        float w = font().width(aviso) + 22, cx = libre ? width / 2F : lx + lw / 2F, y = ly + 6 - 8 * (1 - en);
        D.rr(g, cx - w / 2, y, cx + w / 2, y + 16, 8, D.alpha(avisoColor, a));
        if (a > 0.1F) {
            D.fit(g, font(), neg(aviso), cx, y + 4.6F, 1F, 0.6F, (int) w - 8, D.alpha(0xFFFFFFFF, a), false, true);
        }
    }

    // ------------------------------------------------------------------ sala de espera

    private void drawSala(G g, JsonObject m, int mx, int my) {
        int cx = (x0 + x1) / 2;
        DoodleApp.logo(g, cx, y0 + 8, 2.4F);
        centro(g, tr("room_of", Tiendas.str(m, "name")), cx, y0 + 32, GRIS, 0.85F, x1 - x0 - 40);
        JsonArray ps = Tiendas.arr(m, "players");
        int w = Math.min(44, (x1 - x0 - 16) / 8), x = cx - 4 * w, y = y0 + 48;
        for (int i = 0; i < 8; i++) {
            float c = x + i * w + w / 2F;
            if (i < ps.size()) {
                JsonObject p = ps.get(i).getAsJsonObject();
                D.shadow(g, c - 13, y + 1, c + 13, y + 27, 13, 2, 0x30402010);
                cara(g, p, Math.round(c) - 11, y + 2, 22);
                centro(g, Tiendas.str(p, "name"), c, y + 31, TINTA, 0.7F, w - 3);
                if (Tiendas.num(p, "wins", 0) > 0) {
                    centro(g, "★ " + Tiendas.num(p, "wins", 0), c, y + 40, 0xFFE09A1F, 0.65F, w);
                }
            } else {
                D.circle(g, c, y + 13, 11, 0xFFF5E6CE);
                centro(g, "+", c, y + 9.5F, 0xFFCDB899, 1F, w);
            }
        }
        y += 54;
        boolean listo = ps.size() >= 2;
        if (Tiendas.bool(m, "host", false)) {
            if (listo) {
                boton(g, cx - 52, y, cx + 52, y + 19, tr("start"), CORAL, mx, my, () -> Doodle.send(DoodleNet.Pide.START));
            } else {
                D.rr(g, cx - 52, y, cx + 52, y + 19, 9.5F, 0xFFE4D3BA);
                centro(g, tr("need_two"), cx, y + 6.4F, GRIS, 0.8F, 96);
            }
        } else {
            centro(g, tr("wait_host"), cx, y + 6, GRIS, 0.9F, 200);
        }
        centro(g, tr("rules"), cx, y + 28, GRIS, 0.68F, x1 - x0 - 90);
        boton(g, x0 + 2, y1 - 16, x0 + 58, y1 - 2, tr("leave"), 0xFFB3A494, mx, my, this::salir);
    }

    private void salir() {
        Doodle.send(DoodleNet.Pide.LEAVE);
        Doodle.sala = null;
        onClose();
    }

    private void cara(G g, JsonObject p, int x, int y, int size) {
        UUID id;
        try {
            id = UUID.fromString(Tiendas.str(p, "id"));
        } catch (Exception e) {
            id = new UUID(0, 0);
        }
        D.faceRound(g, id, x, y, size, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ la partida

    private void drawJuego(G g, JsonObject m, int f, int mx, int my) {
        boolean solo = Tiendas.bool(m, "solo", false), mio = Tiendas.bool(m, "mine", false);
        jugadores(g, m, solo);
        platica(g, m, f, mio, mx, my);
        // arriba: la ronda, la palabra (o sus rayitas) y el reloj
        int cx = lx + lw / 2, w = Doodle.palabra();
        long falta = Doodle.falta(), total = Math.max(1, Tiendas.lng(m, "total"));
        String arriba = "";
        int col = TINTA;
        if (f == DIBUJA) {
            boolean ya = Tiendas.bool(m, "guessed", false);
            arriba = mio || ya ? neg(Doodle.nombre(w)) : espaciar(Doodle.pista());
            col = ya ? DoodleApp.PASTO : mio ? CORAL : TINTA;
        } else if (f == MUESTRA) {
            arriba = neg(tr("was", Doodle.nombre(w)));
            col = CORAL;
        } else if (f == ELIGE) {
            arriba = mio ? neg(tr("pick")) : tr("picking", dibujante(m));
        }
        centro(g, arriba, cx, y0 + 6, col, 1.15F, lw - 62);
        small(g, tr("round", Tiendas.num(m, "round", 1), Tiendas.num(m, "rounds", 1)), lx, y0 + 8, GRIS, 0.62F);
        if (f == DIBUJA || f == ELIGE) {
            float k = falta / (float) total;
            int c = k < 0.2F ? CORAL : k < 0.5F ? 0xFFF2A32B : DoodleApp.PASTO;
            float rx = lx + lw - 9, ry = y0 + 10;
            D.arc(g, rx, ry, 8, 2, 1F, 0xFFF0DFC4);
            D.arc(g, rx, ry, 8, 2, Math.max(0.01F, k), c);
            centro(g, Integer.toString((int) Math.ceil(falta / 1000.0)), rx, ry - 2.4F, TINTA, 0.68F, 14);
        }
        // el lienzo
        D.shadow(g, lx, ly + 2, lx + lw, ly + lh + 2, 7, 3, 0x38402010);
        if (solo) {
            g.fill(lx, ly, lx + lw, ly + lh, 0xFFFFFFFF);
            robot(g, m, f, w, 1 - falta / (float) total);
        } else {
            Doodle.LIENZO.draw(g, lx, ly, lw, lh);
        }
        D.round(g, lx, ly, lx + lw, ly + lh, 6, CREMA);
        if (f == ELIGE) {
            elegir(g, m, mio, mx, my);
        } else if (f == FIN) {
            podio(g, m, solo, mx, my);
        } else if (mio && f == DIBUJA) {
            herramientas(g, mx, my);
        } else if (f == DIBUJA) {
            centro(g, solo ? tr("robot_paints") : tr("draws", dibujante(m)), cx, ly + lh + 8, GRIS, 0.8F, lw - 90);
            if (solo) {
                boton(g, lx + lw - 46, ly + lh + 4, lx + lw, ly + lh + 17, tr("give_up"), 0xFFB3A494, mx, my, () -> Doodle.send(DoodleNet.Pide.SKIP));
            }
        } else if (f == MUESTRA && !solo && !Doodle.LIENZO.vacio()) {
            boton(g, cx - 48, ly + lh + 5, cx + 48, ly + lh + 20, tr("save"), DoodleApp.PASTO, mx, my, () -> guardar(Doodle.LIENZO, Doodle.nombre(w)));
        }
        if (pinto()) {
            cursor(g, mx, my);
        }
    }

    private void small(G g, String t, float x, float y, int c, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, c, false);
        g.pop();
    }

    private static String espaciar(String p) {
        StringBuilder b = new StringBuilder();
        for (char c : p.toCharArray()) {
            b.append(c == ' ' ? "  " : c).append(' ');
        }
        return b.toString().trim();
    }

    private String dibujante(JsonObject m) {
        for (JsonElement e : Tiendas.arr(m, "players")) {
            if (Tiendas.bool(e.getAsJsonObject(), "draws", false)) {
                return Tiendas.str(e.getAsJsonObject(), "name");
            }
        }
        return "";
    }

    /** El robot pinta la textura del objeto cuadrito por cuadrito, en desorden. */
    private void robot(G g, JsonObject m, int f, int palabra, float k) {
        String t = palabra < 0 ? null : Palabras.textura(palabra);
        if (t == null) {
            return;
        }
        BufferedImage bi = Nitido.fuente(Ids.rl("minecraft", "textures/" + t + ".png"));
        int n = bi.getWidth(), total = n * n;
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            orden.add(i);
        }
        java.util.Collections.shuffle(orden, new java.util.Random(Tiendas.num(m, "seed", 0)));
        boolean todo = f != DIBUJA || Tiendas.bool(m, "guessed", false);
        int van = todo ? total : Math.min(total, Math.round(total * Math.min(1, 0.04F + 0.96F * (float) Math.pow(k / 0.92F, 1.25))));
        float c = lh * 0.86F / n, ax = lx + lw / 2F - c * n / 2, ay = ly + lh * 0.07F;
        for (int i = 0; i < van; i++) {
            int q = orden.get(i), x = q % n, y = q / n, col = y < bi.getHeight() ? bi.getRGB(x, y) : 0;
            boolean fresco = !todo && i >= van - 3;
            if (col >>> 24 < 40) {
                if (!fresco) {
                    continue;
                }
                col = 0xFFF1EDE6;
            }
            int a = Math.round(ax + x * c), b = Math.round(ay + y * c), a2 = Math.round(ax + (x + 1) * c), b2 = Math.round(ay + (y + 1) * c);
            g.fill(a, b, a2, b2, fresco ? D.mix(col | 0xFF000000, 0xFFFFFFFF, 0.45F) : col | 0xFF000000);
        }
    }

    private void jugadores(G g, JsonObject m, boolean solo) {
        int w = lx - x0 - 8, y = y0 + 4;
        if (w < 40) {
            return;
        }
        List<JsonObject> l = new ArrayList<>();
        for (JsonElement e : Tiendas.arr(m, "players")) {
            l.add(e.getAsJsonObject());
        }
        l.sort((a, b) -> Tiendas.num(b, "score", 0) - Tiendas.num(a, "score", 0));
        int alto = Math.min(24, (y1 - y0 - 22) / Math.max(1, l.size()));
        for (JsonObject p : l) {
            boolean ok = Tiendas.bool(p, "ok", false), dib = Tiendas.bool(p, "draws", false), yo = Tiendas.bool(p, "me", false);
            D.rr(g, x0, y, x0 + w, y + alto - 3, 7, ok ? 0xFFD5F2DF : yo ? 0xFFFFFFFF : 0xFFFBEBD3);
            int c = alto - 9;
            cara(g, p, x0 + 4, y + 3, c);
            int tx = x0 + c + 9, gan = Tiendas.num(p, "last", 0);
            int tw = w - c - 11 - (gan > 0 ? Math.round(font().width(neg("+" + gan)) * 0.72F) + 7 : dib || ok ? 9 : 0);
            D.fit(g, font(), yo ? neg(Tiendas.str(p, "name")) : Tiendas.str(p, "name"), tx, y + alto / 2F - 8.2F, 0.66F, 0.42F, tw, TINTA, false, false);
            String pts = tr("points", Tiendas.num(p, "score", 0));
            int ult = Tiendas.num(p, "last", 0);
            D.fit(g, font(), pts, tx, y + alto / 2F - 0.8F, 0.56F, 0.4F, tw, GRIS, false, false);
            if (ult > 0) {
                String q = neg("+" + ult);             // lo que ganó en este turno, a la derecha
                float qw = font().width(q) * 0.72F;
                D.rr(g, x0 + w - qw - 8, y + (alto - 3) / 2F - 5, x0 + w - 3, y + (alto - 3) / 2F + 5, 5, DoodleApp.PASTO);
                small(g, q, x0 + w - qw - 5.5F, y + (alto - 3) / 2F - 2.6F, 0xFFFFFFFF, 0.72F);
            } else if (dib || ok) {
                D.icon(g, dib ? D.PALETTE : D.CHECK, x0 + w - 11, y + (alto - 3) / 2 - 4, 8, dib ? CORAL : DoodleApp.PASTO);
            }
            y += alto;
        }
        boton(g, x0, y1 - 14, x0 + Math.min(w, 52), y1 - 2, tr("leave"), 0xFFB3A494, 0, 0, this::salir);
    }

    /** Lo que van diciendo y la caja para adivinar. */
    private void platica(G g, JsonObject m, int f, boolean mio, int mx, int my) {
        int a = lx + lw + 8, w = x1 - a, base = y1 - 22;
        if (w < 50) {
            return;
        }
        D.rr(g, a, y0 + 19, x1, base, 8, 0xFFFFFFFF);
        JsonArray c = Tiendas.arr(m, "chat");
        g.scissor(a, y0 + 20, x1, base - 1);
        float y = base - 4;
        for (int i = c.size() - 1; i >= 0 && y > y0 + 16; i--) {
            String[] p = c.get(i).getAsString().split("\\|", 3);
            int col = TINTA;
            String t;
            switch (p[0]) {
                case "ok" -> {
                    t = tr("log.ok", p[1], p.length > 2 ? p[2] : "");
                    col = 0xFF2A9460;
                }
                case "msg" -> t = ChatFormatting.BOLD + p[1] + ": " + ChatFormatting.RESET + (p.length > 2 ? p[2] : "");
                case "draws" -> {
                    t = tr("draws", p[1]);
                    col = CORAL;
                }
                case "robot" -> {
                    t = tr("log.robot");
                    col = CORAL;
                }
                default -> {
                    t = tr("log." + p[0], p.length > 1 ? p[1] : "");
                    col = GRIS;
                }
            }
            List<FormattedCharSequence> l = font().split(Component.literal(t), (int) ((w - 8) / 0.62F));
            y -= l.size() * 7 + 2;
            for (int q = 0; q < l.size(); q++) {
                g.push();
                g.translate(a + 4, y + q * 7, 0);
                g.scale(0.62F, 0.62F, 1);
                g.drawString(font(), l.get(q), 0, 0, col, false);
                g.pop();
            }
        }
        g.noScissor();
        // la caja
        boolean puedo = !(f == DIBUJA && (mio || Tiendas.bool(m, "guessed", false)));
        D.rr(g, a, y1 - 19, x1, y1 - 2, 8.5F, puedo ? 0xFFFFFFFF : 0xFFF5E6CE);
        if (!puedo) {
            centro(g, mio ? tr("you_draw") : tr("you_got_it"), a + w / 2F, y1 - 13, mio ? CORAL : DoodleApp.PASTO, 0.72F, w - 8);
            return;
        }
        Font fo = font();
        String v = caja.getValue();
        int cw = w - 26, bx = a + 7, by = y1 - 14;
        String ver = v;
        while (fo.width(ver) > cw) {
            ver = ver.substring(1);
        }
        if (v.isEmpty()) {
            D.fit(g, fo, tr("type"), bx, by, 0.8F, 0.45F, cw, 0xFFB9AB9B, false, false);
        } else {
            g.drawString(fo, ver, bx, by, TINTA, false);
        }
        if (caja.isFocused() && System.currentTimeMillis() / 530 % 2 == 0) {
            float q = bx + fo.width(ver);
            D.rr(g, q, by - 1.5F, q + 0.9F, by + 8.5F, 0.4F, CORAL);
        }
        boolean h = in(mx, my, x1 - 17, y1 - 19, x1, y1 - 2);
        D.circle(g, x1 - 9, y1 - 10.5F, 6.5F, h ? D.mix(CORAL, 0xFFFFFFFF, 0.2F) : CORAL);
        D.icon(g, D.SEND, x1 - 13, y1 - 15, 8, 0xFFFFFFFF);
        hits.add(new Hit(x1 - 17, y1 - 19, x1, y1 - 2, this::decir));
    }

    private void decir() {
        String t = caja.getValue().trim();
        caja.setValue("");
        if (t.isEmpty() || Doodle.sala == null) {
            return;
        }
        int r = Doodle.adivinar(t);
        if (r == 2) {
            avisar(tr("correct"), 0xFF2A9460);
        } else if (r == 1) {
            avisar(tr("almost"), 0xFFE09A1F);
            ClientHooks.play(com.celular.CelularReg.TAP.get(), 0.7F, 0.6F);
        }
    }

    private void elegir(G g, JsonObject m, boolean mio, int mx, int my) {
        int cx = lx + lw / 2, cy = ly + lh / 2;
        if (!mio) {
            D.icon(g, D.PALETTE, cx - 14, cy - 26, 28, 0xFFEAD9C0);
            centro(g, tr("get_ready"), cx, cy + 8, GRIS, 1F, lw - 20);
            return;
        }
        JsonArray o = Tiendas.arr(m, "options");
        int[] c = {CORAL, DoodleApp.CIELO, DoodleApp.PASTO};
        for (int i = 0; i < o.size(); i++) {
            int y = cy - 34 + i * 24, q = i;
            boton(g, cx - 62, y, cx + 62, y + 19, Doodle.nombre(o.get(i).getAsInt()), c[i % 3], mx, my, () -> Doodle.send(DoodleNet.Pide.CHOOSE, q, ""));
        }
    }

    private void podio(G g, JsonObject m, boolean solo, int mx, int my) {
        int cx = lx + lw / 2;
        List<JsonObject> l = new ArrayList<>();
        for (JsonElement e : Tiendas.arr(m, "players")) {
            l.add(e.getAsJsonObject());
        }
        l.sort((a, b) -> Tiendas.num(b, "score", 0) - Tiendas.num(a, "score", 0));
        g.fill(lx + 1, ly + 1, lx + lw - 1, ly + lh - 1, 0xFFFFFAF1);
        D.round(g, lx, ly, lx + lw, ly + lh, 6, CREMA);
        if (solo) {
            int pts = l.isEmpty() ? 0 : Tiendas.num(l.get(0), "score", 0);
            centro(g, neg(tr("points", pts)), cx, ly + lh * 0.3F, CORAL, 2F, lw - 20);
            centro(g, tr(pts >= 900 ? "solo_great" : pts >= 400 ? "solo_good" : "solo_try"), cx, ly + lh * 0.3F + 24, GRIS, 0.9F, lw - 20);
        } else {
            int[] orden = {1, 0, 2};
            int[] alto = {30, 44, 20}, color = {0xFFC9CDD6, 0xFFF6CF5B, 0xFFE0A878};
            for (int i = 0; i < 3; i++) {
                if (orden[i] < l.size()) {
                    JsonObject p = l.get(orden[i]);
                    int a = cx - 57 + i * 38, base = ly + lh - 8;
                    D.rr(g, a + 1, base - alto[i], a + 37, base, 5, color[i]);
                    centro(g, neg(Integer.toString(orden[i] + 1)), a + 19, base - alto[i] + 6, 0xFFFFFFFF, 1.3F, 30);
                    cara(g, p, a + 10, base - alto[i] - 30, 18);
                    centro(g, Tiendas.str(p, "name"), a + 19, base - alto[i] - 9.5F, TINTA, 0.62F, 37);
                }
            }
            if (!l.isEmpty()) {
                centro(g, neg(tr("winner", Tiendas.str(l.get(0), "name"))), cx, ly + 8, CORAL, 1.05F, lw - 16);
            }
        }
        if (Tiendas.bool(m, "host", false)) {
            boton(g, cx - 48, ly + lh + 5, cx + 48, ly + lh + 21, tr("again"), CORAL, mx, my, () -> Doodle.send(DoodleNet.Pide.START));
        } else {
            centro(g, tr("wait_host"), cx, ly + lh + 9, GRIS, 0.8F, lw);
        }
    }

    // ------------------------------------------------------------------ dibujar

    private void drawLibre(G g, int mx, int my) {
        int cx = lx + lw / 2;
        centro(g, neg(tr("free")), cx, y0 + 6, TINTA, 1.15F, lw - 130);
        boton(g, lx, y0 + 3, lx + 62, y0 + 17, tr("save_short"), DoodleApp.PASTO, mx, my, () -> guardar(Doodle.LIBRE, ""));
        D.shadow(g, lx, ly + 2, lx + lw, ly + lh + 2, 7, 3, 0x38402010);
        Doodle.LIBRE.draw(g, lx, ly, lw, lh);
        D.round(g, lx, ly, lx + lw, ly + lh, 6, CREMA);
        herramientas(g, mx, my);
        cursor(g, mx, my);
    }

    /** Colores, gruesos, bote, deshacer y borrar, debajo del lienzo. */
    private void herramientas(G g, int mx, int my) {
        int y = ly + lh + 4, h = 23, a = lx, b = lx + lw;
        D.rr(g, a, y, b, y + h, 9, 0xFFFFFFFF);
        // colores en dos filas de 8
        float paso = Math.min(11, (lw - 104) / 8F);
        for (int i = 0; i < Lienzo.COLOR.length; i++) {
            float cx = a + 9 + (i % 8) * paso, cy = y + 6.5F + (i / 8) * 10;
            int q = i;
            if (i == color) {
                D.circle(g, cx, cy, 5.2F, CORAL);
                D.circle(g, cx, cy, 4.2F, 0xFFFFFFFF);
            }
            D.circle(g, cx, cy, i == color ? 3.5F : 4.1F, i == 1 ? 0xFFD9CDBD : Lienzo.COLOR[i]);
            if (i == 1) {
                D.circle(g, cx, cy, i == color ? 3F : 3.6F, 0xFFFFFFFF);
            }
            hits.add(new Hit(Math.round(cx - paso / 2), Math.round(cy - 5), Math.round(cx + paso / 2), Math.round(cy + 5), () -> color = q));
        }
        // gruesos
        float x = a + 9 + 8 * paso + 2;
        for (int i = 0; i < 4; i++) {
            int q = i;
            float cx = x + i * 10 + 3;
            if (!bote && grueso == i) {
                D.circle(g, cx, y + h / 2F, 5.6F, 0xFFFFE3DE);
            }
            D.circle(g, cx, y + h / 2F, 1 + i * 1.05F, !bote && grueso == i ? CORAL : TINTA);
            hits.add(new Hit(Math.round(cx - 5), y, Math.round(cx + 5), y + h, () -> {
                grueso = q;
                bote = false;
            }));
        }
        // bote, deshacer y borrar
        int[] ic = {D.DROP, D.UNDO, D.TRASH};
        for (int i = 0; i < 3; i++) {
            int q = i, bx = b - 47 + i * 15;
            boolean on = i == 0 && bote, hov = in(mx, my, bx, y + 4, bx + 14, y + h - 4);
            if (on || hov) {
                D.rr(g, bx, y + 4, bx + 14, y + h - 4, 5, on ? 0xFFFFE3DE : 0xFFF7EBD9);
            }
            D.icon(g, ic[i], bx + 2, y + h / 2 - 5, 10, on ? CORAL : TINTA);
            hits.add(new Hit(bx, y, bx + 15, y + h, () -> {
                if (q == 0) {
                    bote = !bote;
                } else if (!lienzo().vacio()) {
                    trazo(new Trazo(q == 1 ? Trazo.DESHACER : Trazo.BORRAR, 0, 0, false, new short[0]));
                }
            }));
        }
    }

    private void cursor(G g, int mx, int my) {
        if (!in(mx, my, lx, ly, lx + lw, ly + lh)) {
            return;
        }
        if (bote) {
            D.icon(g, D.DROP, mx - 1, my - 9, 9, Lienzo.COLOR[color] == 0xFFFFFFFF ? 0xFFB9AB9B : Lienzo.COLOR[color]);
        } else {
            float r = Math.max(1, Lienzo.GRUESO[grueso] * lw / Lienzo.W);
            D.rrLine(g, mx - r, my - r, mx + r, my + r, r, 0.4F, 0xA0808080);
        }
    }

    private int aX(double x) {
        return (int) Math.round((x - lx) * Lienzo.W / lw);
    }

    private int aY(double y) {
        return (int) Math.round((y - ly) * Lienzo.H / lh);
    }

    /** Guarda el dibujo en la Galería como una foto cuadrada con su marco de papel (se puede publicar o poner de fondo). */
    private void guardar(Lienzo l, String palabra) {
        if (l.vacio()) {
            avisar(tr("empty"), 0xFFB3A494);
            return;
        }
        int n = Photos.SIZE, m = 14, w = n - 2 * m, h = w * Lienzo.H / Lienzo.W;
        BufferedImage bi = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D d = bi.createGraphics();
        d.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        d.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        d.setColor(new java.awt.Color(CREMA));
        d.fillRect(0, 0, n, n);
        int y = 34;
        d.setColor(new java.awt.Color(0xE9D8BF));
        d.fillRoundRect(m - 1, y + 2, w + 2, h + 2, 14, 14);
        d.setClip(new java.awt.geom.RoundRectangle2D.Float(m, y, w, h, 12, 12));
        d.drawImage(l.imagen(), m, y, w, h, null);
        d.setClip(null);
        java.awt.Font f = Nitido.gruesa();
        if (f != null) {
            String t = palabra.isEmpty() || f.canDisplayUpTo(palabra) >= 0 ? "Doodle!" : palabra;
            d.setFont(f.deriveFont(24F));
            d.setColor(new java.awt.Color(CORAL));
            d.drawString(t, (n - d.getFontMetrics().stringWidth(t)) / 2, y + h + 40);
        }
        d.dispose();
        boolean ok = Photos.save(bi) != null;
        avisar(tr(ok ? "saved" : "save_error"), ok ? 0xFF2A9460 : CORAL);
        ClientHooks.play(com.celular.CelularReg.SHUTTER.get(), 1.2F, 0.5F);
    }

    // ================================================================== entrada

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
        if (pinto() && in(x, y, lx, ly, lx + lw, ly + lh)) {
            int cx = aX(x), cy = aY(y);
            short[] p = {(short) cx, (short) cy};
            if (bote) {
                trazo(new Trazo(Trazo.RELLENO, color, 0, true, p));
            } else {
                pintando = true;
                ultX = cx;
                ultY = cy;
                trazo(new Trazo(Trazo.LINEA, b == 1 ? 1 : color, grueso, true, p));       // clic derecho: goma
            }
            return true;
        }
        return true;
    }

    @Override
    protected boolean onDrag(double x, double y, int b, double dx, double dy) {
        if (pintando && pinto()) {
            int cx = Math.max(-20, Math.min(Lienzo.W + 20, aX(x))), cy = Math.max(-20, Math.min(Lienzo.H + 20, aY(y)));
            if (Math.abs(cx - ultX) + Math.abs(cy - ultY) >= 2) {
                trazo(new Trazo(Trazo.LINEA, b == 1 ? 1 : color, grueso, false, new short[]{(short) ultX, (short) ultY, (short) cx, (short) cy}));
                ultX = cx;
                ultY = cy;
            }
        }
        return true;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        pintando = false;
        return true;
    }

    @Override
    protected boolean onScroll(double x, double y, double d) {
        if (pinto()) {
            grueso = Math.max(0, Math.min(3, grueso + (d > 0 ? 1 : -1)));
            bote = false;
        }
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 256) {
            onClose();
            return true;
        }
        if (!pinto() && (key == 257 || key == 335)) {
            decir();
            return true;
        }
        if (pinto() && key == 90 && !lienzo().vacio()) {        // Z: deshacer
            trazo(new Trazo(Trazo.DESHACER, 0, 0, false, new short[0]));
            return true;
        }
        if (mio()) {
            return true;                                        // dibujando no se escribe
        }
        return superKey(key, scan, mods);
    }

    // ================================================================== para la prueba automática

    void escribir(String t) {
        caja.setValue(t);
        decir();
    }

    void prueba(int col, int gr) {
        color = col;
        grueso = gr;
    }

    /** Pinta una línea en coordenadas del lienzo. */
    void linea(int... p) {
        short[] q = new short[p.length];
        for (int i = 0; i < p.length; i++) {
            q[i] = (short) p[i];
        }
        trazo(new Trazo(Trazo.LINEA, color, grueso, true, q));
    }

    void pruebaGuardar() {
        guardar(lienzo(), libre ? "" : Doodle.nombre(Doodle.palabra()));
    }

    void rellena(int x, int y) {
        trazo(new Trazo(Trazo.RELLENO, color, 0, true, new short[]{(short) x, (short) y}));
    }
}
