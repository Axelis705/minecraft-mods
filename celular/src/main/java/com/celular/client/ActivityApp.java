package com.celular.client;

import com.celular.fit.Diario;
import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Actividad: como una app de ejercicio. Tres anillos (pasos, bloques rotos y minutos activos) con metas que tú eliges, lo que hiciste
 * hoy (distancia, calorías de juego, corriendo, nadando, con élitros, montado, saltos, monstruos...), la semana en barras y logros.
 * Los números los junta {@link Actividad} mientras juegas.
 */
final class ActivityApp extends App {
    static final int ORANGE = 0xFFFF9F0A, GREEN = 0xFF2BD46B, VIOLET = 0xFFB07CFF;
    private static final int[] RING = {ORANGE, GREEN, VIOLET};
    private static final String[] RING_KEY = {"steps", "blocks", "minutes"};

    static int tab;
    static int metric;
    private boolean editing;
    String selBadge;
    private int lastTab = -1, tabDir = 1;
    private long tabAt;
    private final Scroll scroll = new Scroll();
    private int opens;

    ActivityApp(PhoneScreen s) {
        super(s, D.APP_ACTIVITY, "activity");
    }

    @Override
    void enter() {
        Actividad.abierta = true;
        Actividad.diario();
        opens++;
        scroll.reset();
        editing = false;
        for (int i = 0; i < 3; i++) {
            Anim.ease("act:ring" + i + ":" + opens, 0F, 1F);     // los anillos se llenan al abrir
            for (int k = 0; k < 7; k++) {
                Anim.ease("act:bar" + i + ":" + k + ":" + opens, 0F, 1F);
            }
        }
    }

    @Override
    void leave() {
        Actividad.abierta = false;
        Actividad.flush();
        Actividad.guardar();
    }

    @Override
    int bg() {
        return 0xFF000000;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, 0xFF000000);
        int top = header(g, "celular.app.activity", false, mx, my);
        // pestañas: Hoy, Semana, Logros
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6, y = top + 3;
        D.rr(g, x0, y, x1, y + 13, 6, 0xFF1C1C1E);
        String[] keys = {"celular.activity.tab_today", "celular.activity.tab_week", "celular.activity.tab_badges"};
        int w = (x1 - x0) / 3;
        int px0 = x0 + Math.round(Anim.ease("act:tab", tab, 18F) * w);
        D.rr(g, px0 + 1, y + 1, px0 + w - 1, y + 12, 5, 0xFF3A3A3C);
        for (int i = 0; i < 3; i++) {
            int sx = x0 + i * w, ex = i == 2 ? x1 : sx + w;
            boolean sel = tab == i, h = s.in(mx, my, sx, y, ex, y + 13);
            String t = D.cut(font(), Component.translatable(keys[i]).getString(), (int) ((ex - sx - 4) / 0.7F));
            int tw = (int) (font().width(t) * 0.7F);
            small(g, t, (sx + ex) / 2 - tw / 2, y + 4, sel ? 0xFFFFFFFF : h ? 0xFFD0D0D0 : 0xFF8E8E93, 0.7F);
            int ti = i;
            hit(sx, y, ex, y + 13, () -> {
                if (tab != ti) {
                    tabDir = ti > tab ? 1 : -1;
                    tab = ti;
                    scroll.reset();
                    editing = false;
                }
            });
        }
        int ctop = y + 16, bottom = s.cy1;
        if (tab != lastTab) {
            lastTab = tab;
            tabAt = System.currentTimeMillis();
        }
        float tk = D.easeOut(Math.min(1F, (System.currentTimeMillis() - tabAt) / 220F));
        Diario d = Actividad.diario();
        LocalDate hoy = LocalDate.now();
        Diario.Dia dia = d.dia(hoy);
        g.scissor(s.dx0, ctop, s.dx1, bottom);
        g.push();
        g.translate((1 - tk) * 10 * tabDir, 0, 0);
        int h;
        switch (tab) {
            case 1 -> h = drawWeek(g, d, hoy, mx, my, ctop - scroll.off(), ctop, bottom);
            case 2 -> h = drawBadges(g, d, dia, mx, my, ctop - scroll.off(), ctop, bottom);
            default -> h = drawToday(g, d, dia, hoy, mx, my, ctop - scroll.off(), ctop, bottom);
        }
        g.pop();
        if (tk < 1) {
            g.fill(s.dx0, ctop, s.dx1, bottom, D.alpha(0xFF000000, (1 - tk) * 0.9F));
        }
        g.noScissor();
        scroll.update(h, bottom - ctop);
        if (!d.listo() && tab == 0) {
            // aún no llegan las estadísticas (recién entraste)
            String t = Component.translatable("celular.activity.syncing").getString();
            int tw = (int) (font().width(t) * 0.6F);
            D.rr(g, (s.dx0 + s.dx1) / 2 - tw / 2 - 5, bottom - 12, (s.dx0 + s.dx1) / 2 + tw / 2 + 5, bottom - 2, 5, 0xE02C2C2E);
            small(g, t, (s.dx0 + s.dx1) / 2 - tw / 2, bottom - 9, 0xFFB0B0B0, 0.6F);
        }
    }

    // ------------------------------------------------------------------ Hoy

    private int drawToday(G g, Diario d, Diario.Dia dia, LocalDate hoy, int mx, int my, int y0, int top, int bottom) {
        Font f = font();
        int cx = (s.dx0 + s.dx1) / 2;
        int y = y0 + 2;
        Component date = Component.translatable("celular.date", Component.translatable("celular.day." + hoy.getDayOfWeek().getValue()),
                hoy.getDayOfMonth(), Component.translatable("celular.month." + hoy.getMonthValue()));
        String ds = D.cut(f, date.getString().toUpperCase(Locale.ROOT), (int) ((s.dw() - 12) / 0.6F));
        small(g, ds, s.dx0 + 6, y, 0xFF8E8E93, 0.6F);
        y += 8;
        // los tres anillos
        int dm = Math.min(s.dw() - 24, 84);
        int r = dm / 2, t = Math.max(6, dm / 9);
        float[] av = d.avance(dia);
        int ry = y + r + 2;
        for (int i = 0; i < 3; i++) {
            int rr = r - i * (t + 1);
            float shown = Anim.ease("act:ring" + i + ":" + opens, av[i], 3.5F);
            arc(g, cx, ry, rr, t, 1F, D.alpha(D.mix(RING[i], 0xFF000000, 0.65F), 1F));
            arc(g, cx, ry, rr, t, Math.min(1F, shown), RING[i]);
            if (shown > 1F) {
                // vuelta de más: un segundo tramo más oscuro encima
                arc(g, cx, ry, rr, t, Math.min(1F, shown - 1F), D.mix(RING[i], 0xFFFFFFFF, 0.25F));
            }
        }
        y += dm + 6;
        // la leyenda de cada anillo (o las metas, si se están cambiando)
        long[] val = {dia.pasos(), dia.bloques(), dia.minutos()};
        int[] meta = {d.metaPasos, d.metaBloques, d.metaMinutos};
        for (int i = 0; i < 3; i++) {
            int rowY = y + i * 14;
            D.circle(g, s.dx0 + 10, rowY + 5, 3, RING[i]);
            String label = Component.translatable("celular.activity.ring_" + RING_KEY[i]).getString();
            small(g, D.cut(f, label, (int) ((s.dw() - 70) / 0.75F)), s.dx0 + 16, rowY + 2, 0xFFFFFFFF, 0.75F);
            if (editing) {
                int bx = s.dx1 - 52;
                int ii = i;
                boton(g, bx, rowY, "-", mx, my, () -> cambiarMeta(d, ii, -1));
                String mv = num(meta[i]);
                small(g, mv, s.dx1 - 31 - (int) (f.width(mv) * 0.7F / 2), rowY + 3, RING[i], 0.7F);
                boton(g, s.dx1 - 18, rowY, "+", mx, my, () -> cambiarMeta(d, ii, 1));
            } else {
                String v = num(val[i]) + "/" + num(meta[i]);
                int vw = (int) (f.width(v) * 0.75F);
                small(g, v, s.dx1 - 6 - vw, rowY + 2, RING[i], 0.75F);
            }
        }
        y += 44;
        // cambiar metas
        String em = Component.translatable(editing ? "celular.activity.goals_done" : "celular.activity.goals_edit").getString();
        int ew = (int) (f.width(em) * 0.65F);
        boolean he = s.in(mx, my, cx - ew / 2 - 4, y - 1, cx + ew / 2 + 4, y + 9);
        small(g, em, cx - ew / 2, y + 1, he ? 0xFFFFFFFF : ORANGE, 0.65F);
        hitIn(cx - ew / 2 - 6, y - 2, cx + ew / 2 + 6, y + 10, top, bottom, () -> {
            editing = !editing;
            ClientHooks.tap();
            if (!editing) {
                Actividad.guardar();
            }
        });
        y += 14;
        // los cuadritos de lo que hiciste hoy
        String[][] tiles = {
                {"distance", km(dia.metros() * 100)}, {"calories", num(dia.calorias())},
                {"running", km(dia.v[Diario.CORRE])}, {"swimming", km(dia.v[Diario.NADA])},
                {"elytra", km(dia.v[Diario.VUELA])}, {"riding", km(dia.v[Diario.MONTA])},
                {"jumps", num(dia.v[Diario.SALTOS])}, {"monsters", num(dia.v[Diario.MONSTRUOS])},
                {"climbing", km(dia.v[Diario.ESCALA])}, {"fish", num(dia.v[Diario.PESCA])}};
        int[] icons = {D.NAV, D.FLAME, D.STEPS, D.WAVE, D.WING, D.MAP, D.JUMP, D.SWORD, D.UPLOAD, D.STAR};
        int[] cols = {0xFF64D2FF, 0xFFFF6B3D, ORANGE, 0xFF0A84FF, 0xFF5AC8FA, 0xFFC08A5A, 0xFFFFD60A, 0xFFFF453A, GREEN, 0xFF7CE0FF};
        int gx0 = s.dx0 + 4, gw = (s.dw() - 8 - 3) / 2, th = 25;
        for (int i = 0; i < tiles.length; i++) {
            int tx = gx0 + (i % 2) * (gw + 3), ty = y + (i / 2) * (th + 3);
            if (ty > bottom || ty + th < top) {
                continue;
            }
            D.rr(g, tx, ty, tx + gw, ty + th, 5, 0xFF1C1C1E);
            D.icon(g, icons[i], tx + 3, ty + 3, 8, cols[i]);
            String lab = D.cut(f, Component.translatable("celular.activity." + tiles[i][0]).getString(), (int) ((gw - 14) / 0.6F));
            small(g, lab, tx + 13, ty + 4, 0xFF8E8E93, 0.6F);
            String v = D.cut(f, tiles[i][1], gw - 6);
            g.drawString(f, Component.literal(v).withStyle(ChatFormatting.BOLD), tx + 4, ty + 13, 0xFFFFFFFF, false);
        }
        y += ((tiles.length + 1) / 2) * (th + 3) + 4;
        return y - y0;
    }

    private void boton(G g, int x, int y, String t, int mx, int my, Runnable r) {
        boolean h = s.in(mx, my, x, y, x + 12, y + 11);
        D.rr(g, x, y, x + 12, y + 11, 5, h ? 0xFF48484A : 0xFF2C2C2E);
        g.drawString(font(), t, x + 6 - font().width(t) / 2, y + 2, 0xFFFFFFFF, false);
        hit(x, y, x + 12, y + 11, () -> {
            ClientHooks.tap();
            r.run();
        });
    }

    private static void cambiarMeta(Diario d, int i, int dir) {
        switch (i) {
            case 0 -> d.metaPasos = Math.max(500, Math.min(50_000, d.metaPasos + dir * 500));
            case 1 -> d.metaBloques = Math.max(10, Math.min(5000, d.metaBloques + dir * (d.metaBloques >= 200 ? 50 : 10)));
            default -> d.metaMinutos = Math.max(5, Math.min(600, d.metaMinutos + dir * 5));
        }
    }

    // ------------------------------------------------------------------ Semana

    private int drawWeek(G g, Diario d, LocalDate hoy, int mx, int my, int y0, int top, int bottom) {
        Font f = font();
        int y = y0 + 3;
        // qué se mide: pasos, bloques o minutos
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6, w = (x1 - x0) / 3;
        for (int i = 0; i < 3; i++) {
            int sx = x0 + i * w, ex = i == 2 ? x1 : sx + w;
            boolean sel = metric == i;
            D.rr(g, sx + 1, y, ex - 1, y + 12, 6, sel ? RING[i] : 0xFF1C1C1E);
            String t = D.cut(f, Component.translatable("celular.activity.ring_" + RING_KEY[i]).getString(), (int) ((ex - sx - 6) / 0.65F));
            int tw = (int) (f.width(t) * 0.65F);
            small(g, t, (sx + ex) / 2 - tw / 2, y + 4, sel ? 0xFF000000 : 0xFFB0B0B0, 0.65F);
            int mi = i;
            hitIn(sx, y, ex, y + 12, top, bottom, () -> metric = mi);
        }
        y += 18;
        List<Diario.Dia> sem = d.ultimos(7, hoy);
        long[] v = new long[7];
        long max = 1, sum = 0;
        int best = 0;
        int goal = metric == 0 ? d.metaPasos : metric == 1 ? d.metaBloques : d.metaMinutos;
        for (int i = 0; i < 7; i++) {
            Diario.Dia x = sem.get(i);
            v[i] = metric == 0 ? x.pasos() : metric == 1 ? x.bloques() : x.minutos();
            max = Math.max(max, v[i]);
            sum += v[i];
            if (v[i] > v[best]) {
                best = i;
            }
        }
        max = Math.max(max, goal);
        int ch = 62;
        int cx0 = s.dx0 + 8, cw = s.dw() - 16;
        int bw = Math.max(4, cw / 7 - 4);
        // línea de la meta
        int gy = y + ch - (int) (ch * goal / (double) max);
        for (int x = cx0; x < cx0 + cw; x += 4) {
            g.fill(x, gy, x + 2, gy + 1, D.alpha(RING[metric], 0.6F));
        }
        for (int i = 0; i < 7; i++) {
            int bx = cx0 + i * (cw / 7) + (cw / 7 - bw) / 2;
            int bh = Math.max(2, (int) (ch * Math.min(1, Anim.ease("act:bar" + metric + ":" + i + ":" + opens, v[i] / (float) max, 9F))));
            boolean today = i == 6;
            int col = v[i] >= goal ? RING[metric] : D.mix(RING[metric], 0xFF000000, 0.45F);
            D.rr(g, bx, y + ch - bh, bx + bw, y + ch, Math.min(2, bw / 2), today ? D.mix(col, 0xFFFFFFFF, 0.15F) : col);
            // los tres anillos cerrados ese día: un puntito
            boolean[] an = d.anillos(sem.get(i));
            if (an[0] && an[1] && an[2]) {
                D.circle(g, bx + bw / 2, y + ch + 3, 2, 0xFFFFFFFF);
            }
            LocalDate fd = hoy.minusDays(6 - i);
            String dn = Component.translatable("celular.day." + fd.getDayOfWeek().getValue()).getString();
            String ini = dn.isEmpty() ? "?" : dn.substring(0, 1).toUpperCase(Locale.ROOT);
            int iw = (int) (f.width(ini) * 0.65F);
            small(g, ini, bx + bw / 2 - iw / 2, y + ch + 7, today ? 0xFFFFFFFF : 0xFF8E8E93, 0.65F);
        }
        y += ch + 17;
        // resumen
        LocalDate bd = hoy.minusDays(6 - best);
        String[][] rows = {
                {Component.translatable("celular.activity.week_avg").getString(), num(sum / 7)},
                {Component.translatable("celular.activity.week_total").getString(), num(sum)},
                {Component.translatable("celular.activity.week_best").getString(),
                        v[best] <= 0 ? "-" : corto(Component.translatable("celular.day." + bd.getDayOfWeek().getValue()).getString()) + " · " + num(v[best])}};
        y = filas(g, rows, y, RING[metric]);
        y += 6;
        // desde siempre
        small(g, Component.translatable("celular.activity.all_time").getString().toUpperCase(Locale.ROOT), s.dx0 + 6, y, 0xFF8E8E93, 0.6F);
        y += 8;
        String[][] all = {
                {Component.translatable("celular.activity.distance").getString(), km(d.total[Diario.PIE] + d.total[Diario.NADA]
                        + d.total[Diario.ESCALA] + d.total[Diario.VUELA] + d.total[Diario.MONTA])},
                {Component.translatable("celular.activity.steps").getString(), num(d.total[Diario.PIE] / Diario.CM_PASO)},
                {Component.translatable("celular.activity.blocks").getString(), num(d.total[Diario.BLOQUES])},
                {Component.translatable("celular.activity.monsters").getString(), num(d.total[Diario.MONSTRUOS])},
                {Component.translatable("celular.activity.minutes").getString(), num(d.total[Diario.ACTIVO] / 1200)}};
        y = filas(g, all, y, 0xFFFFFFFF);
        return y - y0 + 4;
    }

    private int filas(G g, String[][] rows, int y, int valColor) {
        Font f = font();
        D.rr(g, s.dx0 + 4, y, s.dx1 - 4, y + rows.length * 12 + 2, 5, 0xFF1C1C1E);
        for (int i = 0; i < rows.length; i++) {
            int ry = y + 3 + i * 12;
            int vw = (int) (f.width(rows[i][1]) * 0.7F);
            String lab = D.cut(f, rows[i][0], (int) ((s.dw() - 20 - vw) / 0.7F));
            small(g, lab, s.dx0 + 8, ry + 1, 0xFFB0B0B0, 0.7F);
            small(g, rows[i][1], s.dx1 - 8 - vw, ry + 1, valColor, 0.7F);
            if (i < rows.length - 1) {
                g.fill(s.dx0 + 8, ry + 10, s.dx1 - 8, ry + 11, 0xFF2C2C2E);
            }
        }
        return y + rows.length * 12 + 2;
    }

    // ------------------------------------------------------------------ Logros

    private static final int[] B_ICON = {D.STEPS, D.STEPS, D.MEDAL, D.PICK, D.PICK, D.SWORD, D.WAVE, D.WING, D.MAP, D.JUMP, D.UPLOAD, D.STAR,
            D.TARGET, D.FLAME, D.CROWN};
    private static final int[] B_COLOR = {ORANGE, ORANGE, 0xFFFFD60A, GREEN, GREEN, 0xFFFF453A, 0xFF0A84FF, 0xFF5AC8FA, 0xFFC08A5A,
            0xFFFFD60A, GREEN, 0xFF7CE0FF, VIOLET, 0xFFFF6B3D, 0xFFFFD60A};

    private int drawBadges(G g, Diario d, Diario.Dia dia, int mx, int my, int y0, int top, int bottom) {
        Font f = font();
        int y = y0 + 2;
        String cnt = Component.translatable("celular.activity.badges_count", d.logros.size(), Diario.LOGROS.length).getString();
        small(g, cnt, s.dx0 + 6, y, 0xFF8E8E93, 0.65F);
        y += 9;
        // el elegido, arriba con su explicación
        if (selBadge != null) {
            int i = java.util.Arrays.asList(Diario.LOGROS).indexOf(selBadge);
            if (i >= 0) {
                boolean got = d.logros.containsKey(selBadge);
                List<net.minecraft.util.FormattedCharSequence> desc = f.split(Component.translatable("celular.activity.badge_desc." + selBadge),
                        (int) ((s.dw() - 36) / 0.65F));
                int bh = Math.max(30, 14 + desc.size() * 7 + 10);
                D.rr(g, s.dx0 + 4, y, s.dx1 - 4, y + bh, 6, 0xFF1C1C1E);
                D.circle(g, s.dx0 + 16, y + 15, 10, got ? B_COLOR[i] : 0xFF3A3A3C);
                D.icon(g, B_ICON[i], s.dx0 + 10, y + 9, 12, got ? 0xFF000000 : 0xFF8E8E93);
                String name = D.cut(f, Component.translatable("celular.activity.badge." + selBadge).getString(), s.dw() - 40);
                g.drawString(f, Component.literal(name).withStyle(ChatFormatting.BOLD), s.dx0 + 30, y + 4, 0xFFFFFFFF, false);
                int dy = y + 14;
                for (net.minecraft.util.FormattedCharSequence line : desc) {
                    g.push();
                    g.translate(s.dx0 + 30, dy, 0);
                    g.scale(0.65F, 0.65F, 1F);
                    g.drawString(f, line, 0, 0, 0xFFB0B0B0, false);
                    g.pop();
                    dy += 7;
                }
                String st = got ? Component.translatable("celular.activity.badge_when", d.logros.get(selBadge)).getString()
                        : Math.round(d.progreso(selBadge, dia) * 100) + " %";
                small(g, st, s.dx0 + 30, dy + 1, got ? B_COLOR[i] : 0xFF8E8E93, 0.6F);
                hitIn(s.dx0 + 4, y, s.dx1 - 4, y + bh, top, bottom, () -> selBadge = null);
                y += bh + 5;
            }
        }
        int cols = 3, cw = (s.dw() - 8) / cols, rh = 40;
        for (int i = 0; i < Diario.LOGROS.length; i++) {
            String id = Diario.LOGROS[i];
            int bx = s.dx0 + 4 + (i % cols) * cw, by = y + (i / cols) * rh;
            if (by > bottom || by + rh < top) {
                continue;
            }
            boolean got = d.logros.containsKey(id);
            int ccx = bx + cw / 2, ccy = by + 12;
            boolean h = s.in(mx, my, bx, by, bx + cw, by + rh) && my >= top && my < bottom;
            if (got) {
                D.circle(g, ccx, ccy, h ? 12 : 11, B_COLOR[i]);
                D.circle(g, ccx, ccy, 8, D.mix(B_COLOR[i], 0xFFFFFFFF, 0.25F));
                D.icon(g, B_ICON[i], ccx - 6, ccy - 6, 12, 0xFF000000);
            } else {
                D.circle(g, ccx, ccy, h ? 12 : 11, 0xFF2C2C2E);
                D.icon(g, B_ICON[i], ccx - 6, ccy - 6, 12, 0xFF636366);
                // cuánto le falta: un arquito alrededor
                float p = d.progreso(id, dia);
                if (p > 0) {
                    arc(g, ccx, ccy, 12, 2, p, D.alpha(B_COLOR[i], 0.9F));
                }
            }
            String name = Component.translatable("celular.activity.badge." + id).getString();
            // una palabra larga ("Cazamonstruos") se achica un poco en vez de partirse a la mitad
            float sc = 0.55F;
            for (String w : name.split(" ")) {
                if (f.width(w) * sc > cw - 2) {
                    sc = Math.max(0.42F, (cw - 2) / (float) f.width(w));
                }
            }
            List<net.minecraft.util.FormattedCharSequence> lines = f.split(Component.literal(name), (int) Math.ceil((cw - 2) / sc) + 1);
            for (int k = 0; k < Math.min(2, lines.size()); k++) {
                int lw = (int) (f.width(lines.get(k)) * sc);
                g.push();
                g.translate(ccx - lw / 2F, by + 26 + k * 6, 0);
                g.scale(sc, sc, 1F);
                g.drawString(f, lines.get(k), 0, 0, got ? 0xFFFFFFFF : 0xFF8E8E93, false);
                g.pop();
            }
            hitIn(bx, by, bx + cw, by + rh, top, bottom, () -> {
                ClientHooks.tap();
                selBadge = id.equals(selBadge) ? null : id;
            });
        }
        y += ((Diario.LOGROS.length + cols - 1) / cols) * rh;
        return y - y0 + 4;
    }

    // ------------------------------------------------------------------ entrada

    @Override
    boolean click(double x, double y, int b) {
        clickHits(x, y);
        return true;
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

    // ------------------------------------------------------------------ ayudas

    /** Un anillo (o un pedazo, de 0 a 1, empezando arriba y en el sentido del reloj) de radio {@code r} y grosor {@code t}. */
    static void arc(G g, int cx, int cy, int r, int t, float frac, int color) {
        if (frac <= 0.001F) {
            return;
        }
        float ri = r - t;
        double lim = frac * Math.PI * 2;
        boolean full = frac >= 0.999F;
        for (int py = -r; py < r; py++) {
            double yc = py + 0.5;
            int runStart = Integer.MIN_VALUE;
            for (int px = -r; px <= r; px++) {
                boolean in = false;
                if (px < r) {
                    double xc = px + 0.5;
                    double d2 = xc * xc + yc * yc;
                    if (d2 <= (double) r * r && d2 >= (double) ri * ri) {
                        if (full) {
                            in = true;
                        } else {
                            double a = Math.atan2(xc, -yc);
                            if (a < 0) {
                                a += Math.PI * 2;
                            }
                            in = a <= lim;
                        }
                    }
                }
                if (in && runStart == Integer.MIN_VALUE) {
                    runStart = px;
                } else if (!in && runStart != Integer.MIN_VALUE) {
                    g.fill(cx + runStart, cy + py, cx + px, cy + py + 1, color);
                    runStart = Integer.MIN_VALUE;
                }
            }
        }
        if (!full && t >= 4) {
            // puntas redondas
            double rm = r - t / 2.0;
            int cap = t / 2;
            D.circle(g, cx, cy - (int) Math.round(rm), cap, color);
            double a = lim;
            D.circle(g, cx + (int) Math.round(Math.sin(a) * rm), cy - (int) Math.round(Math.cos(a) * rm), cap, color);
        }
    }

    /** "Miércoles" → "Mié". */
    static String corto(String dia) {
        return dia.length() <= 3 ? dia : dia.substring(0, 3);
    }

    static String num(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) {
                b.append(' ');
            }
            b.append(s.charAt(i));
        }
        return (n < 0 ? "-" : "") + b;
    }

    /** Centímetros a "850 m" o "2.4 km". */
    static String km(long cm) {
        long m = cm / 100;
        if (m < 1000) {
            return m + " m";
        }
        return String.format(Locale.ROOT, "%.1f km", m / 1000.0);
    }
}
