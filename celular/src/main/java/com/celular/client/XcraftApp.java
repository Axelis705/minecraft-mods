package com.celular.client;

import com.celular.net.XcraftNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Xcraft: posts cortos de los jugadores del mundo (como X/Twitter), con respuestas, me gusta, reposts, seguir y #temas del momento. La
 * cuenta @NoticiasDelMundo cuenta sola lo que pasa: quién llegó, quién murió, logros, jefes derrotados, tormentas...
 */
final class XcraftApp extends App {
    static final int BG = 0xFF000000, FG = 0xFFE7E9EA, GREY = 0xFF71767B, LINE = 0xFF2F3336, BLUE = 0xFF1D9BF0, PINK = 0xFFF91880,
            GREEN = 0xFF00BA7C, CARD = 0xFF16181C;
    private static final float SC = 0.55F;
    private static final Pattern LINKS = Pattern.compile("(@[A-Za-z0-9_]{1,16}|#[\\p{L}\\p{N}_]{2,24})");
    static final int FEED = 0, PROFILE = 1, THREAD = 2, COMPOSE = 3;

    /** Lo último que mandó el servidor para cada vista. */
    static JsonObject feed, profile, thread;
    private static String error = "";
    private static long errorAt;

    private int view = FEED;
    private int tab;
    private String tag = "";
    private String profileId = "";
    private long threadId;
    private long replyTo;
    private String replyName = "";
    private final Deque<int[]> history = new ArrayDeque<>();
    private final Deque<Object> historyArg = new ArrayDeque<>();
    private final Scroll scroll = new Scroll();
    private EditBox box;
    private String draft = "";
    private boolean confirmDelete;

    XcraftApp(PhoneScreen s) {
        super(s, D.APP_XCRAFT, "xcraft");
    }

    @Override
    int bg() {
        return BG;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    @Override
    void enter() {
        ClientHooks.badgeXcraft = 0;
        if (view == COMPOSE) {
            openBox();
            return;
        }
        refresh();
    }

    @Override
    void leave() {
        if (box != null) {
            draft = box.getValue();
        }
        box = null;
        s.removeBox();
    }

    static void received(XcraftNet.Datos m) {
        JsonObject o;
        try {
            o = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        if (o.has("error")) {
            error = o.get("error").getAsString();
            errorAt = System.currentTimeMillis();
            return;
        }
        String v = Tiendas.str(o, "view");
        switch (v) {
            case "feed" -> feed = o;
            case "profile" -> profile = o;
            case "thread" -> thread = o;
            default -> {
            }
        }
    }

    static void reset() {
        feed = null;
        profile = null;
        thread = null;
    }

    private static void ask(int what, String text, long n) {
        Net.toServer(new XcraftNet.Pide(what, text, n));
    }

    private void refresh() {
        switch (view) {
            case PROFILE -> ask(XcraftNet.Pide.PROFILE, profileId, 0);
            case THREAD -> ask(XcraftNet.Pide.THREAD, "", threadId);
            default -> ask(XcraftNet.Pide.FEED, tag, tab);
        }
    }

    // ================================================================== navegación

    private void go(int v, Object arg) {
        history.push(new int[] {view});
        historyArg.push(view == PROFILE ? profileId : view == THREAD ? (Object) threadId : (Object) tag);
        set(v, arg);
    }

    private void set(int v, Object arg) {
        if (view == COMPOSE && v != COMPOSE) {
            leave();
        }
        view = v;
        confirmDelete = false;
        scroll.reset();
        switch (v) {
            case PROFILE -> {
                profileId = (String) arg;
                if (profile != null && !profileId.equals(Tiendas.str(Tiendas.obj(profile, "info"), "id"))) {
                    profile = null;
                }
            }
            case THREAD -> {
                threadId = (Long) arg;
                if (thread != null && Tiendas.lng(Tiendas.obj(thread, "post"), "id") != threadId) {
                    thread = null;
                }
            }
            case COMPOSE -> {
                replyTo = arg instanceof Long l ? l : 0;
                openBox();
                return;
            }
            default -> tag = arg instanceof String t ? t : "";
        }
        refresh();
    }

    @Override
    boolean back() {
        if (confirmDelete) {
            confirmDelete = false;
            return true;
        }
        if (history.isEmpty()) {
            if (view == FEED && !tag.isEmpty()) {
                set(FEED, "");
                return true;
            }
            return false;
        }
        int v = history.pop()[0];
        Object a = historyArg.pop();
        set(v, a);
        return true;
    }

    private void openBox() {
        box = s.box(-4000, -4000, 200, 10, "celular.xcraft.hint", com.celular.xcraft.Xcraft.MAX_LEN);
        box.setValue(draft);
    }

    private void send() {
        String t = box == null ? draft : box.getValue();
        if (t.isBlank()) {
            return;
        }
        ask(XcraftNet.Pide.POST, t, replyTo);
        draft = "";
        if (box != null) {
            box.setValue("");
        }
        long rt = replyTo;
        back();
        if (rt > 0 && view == THREAD) {
            ask(XcraftNet.Pide.THREAD, "", threadId);
        }
    }

    @Override
    boolean key(int key) {
        if (view == COMPOSE && (key == 257 || key == 335)) {
            send();
            return true;
        }
        return false;
    }

    // ================================================================== textos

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

    /** El cuerpo de un post: el texto con @menciones y #temas en azul, o la noticia traducida al idioma de cada quien. */
    static Component body(JsonObject p) {
        if (p.has("k")) {
            JsonArray g = p.has("g") ? p.getAsJsonArray("g") : new JsonArray();
            Object[] args = new Object[g.size()];
            for (int i = 0; i < g.size(); i++) {
                JsonObject a = g.get(i).getAsJsonObject();
                args[i] = a.has("t") ? Component.translatable(a.get("t").getAsString()) : a.get("s").getAsString();
            }
            return Component.translatable(p.get("k").getAsString(), args);
        }
        return links(Tiendas.str(p, "x"));
    }

    static MutableComponent links(String x) {
        MutableComponent out = Component.empty();
        Matcher m = LINKS.matcher(x);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) {
                out.append(Component.literal(x.substring(last, m.start())));
            }
            out.append(Component.literal(m.group()).withStyle(Style.EMPTY.withColor(BLUE & 0xFFFFFF)));
            last = m.end();
        }
        if (last < x.length()) {
            out.append(Component.literal(x.substring(last)));
        }
        return out;
    }

    /** "ahora", "5m", "3h", "2d" (con la hora del servidor, por si el reloj de la PC está mal). */
    private static String ago(long t, JsonObject from) {
        long now = from == null ? System.currentTimeMillis() : Tiendas.lng(from, "now");
        long s = Math.max(0, (now - t) / 1000);
        if (s < 60) {
            return tr("celular.xcraft.ago.now");
        }
        if (s < 3600) {
            return tr("celular.xcraft.ago.m", s / 60);
        }
        if (s < 86400) {
            return tr("celular.xcraft.ago.h", s / 3600);
        }
        return tr("celular.xcraft.ago.d", s / 86400);
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }

    private static String me() {
        var p = Minecraft.getInstance().player;
        return p == null ? "" : p.getUUID().toString();
    }

    // ================================================================== dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, BG);
        switch (view) {
            case PROFILE -> drawProfile(g, mx, my);
            case THREAD -> drawThread(g, mx, my);
            case COMPOSE -> drawCompose(g, mx, my);
            default -> drawFeed(g, mx, my);
        }
        if (!error.isEmpty() && System.currentTimeMillis() - errorAt < 2500) {
            String e = tr(error);
            int y = s.cy1 - 26;
            D.rr(g, s.dx0 + 6, y, s.dx1 - 6, y + 12, 5, BLUE);
            D.fit(g, font(), e, (s.dx0 + s.dx1) / 2F, y + 4, 0.55F, 0.4F, s.dw() - 16, 0xFFFFFFFF, false, true);
        }
        drawPress(g);
    }

    /** La X de Xcraft hecha de cuadritos (como bloques). */
    static void logo(G g, int cx, int cy, int size, int color) {
        int n = 7;
        float c = size / (float) n;
        for (int i = 0; i < n; i++) {
            int x0 = Math.round(cx - size / 2F + i * c), x1 = Math.round(cx - size / 2F + (i + 1) * c);
            int ya = Math.round(cy - size / 2F + i * c), yb = Math.round(cy - size / 2F + (n - 1 - i) * c);
            g.fill(x0, ya, x1, Math.round(ya + c), color);
            g.fill(x0, yb, x1, Math.round(yb + c), color);
        }
    }

    private void avatar(G g, String id, int x, int y, int size) {
        if (com.celular.xcraft.Xcraft.NEWS.equals(id)) {
            D.rr(g, x, y, x + size, y + size, size / 2, BLUE);
            logo(g, x + size / 2, y + size / 2, Math.max(5, size * 3 / 5), 0xFFFFFFFF);
        } else {
            D.faceRound(g, uuid(id), x, y, size, LINE);
        }
    }

    /** La palomita azul de las cuentas oficiales. */
    private void verified(G g, float x, float y, float size) {
        D.rr(g, Math.round(x), Math.round(y), Math.round(x + size), Math.round(y + size), Math.round(size / 2), BLUE);
        float sc = size / 10F;
        text(g, "✓", x + size / 2F - font().width("✓") * sc / 2F, y + size / 2F - 3.6F * sc, 0xFFFFFFFF, sc);
    }

    /** El botón azul de postear (un "+" dibujado). */
    private static void plus(G g, int x, int y, int size, int color) {
        int c = x + size / 2, m = y + size / 2, l = size * 3 / 10;
        g.fill(c - l, m - 1, c + l, m + 1, color);
        g.fill(c - 1, m - l, c + 1, m + l, color);
    }

    private int tabsBottom() {
        return s.cy0 + 30;
    }

    private void drawFeed(G g, int mx, int my) {
        int x0 = s.dx0, x1 = s.dx1;
        int y = s.cy0;
        // arriba: mi cara (a mi perfil), la X y, si es un #tema, el tema con flecha para volver
        if (!tag.isEmpty()) {
            D.icon(g, D.BACK, x0 + 3, y + 2, 11, FG);
            hit(x0, y, x0 + 18, y + 15, this::back);
            D.fit(g, font(), "#" + tag, x0 + 18, y + 4, 0.8F, 0.5F, s.dw() - 22, FG, false, false);
        } else {
            avatar(g, me(), x0 + 4, y + 2, 10);
            hit(x0, y, x0 + 18, y + 15, () -> go(PROFILE, me()));
            logo(g, (x0 + x1) / 2, y + 7, 11, FG);
        }
        y += 15;
        // pestañas
        String[] tabs = {"celular.xcraft.for_you", "celular.xcraft.following", "celular.xcraft.news"};
        int tw = s.dw() / 3;
        for (int i = 0; i < 3; i++) {
            String t = tr(tabs[i]);
            boolean on = i == tab;
            float sc = Math.min(0.55F, (tw - 3) / (float) font().width(t));
            float tx = x0 + i * tw + tw / 2F - font().width(t) * sc / 2F;
            text(g, t, tx, y + 4, on ? FG : GREY, sc);
            if (on) {
                D.rr(g, Math.round(tx), y + 12, Math.round(tx + font().width(t) * sc), y + 14, 1, BLUE);
            }
            int ti = i;
            hit(x0 + i * tw, y, x0 + (i + 1) * tw, y + 14, () -> {
                tab = ti;
                tag = "";
                history.clear();
                historyArg.clear();
                scroll.reset();
                feed = null;
                refresh();
            });
        }
        y += 15;
        g.fill(x0, y - 1, x1, y, LINE);
        int top = y, bottom = s.cy1;
        if (feed == null || feed.get("tab").getAsInt() != tab || !Tiendas.str(feed, "tag").equals(tag)) {
            spinner(g, (x0 + x1) / 2, (top + bottom) / 2, BLUE);
            return;
        }
        g.scissor(x0, top, x1, bottom);
        int yy = top - scroll.off();
        // en Noticias: los temas del momento
        if (tab == 2 && tag.isEmpty()) {
            yy = drawTrends(g, yy, top, bottom, mx, my);
        }
        JsonArray posts = feed.getAsJsonArray("posts");
        for (JsonElement e : posts) {
            yy += drawPost(g, e.getAsJsonObject(), feed, yy, top, bottom, mx, my, false);
        }
        if (posts.isEmpty()) {
            String k = !tag.isEmpty() ? "celular.xcraft.empty_tag" : tab == 1 ? "celular.xcraft.empty_following" : tab == 2
                    ? "celular.xcraft.empty_news" : "celular.xcraft.empty";
            yy += wrapped(g, Component.translatable(k), x0 + 8, yy + 8, s.dw() - 16, GREY, 0.55F) + 14;
        }
        g.noScissor();
        scroll.update(yy + scroll.off() - top + 24, bottom - top);
        // botón azul para postear
        int bx = x1 - 20, by = bottom - 21;
        boolean h = s.in(mx, my, bx, by, bx + 16, by + 16);
        D.rr(g, bx, by, bx + 16, by + 16, 8, h ? 0xFF4DB5F5 : BLUE);
        plus(g, bx, by, 16, 0xFFFFFFFF);
        hit(bx, by, bx + 16, by + 16, () -> {
            replyName = "";
            go(COMPOSE, 0L);
        });
    }

    private int drawTrends(G g, int y, int top, int bottom, int mx, int my) {
        JsonArray tr = feed.getAsJsonArray("trends");
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4;
        int h = 14 + Math.max(1, tr.size()) * 13;
        D.rr(g, x0, y + 4, x1, y + 4 + h, 6, CARD);
        text(g, tr("celular.xcraft.trends"), x0 + 5, y + 8, FG, 0.6F);
        int ry = y + 18;
        if (tr.isEmpty()) {
            text(g, tr("celular.xcraft.no_trends"), x0 + 5, ry + 2, GREY, 0.5F);
        }
        for (int i = 0; i < tr.size(); i++) {
            JsonObject t = tr.get(i).getAsJsonObject();
            String name = Tiendas.str(t, "tag");
            text(g, tr("celular.xcraft.trend_n", i + 1), x0 + 5, ry, GREY, 0.42F);
            D.fit(g, font(), "#" + name, x0 + 5, ry + 4, 0.6F, 0.4F, x1 - x0 - 10, FG, false, false);
            String n = tr("celular.xcraft.posts_n", Tiendas.num(t, "n", 0));
            text(g, n, x1 - 5 - font().width(n) * 0.42F, ry, GREY, 0.42F);
            hitIn(x0, ry - 1, x1, ry + 12, top, bottom, () -> go(FEED, name));
            ry += 13;
        }
        g.fill(s.dx0, y + h + 8, s.dx1, y + h + 9, LINE);
        return y + h + 9;
    }

    /** Escribe un texto que se parte en renglones. Devuelve su alto. */
    private int wrapped(G g, Component c, float x, float y, int w, int color, float sc) {
        List<FormattedCharSequence> lines = font().split(c, (int) (w / sc));
        float lh = 9 * sc + 1;
        for (int i = 0; i < lines.size(); i++) {
            g.push();
            g.translate(x, y + i * lh, 0);
            g.scale(sc, sc, 1);
            g.drawString(font(), lines.get(i), 0, 0, color, false);
            g.pop();
        }
        return Math.round(lines.size() * lh);
    }

    private int bodyHeight(Component c, int w, float sc) {
        return Math.round(font().split(c, (int) (w / sc)).size() * (9 * sc + 1));
    }

    /** Un post en la lista. Devuelve su alto. */
    private int drawPost(G g, JsonObject p, JsonObject from, int y, int top, int bottom, int mx, int my, boolean big) {
        int x0 = s.dx0, x1 = s.dx1;
        String a = Tiendas.str(p, "a");
        boolean news = com.celular.xcraft.Xcraft.NEWS.equals(a);
        int av = big ? 14 : 11;
        int tx = x0 + 5 + av + 4, tw = x1 - 4 - tx;
        if (big) {
            tx = x0 + 5;
            tw = x1 - 5 - tx;
        }
        float sc = big ? 0.62F : SC;
        Component body = body(p);
        int pre = 0;
        if (p.has("rb")) {
            pre = 7;
        } else if (!big && Tiendas.lng(p, "p") > 0 && !Tiendas.str(p, "pn").isEmpty()) {
            pre = 7;
        }
        int head = big ? av + 4 : 8;
        int bh = bodyHeight(body, tw, sc);
        int h = 4 + pre + head + bh + 3 + 9 + 3;
        if (y + h < top || y > bottom) {
            return h;
        }
        int yy = y + 4;
        if (p.has("rb")) {
            D.icon(g, D.REFRESH, x0 + 5 + av - 7, yy - 1, 7, GREY);
            text(g, D.cut(font(), tr("celular.xcraft.reposted_by", Tiendas.str(p, "rb")), (int) ((x1 - tx) / 0.45F)), tx, yy, GREY, 0.45F);
            yy += pre;
        } else if (pre > 0) {
            text(g, D.cut(font(), tr("celular.xcraft.replying", Tiendas.str(p, "pn")), (int) ((x1 - tx) / 0.45F)), tx, yy, GREY, 0.45F);
            yy += pre;
        }
        // cara, nombre, @usuario y hace cuánto
        String name = Tiendas.str(p, "n");
        avatar(g, a, x0 + 5, yy, av);
        hitIn(x0 + 3, yy - 1, x0 + 7 + av, yy + av + 1, top, bottom, () -> go(PROFILE, a));
        float nx = big ? x0 + 5 + av + 4 : tx;
        float ny = big ? yy + 1 : yy;
        float nsc = big ? 0.6F : 0.55F;
        String shown = D.cut(font(), name, (int) ((x1 - nx - 30) / nsc));
        text(g, shown, nx, ny, FG, nsc);
        float after = nx + font().width(shown) * nsc + 1.5F;
        if (news) {
            verified(g, after, ny - 0.5F, 6);
            after += 7.5F;
        }
        String handle = "@" + name;
        String when = ago(Tiendas.lng(p, "t"), from);
        if (big) {
            text(g, D.cut(font(), handle, (int) ((x1 - nx) / 0.48F)), nx, ny + 7, GREY, 0.48F);
        } else {
            String rest = " · " + when;
            float room = x1 - 4 - after;
            String hs = D.cut(font(), handle, Math.max(0, (int) (room / 0.45F) - font().width(rest)));
            text(g, hs + rest, after, ny + 0.6F, GREY, 0.45F);
        }
        if (news && p.has("i")) {
            ItemStack ic = icon(Tiendas.str(p, "i"));
            if (!ic.isEmpty()) {
                g.push();
                g.translate(x1 - 11, yy - 1, 0);
                g.scale(0.5F, 0.5F, 1);
                g.renderItem(ic, 0, 0);
                g.pop();
            }
        }
        yy += head;
        wrapped(g, body, tx, yy, tw, FG, sc);
        yy += bh + 3;
        if (big) {
            text(g, when, tx, yy, GREY, 0.45F);
            yy += 6;
        }
        // acciones: responder, repostear, me gusta
        long id = Tiendas.lng(p, "id");
        int aw = Math.min(26, (x1 - tx) / 3);
        drawAction(g, tx, yy, D.CHAT, Tiendas.num(p, "cc", 0), GREY, mx, my, top, bottom, () -> {
            replyName = name;
            go(COMPOSE, id);
        });
        boolean rp = Tiendas.bool(p, "reposted", false);
        drawAction(g, tx + aw, yy, D.REFRESH, Tiendas.num(p, "rc", 0), rp ? GREEN : GREY, mx, my, top, bottom, () -> {
            p.addProperty("reposted", !rp);
            p.addProperty("rc", Math.max(0, Tiendas.num(p, "rc", 0) + (rp ? -1 : 1)));
            ask(XcraftNet.Pide.REPOST, "", id);
        });
        boolean lk = Tiendas.bool(p, "liked", false);
        drawAction(g, tx + aw * 2, yy, lk ? D.HEART_FULL : D.HEART, Tiendas.num(p, "lc", 0), lk ? PINK : GREY, mx, my, top, bottom, () -> {
            p.addProperty("liked", !lk);
            p.addProperty("lc", Math.max(0, Tiendas.num(p, "lc", 0) + (lk ? -1 : 1)));
            ask(XcraftNet.Pide.LIKE, "", id);
        });
        // borrar (los míos, en el hilo)
        if (big && a.equals(me())) {
            int bx = x1 - 12;
            D.icon(g, D.TRASH, bx, yy, 8, confirmDelete ? PINK : GREY);
            hitIn(bx - 2, yy - 2, bx + 10, yy + 10, top, bottom, () -> {
                if (confirmDelete) {
                    ask(XcraftNet.Pide.DELETE, "", id);
                    confirmDelete = false;
                    back();
                    if (view == FEED) {
                        feed = null;
                    }
                    refresh();
                } else {
                    confirmDelete = true;
                }
            });
            if (confirmDelete) {
                String c = tr("celular.xcraft.delete_confirm");
                text(g, c, bx - 2 - font().width(c) * 0.45F, yy + 1.5F, PINK, 0.45F);
            }
        }
        g.fill(x0, y + h - 1, x1, y + h, LINE);
        // tocar el post abre el hilo (debajo de los botones)
        if (!big) {
            hits.add(0, new Hit(x0, Math.max(y, top), x1, Math.min(y + h - 1, bottom), () -> go(THREAD, id)));
        }
        return h;
    }

    private void drawAction(G g, int x, int y, int icon, int n, int color, int mx, int my, int top, int bottom, Runnable run) {
        boolean h = s.in(mx, my, x - 2, y - 2, x + 22, y + 9);
        D.icon(g, icon, x, y, 8, h ? D.mix(color, 0xFFFFFFFF, 0.4F) : color);
        if (n > 0) {
            text(g, String.valueOf(n), x + 10, y + 2, color, 0.45F);
        }
        hitIn(x - 2, y - 2, x + 22, y + 10, top, bottom, run);
    }

    private void drawProfile(G g, int mx, int my) {
        int x0 = s.dx0, x1 = s.dx1;
        int top = s.cy0, bottom = s.cy1;
        JsonObject info = profile == null ? null : Tiendas.obj(profile, "info");
        if (info == null || !Tiendas.str(info, "id").equals(profileId)) {
            D.icon(g, D.BACK, x0 + 3, top + 2, 11, FG);
            hit(x0, top, x0 + 18, top + 15, this::back);
            spinner(g, (x0 + x1) / 2, (top + bottom) / 2, BLUE);
            return;
        }
        boolean news = Tiendas.bool(info, "news", false);
        g.scissor(x0, top, x1, bottom);
        int y = top - scroll.off();
        // portada de color (sale del nombre), cara grande, nombre y botón de seguir
        int hue = Tiendas.str(info, "name").hashCode();
        int c1 = news ? 0xFF0C4A7A : 0xFF000000 | (java.awt.Color.HSBtoRGB((hue & 0xFF) / 255F, 0.55F, 0.55F) & 0xFFFFFF);
        g.fillGradient(x0, y, x1, y + 26, c1, D.mix(c1, 0xFF000000, 0.5F));
        if (news) {
            logo(g, x1 - 14, y + 11, 13, 0x40FFFFFF);
        }
        avatar(g, Tiendas.str(info, "id"), x0 + 6, y + 16, 20);
        String id = Tiendas.str(info, "id");
        if (!id.equals(me())) {
            boolean f = Tiendas.bool(info, "iFollow", false);
            String t = tr(f ? "celular.xcraft.following_btn" : "celular.xcraft.follow");
            int bw = Math.round(font().width(t) * 0.55F) + 12;
            int bx = x1 - 5 - bw, by = y + 29;
            if (f) {
                D.rr(g, bx, by, bx + bw, by + 11, 5, LINE);
                D.rr(g, bx + 1, by + 1, bx + bw - 1, by + 10, 4, BG);
            } else {
                D.rr(g, bx, by, bx + bw, by + 11, 5, FG);
            }
            text(g, t, bx + 6, by + 3, f ? FG : BG, 0.55F);
            hitIn(bx, by, bx + bw, by + 11, top, bottom, () -> {
                info.addProperty("iFollow", !f);
                info.addProperty("followers", Math.max(0, Tiendas.num(info, "followers", 0) + (f ? -1 : 1)));
                ask(XcraftNet.Pide.FOLLOW, id, 0);
            });
        }
        y += 40;
        String name = Tiendas.str(info, "name");
        float sc = D.fit(g, font(), name, x0 + 6, y, 0.85F, 0.5F, s.dw() - 22, FG, false, false);
        if (news) {
            verified(g, x0 + 6 + Math.min(s.dw() - 22, font().width(name) * sc) + 2, y, 7);
        }
        y += 9;
        text(g, "@" + name, x0 + 6, y, GREY, 0.5F);
        y += 8;
        if (news) {
            y += wrapped(g, Component.translatable("celular.xcraft.news_bio"), x0 + 6, y, s.dw() - 12, FG, 0.5F) + 3;
        }
        String fo = String.valueOf(Tiendas.num(info, "following", 0)), fr = String.valueOf(Tiendas.num(info, "followers", 0));
        float fx = x0 + 6;
        text(g, fo, fx, y, FG, 0.5F);
        fx += font().width(fo) * 0.5F + 2;
        String l1 = tr("celular.xcraft.following_n") + "   ";
        text(g, l1, fx, y, GREY, 0.5F);
        fx += font().width(l1) * 0.5F;
        text(g, fr, fx, y, FG, 0.5F);
        fx += font().width(fr) * 0.5F + 2;
        text(g, tr("celular.xcraft.followers_n"), fx, y, GREY, 0.5F);
        y += 9;
        String pc = tr("celular.xcraft.posts_n", Tiendas.num(info, "posts", 0));
        text(g, pc, x0 + 6, y, GREY, 0.45F);
        y += 8;
        g.fill(x0, y, x1, y + 1, LINE);
        y += 1;
        JsonArray posts = profile.getAsJsonArray("posts");
        for (JsonElement e : posts) {
            y += drawPost(g, e.getAsJsonObject(), profile, y, top, bottom, mx, my, false);
        }
        if (posts.isEmpty()) {
            y += wrapped(g, Component.translatable("celular.xcraft.no_posts"), x0 + 8, y + 8, s.dw() - 16, GREY, 0.55F) + 14;
        }
        g.noScissor();
        scroll.update(y + scroll.off() - top + 8, bottom - top);
        // flecha para volver, encima de la portada
        D.rr(g, x0 + 3, top + 2, x0 + 16, top + 15, 6, 0x90000000);
        D.icon(g, D.BACK, x0 + 4, top + 3, 11, 0xFFFFFFFF);
        hit(x0, top, x0 + 18, top + 16, this::back);
        if (id.equals(me())) {
            int bx = x1 - 20, by = bottom - 21;
            D.rr(g, bx, by, bx + 16, by + 16, 8, BLUE);
            plus(g, bx, by, 16, 0xFFFFFFFF);
            hit(bx, by, bx + 16, by + 16, () -> {
                replyName = "";
                go(COMPOSE, 0L);
            });
        }
    }

    private void drawThread(G g, int mx, int my) {
        int x0 = s.dx0, x1 = s.dx1;
        int y = s.cy0;
        D.icon(g, D.BACK, x0 + 3, y + 2, 11, FG);
        hit(x0, y, x0 + 18, y + 15, this::back);
        text(g, tr("celular.xcraft.post"), x0 + 20, y + 4, FG, 0.7F);
        y += 15;
        g.fill(x0, y - 1, x1, y, LINE);
        int top = y, bottom = s.cy1 - 16;
        if (thread == null || Tiendas.lng(Tiendas.obj(thread, "post"), "id") != threadId) {
            spinner(g, (x0 + x1) / 2, (top + bottom) / 2, BLUE);
            return;
        }
        g.scissor(x0, top, x1, bottom);
        int yy = top - scroll.off();
        if (thread.has("parent")) {
            yy += drawPost(g, thread.getAsJsonObject("parent"), thread, yy, top, bottom, mx, my, false);
        }
        JsonObject main = thread.getAsJsonObject("post");
        yy += drawPost(g, main, thread, yy, top, bottom, mx, my, true);
        for (JsonElement e : thread.getAsJsonArray("replies")) {
            yy += drawPost(g, e.getAsJsonObject(), thread, yy, top, bottom, mx, my, false);
        }
        g.noScissor();
        scroll.update(yy + scroll.off() - top + 6, bottom - top);
        // abajo: "Postea tu respuesta"
        int by = s.cy1 - 15;
        g.fill(x0, by - 1, x1, by, LINE);
        D.rr(g, x0 + 4, by + 2, x1 - 4, by + 13, 5, CARD);
        text(g, D.cut(font(), tr("celular.xcraft.reply_hint"), (int) ((s.dw() - 16) / 0.5F)), x0 + 9, by + 5, GREY, 0.5F);
        String n = Tiendas.str(main, "n");
        long id = Tiendas.lng(main, "id");
        hit(x0 + 4, by + 2, x1 - 4, by + 13, () -> {
            replyName = n;
            go(COMPOSE, id);
        });
    }

    private void drawCompose(G g, int mx, int my) {
        int x0 = s.dx0, x1 = s.dx1;
        int y = s.cy0 + 2;
        String cancel = tr("celular.xcraft.cancel");
        text(g, cancel, x0 + 5, y + 3, FG, 0.55F);
        hit(x0, y - 2, x0 + 10 + Math.round(font().width(cancel) * 0.55F), y + 11, this::back);
        String t = box == null ? draft : box.getValue();
        boolean ok = !t.isBlank();
        String postT = tr(replyTo > 0 ? "celular.xcraft.reply" : "celular.xcraft.post_btn");
        int bw = Math.round(font().width(postT) * 0.55F) + 12;
        D.rr(g, x1 - 5 - bw, y, x1 - 5, y + 11, 5, ok ? BLUE : D.mix(BLUE, BG, 0.5F));
        text(g, postT, x1 - 5 - bw + 6, y + 3, ok ? 0xFFFFFFFF : 0x90FFFFFF, 0.55F);
        hit(x1 - 5 - bw, y - 1, x1 - 5, y + 12, this::send);
        y += 16;
        if (replyTo > 0) {
            text(g, D.cut(font(), tr("celular.xcraft.replying", replyName), (int) ((s.dw() - 10) / 0.5F)), x0 + 5, y, GREY, 0.5F);
            y += 8;
        }
        avatar(g, me(), x0 + 5, y, 11);
        int tx = x0 + 20, tw = x1 - 5 - tx;
        // el texto con el cursor parpadeando donde va
        int cur = box == null ? t.length() : Math.min(t.length(), box.getCursorPosition());
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        MutableComponent shown = Component.empty();
        if (t.isEmpty()) {
            shown.append(Component.literal("|").withStyle(Style.EMPTY.withColor((blink ? BLUE : BG) & 0xFFFFFF)));
            shown.append(Component.translatable(replyTo > 0 ? "celular.xcraft.reply_hint" : "celular.xcraft.hint")
                    .withStyle(Style.EMPTY.withColor(GREY & 0xFFFFFF)));
        } else {
            shown.append(links(t.substring(0, cur)));
            shown.append(Component.literal("|").withStyle(Style.EMPTY.withColor((blink ? BLUE : BG) & 0xFFFFFF)));
            shown.append(links(t.substring(cur)));
        }
        int h = wrapped(g, shown, tx, y + 2, tw, FG, 0.62F);
        y += Math.max(14, h + 6);
        g.fill(x0 + 5, y, x1 - 5, y + 1, LINE);
        y += 4;
        // cuántas letras quedan, en un circulito que se va llenando
        int max = com.celular.xcraft.Xcraft.MAX_LEN, left = max - t.length();
        float k = t.length() / (float) max;
        int cx = x1 - 12, cy = y + 6;
        ring(g, cx, cy, 5, k, left < 20 ? (left < 0 ? PINK : 0xFFFFD400) : BLUE);
        if (left < 20) {
            String l = String.valueOf(left);
            text(g, l, cx - 8 - font().width(l) * 0.45F, cy - 2, left < 0 ? PINK : GREY, 0.45F);
        }
        wrapped(g, Component.translatable("celular.xcraft.tip"), x0 + 5, y + 1, x1 - x0 - 30, GREY, 0.42F);
    }

    private static void ring(G g, int cx, int cy, int r, float k, int color) {
        int n = 28;
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / n;
            int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, i / (float) n < k ? color : LINE);
        }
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

    // ================================================================== para la prueba automática

    void testGo(int v, Object arg) {
        if (v == FEED && arg instanceof Integer t) {
            tab = t;
            history.clear();
            historyArg.clear();
            set(FEED, "");
            return;
        }
        if (v == COMPOSE && arg instanceof String text) {
            replyName = "";
            go(COMPOSE, 0L);
            box.setValue(text);
            return;
        }
        go(v, arg);
    }

    void testSend() {
        send();
    }

    int testView() {
        return view;
    }

    /** El primer post del muro que se está viendo. */
    static long firstPost() {
        if (feed == null) {
            return -1;
        }
        JsonArray a = feed.getAsJsonArray("posts");
        return a.isEmpty() ? -1 : Tiendas.lng(a.get(0).getAsJsonObject(), "id");
    }

    static ItemStack icon(String id) {
        String[] p = id.split(":", 2);
        Item it = p.length == 2 ? net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(com.celular.plat.Ids.rl(p[0], p[1])) : null;
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }
}
