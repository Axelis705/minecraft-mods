package com.celular.client;

import com.celular.net.AppNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Sueño: cuánto llevas sin dormir (con la cuenta para que no salgan phantoms), si ya puedes dormir, cuántas veces has dormido, el
 * pronóstico de verdad (cuándo empieza o se acaba la lluvia y la tormenta: Minecraft lo decide de antemano) y avisos: cuando anochece
 * y antes de que salgan los phantoms. El despertador vive en Notas.
 */
final class SleepApp extends App {
    static final int PHANTOM_TICKS = 72000, WARN_TICKS = 60000;
    static final int SKY0 = 0xFF151A3A, SKY1 = 0xFF05060F, MOON = 0xFFF2E9C4, CARD = 0x33FFFFFF;
    static AppNet.SleepInfo info;
    static long infoAt;
    private static long askedAt;
    private static boolean warnedPhantom, wasNight;
    private final Scroll scroll = new Scroll();

    SleepApp(PhoneScreen s) {
        super(s, D.APP_SLEEP, "sleep");
    }

    public static void received(AppNet.SleepInfo m) {
        info = m;
        infoAt = System.currentTimeMillis();
    }

    static void ask() {
        askedAt = System.currentTimeMillis();
        Net.toServer(new AppNet.Req(AppNet.Req.SLEEP_INFO));
    }

    @Override
    int bg() {
        return SKY0;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    @Override
    void enter() {
        scroll.reset();
        ask();
    }

    private static String tr(String k, Object... a) {
        return Component.translatable(k, a).getString();
    }

    /** Ticks que han pasado desde que llegó la información (para que todo avance sin volver a preguntar). */
    private static int elapsed() {
        return (int) ((System.currentTimeMillis() - infoAt) / 50);
    }

    static String minutes(int ticks) {
        int min = Math.max(0, (int) Math.ceil(ticks / 1200.0));
        return min >= 60 ? tr("celular.sleep.h_min", min / 60, min % 60) : tr("celular.sleep.min", min);
    }

    private void text(G g, String t, float x, float y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, color, false);
        g.pop();
    }

    private int wrap(G g, String t, int x, int y, int w, int color, float sc) {
        int lh = Math.round(10 * sc);
        int yy = y;
        for (var l : font().split(Component.literal(t), (int) (w / sc))) {
            g.push();
            g.translate(x, yy, 0);
            g.scale(sc, sc, 1);
            g.drawString(font(), l, 0, 0, color, false);
            g.pop();
            yy += lh;
        }
        return yy - y;
    }

    // ================================================================== dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fillGradient(s.dx0, s.dy0, s.dx1, s.dy1, SKY0, SKY1);
        long now = System.currentTimeMillis();
        for (int k = 0; k < 24; k++) {
            int x = s.dx0 + (int) ((Math.sin(k * 12.9898) * 0.5 + 0.5) * s.dw());
            int y = s.dy0 + 12 + (int) ((Math.sin(k * 78.233) * 0.5 + 0.5) * 70);
            g.fill(x, y, x + 1, y + 1, D.alpha(0xFFFFFFFF, (float) (0.3 + 0.7 * Math.abs(Math.sin(now / 1100.0 + k)))));
        }
        if (now - askedAt > 5000) {
            ask();
        }
        int top = s.cy0, bottom = s.cy1;
        D.icon(g, D.MOON, s.dx0 + 5, top + 4, 11, MOON);
        text(g, tr("celular.app.sleep"), s.dx0 + 19, top + 6, 0xFFFFFFFF, 1F);
        top += 20;
        if (info == null) {
            spinner(g, (s.dx0 + s.dx1) / 2, (top + bottom) / 2, 0xFFFFFFFF);
            return;
        }
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top + 2 - scroll.off(), start = y;
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6, w = x1 - x0, cx = (s.dx0 + s.dx1) / 2;
        // ---- despierto: anillo de 3 noches
        int awake = info.sinceRest + elapsed();
        float k = Math.min(1F, awake / (float) PHANTOM_TICKS);
        int col = k < 0.5F ? 0xFF5BE38D : k < WARN_TICKS / (float) PHANTOM_TICKS ? 0xFFFFC94A : 0xFFFF5A5A;
        int r = Math.min(30, w / 3);
        int ry = y + r + 2;
        ring(g, cx, ry, r, k, col);
        String big = minutes(awake);
        float sc = Math.min(1.1F, (r * 1.6F) / font().width(big));
        text(g, big, cx - font().width(big) * sc / 2F, ry - 7 * sc, 0xFFFFFFFF, sc);
        String nights = String.format(Locale.ROOT, "%.1f", awake / 24000F);
        String nl = tr("celular.sleep.nights", nights);
        text(g, nl, cx - font().width(nl) * 0.5F / 2F, ry + 4, 0xC0FFFFFF, 0.5F);
        y = ry + r + 6;
        text(g, tr("celular.sleep.awake"), cx - font().width(tr("celular.sleep.awake")) * 0.6F / 2F, y, 0xC0FFFFFF, 0.6F);
        y += 9;
        String ph = awake >= PHANTOM_TICKS ? tr("celular.sleep.phantoms_now") : tr("celular.sleep.phantoms_in", minutes(PHANTOM_TICKS - awake));
        D.rr(g, x0, y, x1, y + 2 + wrapHeight(ph, w - 22, 0.55F) + 8, 7, awake >= WARN_TICKS ? 0x55FF5A5A : CARD);
        item(g, "minecraft:phantom_membrane", x0 + 3, y + 3, 0.7F);
        y += wrap(g, ph, x0 + 17, y + 5, w - 22, 0xFFFFFFFF, 0.55F) + 12;
        // ---- ¿puedo dormir?
        long t = Math.floorMod(info.dayTime + elapsed(), 24000L);
        boolean night = t >= 12542 && t < 23460;
        boolean canSleep = info.overworld && (night || info.thundering);
        String can = !info.overworld ? tr("celular.sleep.no_bed_here") : canSleep ? tr("celular.sleep.can_now")
                : tr("celular.sleep.can_in", minutes((int) (12542 - t)));
        D.rr(g, x0, y, x1, y + 20, 7, canSleep ? 0x5530D158 : CARD);
        item(g, "minecraft:red_bed", x0 + 3, y + 3, 0.85F);
        y += wrap(g, can, x0 + 21, y + 6, w - 25, 0xFFFFFFFF, 0.6F) > 7 ? 26 : 24;
        // ---- cuántas veces has dormido
        D.rr(g, x0, y, x1, y + 20, 7, CARD);
        D.icon(g, D.MOON, x0 + 4, y + 4, 12, MOON);
        text(g, tr("celular.sleep.slept", info.sleeps), x0 + 21, y + 4, 0xFFFFFFFF, 0.6F);
        D.fit(g, font(), tr("celular.sleep.played", minutes(info.playTime)), x0 + 21, y + 12, 0.5F, 0.4F, w - 24, 0xA0FFFFFF, false, false);
        y += 26;
        // ---- pronóstico
        text(g, tr("celular.sleep.forecast"), x0 + 2, y, 0xC0FFFFFF, 0.6F);
        y += 9;
        y = forecast(g, x0, y, x1);
        // ---- avisos
        text(g, tr("celular.sleep.alerts"), x0 + 2, y, 0xC0FFFFFF, 0.6F);
        y += 9;
        y = toggle(g, x0, y, x1, tr("celular.sleep.alert_night"), Prefs.sleepNight, "sl_n", () -> {
            Prefs.sleepNight = !Prefs.sleepNight;
            Prefs.save();
        });
        y = toggle(g, x0, y, x1, tr("celular.sleep.alert_phantom"), Prefs.sleepPhantom, "sl_p", () -> {
            Prefs.sleepPhantom = !Prefs.sleepPhantom;
            Prefs.save();
        });
        boolean hv = s.in(mx, my, x0, Math.max(y, top), x1, Math.min(y + 16, bottom));
        D.rr(g, x0, y, x1, y + 16, 8, hv ? 0xFF6E63E8 : 0xFF5A50D6);
        D.icon(g, D.ALARM, x0 + 5, y + 3, 10, 0xFFFFFFFF);
        text(g, tr("celular.sleep.alarm"), x0 + 18, y + 5, 0xFFFFFFFF, 0.6F);
        hitIn(x0, y, x1, y + 16, top, bottom, () -> s.openApp("notes"));
        y += 22;
        g.noScissor();
        scroll.update(y - start, bottom - top);
        drawPress(g);
    }

    private int wrapHeight(String t, int w, float sc) {
        return font().split(Component.literal(t), (int) (w / sc)).size() * Math.round(10 * sc);
    }

    private void item(G g, String id, float x, float y, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.renderItem(Tiendas.stack(id), 0, 0);
        g.pop();
    }

    /** Anillo con la parte llena en el sentido del reloj desde arriba. */
    private static void ring(G g, int cx, int cy, int r, float k, int col) {
        int in = r - Math.max(4, r / 5);
        for (int yy = -r; yy <= r; yy++) {
            for (int xx = -r; xx <= r; xx++) {
                int d2 = xx * xx + yy * yy;
                if (d2 > r * r || d2 < in * in) {
                    continue;
                }
                double a = Math.atan2(xx, -yy);
                if (a < 0) {
                    a += 2 * Math.PI;
                }
                boolean on = a / (2 * Math.PI) <= k;
                g.fill(cx + xx, cy + yy, cx + xx + 1, cy + yy + 1, on ? col : 0x30FFFFFF);
            }
        }
    }

    /** El clima de ahora y lo que viene, con cuánto falta. */
    private int forecast(G g, int x0, int y, int x1) {
        int w = x1 - x0;
        if (!info.overworld) {
            D.rr(g, x0, y, x1, y + 16, 7, CARD);
            text(g, tr("celular.sleep.no_weather"), x0 + 5, y + 5, 0xFFFFFFFF, 0.55F);
            return y + 22;
        }
        if (!info.weatherKnown) {
            D.rr(g, x0, y, x1, y + 16, 7, CARD);
            text(g, tr("celular.sleep.no_forecast"), x0 + 5, y + 5, 0xFFFFFFFF, 0.55F);
            return y + 22;
        }
        int el = elapsed();
        java.util.List<Object[]> rows = new java.util.ArrayList<>();
        // ahora
        rows.add(new Object[]{info.thundering && info.raining ? D.STORM : info.raining ? D.RAIN : D.SUN,
                tr(info.thundering && info.raining ? "celular.sleep.now_storm" : info.raining ? "celular.sleep.now_rain" : "celular.sleep.now_clear"), ""});
        if (info.raining) {
            rows.add(new Object[]{D.SUN, tr("celular.sleep.rain_ends"), minutes(info.rain - el)});
            if (!info.thundering && info.thunder - el < info.rain - el) {
                rows.add(new Object[]{D.STORM, tr("celular.sleep.storm_starts"), minutes(info.thunder - el)});
            } else if (info.thundering) {
                rows.add(new Object[]{D.RAIN, tr("celular.sleep.storm_ends"), minutes(Math.min(info.thunder, info.rain) - el)});
            }
        } else {
            int wait = info.clear > 0 ? info.clear : info.rain;
            rows.add(new Object[]{D.RAIN, tr("celular.sleep.rain_starts"), minutes(wait - el)});
            if (info.thunder > wait) {
                rows.add(new Object[]{D.STORM, tr("celular.sleep.storm_maybe"), minutes(info.thunder - el)});
            }
        }
        for (Object[] r : rows) {
            boolean first = r[2].toString().isEmpty();
            D.rr(g, x0, y, x1, y + 16, 7, first ? 0x45FFFFFF : CARD);
            D.icon(g, (int) r[0], x0 + 4, y + 2, 12, (int) r[0] == D.SUN ? 0xFFFFD23F : (int) r[0] == D.STORM ? 0xFFFFE066 : 0xFFB9D7FF);
            String when = r[2].toString();
            int ww = (int) (font().width(when) * 0.6F);
            D.fit(g, font(), r[1].toString(), x0 + 19, y + 5, 0.6F, 0.45F, w - 24 - ww - 4, 0xFFFFFFFF, false, false);
            if (!when.isEmpty()) {
                text(g, when, x1 - 5 - ww, y + 5, 0xFFFFD23F, 0.6F);
            }
            y += 19;
        }
        return y + 4;
    }

    private int toggle(G g, int x0, int y, int x1, String label, boolean on, Object key, Runnable run) {
        D.rr(g, x0, y, x1, y + 16, 7, CARD);
        D.fit(g, font(), label, x0 + 5, y + 5, 0.6F, 0.45F, x1 - x0 - 34, 0xFFFFFFFF, false, false);
        Anim.toggle(g, x1 - 24, y + 3, on, key);
        hitIn(x0, y, x1, y + 16, s.cy0, s.cy1, run);
        return y + 19;
    }

    @Override
    boolean click(double x, double y, int b) {
        return clickHits(x, y);
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        scroll.drag(dy);
        return true;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        scroll.wheel(d);
        return true;
    }

    // ================================================================== avisos aunque el celular esté guardado

    /** Cada 50 ms (del reloj del celular): pregunta cada 30 s si hay avisos prendidos y avisa al anochecer o antes de los phantoms. */
    static void watch() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(Prefs.sleepNight || Prefs.sleepPhantom)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - askedAt > 30000) {
            ask();
        }
        if (info == null) {
            return;
        }
        long t = Math.floorMod(WeatherApp.dayTime(mc.level), 24000L);
        boolean night = t >= 12542 && t < 23460;
        if (Prefs.sleepNight && night && !wasNight && info.overworld) {
            PhoneHud.toast(D.APP_SLEEP, "celular.app.sleep", Component.translatable("celular.sleep.toast_night"));
        }
        wasNight = night;
        int awake = info.sinceRest + elapsed();
        if (Prefs.sleepPhantom && awake >= WARN_TICKS && !warnedPhantom) {
            warnedPhantom = true;
            PhoneHud.toast(D.APP_SLEEP, "celular.app.sleep", Component.translatable("celular.sleep.toast_phantom", minutes(PHANTOM_TICKS - awake)));
        }
        if (awake < WARN_TICKS) {
            warnedPhantom = false;
        }
    }

    public static void reset() {
        info = null;
        warnedPhantom = false;
    }
}
