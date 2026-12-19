package com.celular.client;

import com.celular.net.CelularNet;
import com.celular.net.TiendaNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Shopcraft: el catálogo de las tiendas de los jugadores. En el inicio salen todas (con buscador y categorías); al abrir una se ven su
 * portada, su logo, sus productos con el precio en trueque, su descripción y guía, sus fotos y sus reseñas, y un botón para llegar con
 * la Brújula. Cada quien crea y arregla su tienda desde aquí. La compra se hace en persona: la app no mueve objetos.
 */
final class ShopApp extends App {
    // ---- colores de las tiendas (iguales a los de tienda/Ejemplos en el servidor)
    static final int[] COLORS = {0xFF0A84FF, 0xFFFF9F0A, 0xFFE0A458, 0xFFFF375F, 0xFF8E8E93, 0xFFBF5AF2, 0xFF30D158, 0xFF64D2FF};
    /** Categorías: el objeto que las dibuja (la 0 es "otros"). */
    static final String[] CAT_ICON = {"minecraft:chest", "minecraft:bricks", "minecraft:bread", "minecraft:iron_sword", "minecraft:iron_chestplate",
            "minecraft:enchanted_book", "minecraft:wheat", "minecraft:redstone", "minecraft:poppy", "minecraft:scaffolding"};
    static final int BRAND = 0xFF00B3C7, BRAND2 = 0xFF0A6CFF, GOLD = 0xFFFFC21A, GREEN = 0xFF30D158, RED = 0xFFFF453A;

    private static final int HOME = 0, SHOP = 1, EDIT = 2, PRODUCT = 3, PICK = 4, PHOTOS = 5, REVIEW = 6, BIG = 7;
    private int view = HOME;
    private final Deque<Integer> back = new ArrayDeque<>();

    private final Scroll homeScroll = new Scroll(), shopScroll = new Scroll(), editScroll = new Scroll(), pickScroll = new Scroll(),
            photoScroll = new Scroll(), prodScroll = new Scroll();
    private String query = "";
    private int filterCat = -1;
    private double chipOff;
    private boolean chipFollow;
    private int tab;

    // ---- edición de mi tienda
    private JsonObject draft;
    private final List<JsonObject> draftProducts = new ArrayList<>();
    private boolean dirty, savePending, confirmDeleteShop;
    private int seenMineVersion = -1;
    /** Campo que se está escribiendo ("title", "query", "n"...) o null. */
    private String editing;
    private JsonObject product;
    private int productIndex = -1;
    /** Para qué se elige un objeto: 0 = lo que vendes, 1 = lo que pides. */
    private int pickFor;
    private String pickQuery = "";
    private List<Item> pickResults = new ArrayList<>();
    private String pickResultsFor;
    private int photoSlot;
    private long uploadingAt;
    private long confirmPhoto;
    // ---- reseña
    private int reviewStars = 5;
    private String reviewText = "";
    // ---- foto en grande
    private final List<Long> bigList = new ArrayList<>();
    private int bigIndex;

    private double pressX, pressY;
    private boolean dragging;

    ShopApp(PhoneScreen s) {
        super(s, D.APP_SHOP, "shop");
    }

    @Override
    int bg() {
        return s.bg();
    }

    @Override
    void enter() {
        if (view != SHOP && view != EDIT) {
            view = HOME;
            back.clear();
        }
        Tiendas.askList();
        Tiendas.askMine();
        if (view == SHOP && !Tiendas.shopOwner.isEmpty()) {
            Tiendas.open(Tiendas.shopOwner);
        }
    }

    @Override
    void leave() {
        stopEditing(false);
    }

    // ================================================================== navegación

    private void go(int v) {
        stopEditing(true);
        back.push(view);
        view = v;
        confirmDeleteShop = false;
        confirmPhoto = 0;
        switch (v) {
            case SHOP -> {
                shopScroll.reset();
                tab = 0;
            }
            case EDIT -> editScroll.reset();
            case PICK -> {
                pickScroll.reset();
                pickQuery = "";
                pickResultsFor = null;
            }
            case PHOTOS -> photoScroll.reset();
            case PRODUCT -> prodScroll.reset();
            default -> {
            }
        }
    }

    @Override
    boolean back() {
        if (editing != null) {
            stopEditing(false);
            return true;
        }
        if (back.isEmpty()) {
            return false;
        }
        view = back.pop();
        if (view == HOME) {
            Tiendas.askList();
        }
        return true;
    }

    void openShop(String owner) {
        Tiendas.open(owner);
        go(SHOP);
    }

    void openMine() {
        draft = null;
        go(EDIT);
    }

    // ================================================================== dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, s.bg());
        syncDraft();
        switch (view) {
            case SHOP -> drawShop(g, mx, my);
            case EDIT -> drawEdit(g, mx, my);
            case PRODUCT -> drawProduct(g, mx, my);
            case PICK -> drawPick(g, mx, my);
            case PHOTOS -> drawPhotos(g, mx, my);
            case REVIEW -> drawReview(g, mx, my);
            case BIG -> drawBig(g, mx, my);
            default -> drawHome(g, mx, my);
        }
        if (editing != null) {
            drawEditor(g, mx, my);
        }
        drawPress(g);
    }

    // ------------------------------------------------------------------ ayudas de dibujo

    private int W() {
        return s.dw();
    }

    private void text(G g, String t, float x, float y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, color, false);
        g.pop();
    }

    private void textC(G g, Component t, float x, float y, int color, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.drawString(font(), t, 0, 0, color, false);
        g.pop();
    }

    /** Texto cortado para que quepa en {@code w} píxeles a la escala {@code sc}. */
    private void line(G g, String t, float x, float y, int w, int color, float sc) {
        text(g, D.cut(font(), t, (int) (w / sc)), x, y, color, sc);
    }

    /** Texto en varias líneas; devuelve el alto que ocupó. */
    private int wrap(G g, String t, int x, int y, int w, int color, float sc, boolean draw) {
        if (t == null || t.isEmpty()) {
            return 0;
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String part : t.split("\n", -1)) {
            if (part.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(font().split(Component.literal(part), (int) (w / sc)));
            }
        }
        int lh = Math.round(10 * sc);
        if (draw) {
            for (int i = 0; i < lines.size(); i++) {
                g.push();
                g.translate(x, y + i * lh, 0);
                g.scale(sc, sc, 1);
                g.drawString(font(), lines.get(i), 0, 0, color, false);
                g.pop();
            }
        }
        return lines.size() * lh;
    }

    private static int theme(JsonObject shop) {
        return COLORS[Math.floorMod(Tiendas.num(shop, "color", 0), COLORS.length)];
    }

    /** Una foto de tienda recortada al centro para llenar el rectángulo (si no ha llegado, un degradado del color). */
    private void photo(G g, long id, int x0, int y0, int x1, int y1, int fallback) {
        ResourceLocation tex = id == 0 ? null : Photos.remote(id);
        int w = x1 - x0, h = y1 - y0;
        if (tex == null || w <= 0 || h <= 0) {
            g.fillGradient(x0, y0, x1, y1, D.mix(fallback, 0xFFFFFFFF, 0.15F), D.mix(fallback, 0xFF000000, 0.35F));
            return;
        }
        int S = Photos.SIZE;
        float uw = S, vh = S;
        if (w >= h) {
            vh = S * h / (float) w;
        } else {
            uw = S * w / (float) h;
        }
        g.blit(tex, x0, y0, w, h, (S - uw) / 2F, (S - vh) / 2F, Math.round(uw), Math.round(vh), S, S);
    }

    /** Tapa las esquinas de un rectángulo con un color para que se vea redondeado (para fotos y logos). */
    private static void corners(G g, int x0, int y0, int x1, int y1, int r, int c) {
        r = Math.min(r, Math.min((x1 - x0) / 2, (y1 - y0) / 2));
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int in = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            if (in <= 0) {
                continue;
            }
            g.fill(x0, y0 + i, x0 + in, y0 + i + 1, c);
            g.fill(x1 - in, y0 + i, x1, y0 + i + 1, c);
            g.fill(x0, y1 - i - 1, x0 + in, y1 - i, c);
            g.fill(x1 - in, y1 - i - 1, x1, y1 - i, c);
        }
    }

    /** Logo de la tienda: cuadrado redondeado con borde blanco. */
    private void logo(G g, JsonObject shop, int x, int y, int size, int under) {
        D.rr(g, x - 2, y - 2, x + size + 2, y + size + 2, size / 4 + 2, 0xFFFFFFFF);
        long id = Tiendas.lng(shop, "logo");
        if (id != 0) {
            photo(g, id, x, y, x + size, y + size, theme(shop));
            corners(g, x, y, x + size, y + size, size / 4, 0xFFFFFFFF);
        } else {
            D.rr(g, x, y, x + size, y + size, size / 4, theme(shop));
            String t = Tiendas.str(shop, "title");
            String ini = t.isEmpty() ? "?" : t.substring(0, 1).toUpperCase(Locale.ROOT);
            float sc = size / 14F;
            text(g, ini, x + size / 2F - font().width(ini) * sc / 2F, y + size / 2F - 4 * sc, 0xFFFFFFFF, sc);
        }
        corners(g, x - 2, y - 2, x + size + 2, y + size + 2, size / 4 + 2, under);
    }

    /** Un "+" grueso centrado en (cx, cy). */
    private static void plus(G g, int cx, int cy, int size, int color) {
        int t = Math.max(2, size / 4), h = size / 2;
        g.fill(cx - h, cy - t / 2, cx + h, cy - t / 2 + t, color);
        g.fill(cx - t / 2, cy - h, cx - t / 2 + t, cy + h, color);
    }

    /** Cinco estrellas (llenas hasta {@code value}). Devuelve el ancho. */
    private int stars(G g, int x, int y, float value, int size) {
        for (int i = 0; i < 5; i++) {
            D.icon(g, D.STAR, x + i * (size + 1), y, size, value >= i + 0.5F ? GOLD : D.alpha(s.sub(), 0.45F));
        }
        return 5 * (size + 1);
    }

    /** Un objeto de Minecraft a escala, con su cantidad abajo a la derecha. */
    private void item(G g, String id, int n, float x, float y, float sc) {
        ItemStack st = Tiendas.stack(id);
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.renderItem(st, 0, 0);
        g.pop();
        if (n > 1) {
            String c = n > 999 ? "999+" : String.valueOf(n);
            float ts = Math.max(0.5F, sc * 0.55F);
            g.push();
            g.translate(0, 0, 200);
            text(g, c, x + 16 * sc - font().width(c) * ts + 1, y + 16 * sc - 7 * ts, 0xFFFFFFFF, ts);
            g.pop();
        }
    }

    private String itemName(String id) {
        return Tiendas.stack(id).getHoverName().getString();
    }

    private boolean pill(G g, int x0, int y0, int x1, int y1, Component t, int color, int mx, int my, int top, int bottom, Runnable run) {
        boolean h = s.in(mx, my, x0, Math.max(y0, top), x1, Math.min(y1, bottom));
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2, h ? D.mix(color, 0xFFFFFFFF, 0.15F) : color);
        float sc = Math.min(0.75F, (x1 - x0 - 6) / (float) Math.max(1, font().width(t)));
        textC(g, t, (x0 + x1) / 2F - font().width(t) * sc / 2F, (y0 + y1) / 2F - 4 * sc, 0xFFFFFFFF, sc);
        hitIn(x0, y0, x1, y1, top, bottom, run);
        return h;
    }

    /** Encabezado propio de Shopcraft: logo de la app, título y un botón a la derecha. */
    private int brandHeader(G g, int mx, int my) {
        int y = s.cy0;
        g.fill(s.dx0, y, s.dx1, y + 20, s.bg());
        D.app(g, D.APP_SHOP, s.dx0 + 5, y + 4, 12);
        textC(g, Component.literal("Shopcraft").withStyle(ChatFormatting.BOLD), s.dx0 + 20, y + 6, s.fg(), 1F);
        // "Mi tienda"
        Component mine = Component.translatable(Tiendas.hasMine() ? "celular.shop.my_shop" : "celular.shop.open_shop");
        float sc = 0.6F;
        int bw = (int) (font().width(mine) * sc) + 10;
        int bx1 = s.dx1 - 4, bx0 = bx1 - bw;
        if (bx0 > s.dx0 + 20 + font().width("Shopcraft") + 2) {
            pill(g, bx0, y + 4, bx1, y + 16, mine, BRAND, mx, my, y, y + 20, this::openMine);
        } else {
            boolean h = s.in(mx, my, s.dx1 - 18, y + 2, s.dx1 - 2, y + 18);
            D.icon(g, D.USER, s.dx1 - 16, y + 4, 12, h ? BRAND : s.fg());
            hit(s.dx1 - 18, y + 2, s.dx1 - 2, y + 18, this::openMine);
        }
        g.fill(s.dx0, y + 20, s.dx1, y + 21, s.line());
        return y + 21;
    }

    /** Encabezado con flecha atrás y título. */
    private int backHeader(G g, Component title, int mx, int my) {
        int y = s.cy0;
        g.fill(s.dx0, y, s.dx1, y + 18, s.bg());
        boolean h = s.in(mx, my, s.dx0 + 2, y + 2, s.dx0 + 16, y + 16);
        D.icon(g, D.BACK, s.dx0 + 3, y + 3, 12, h ? BRAND : s.fg());
        hit(s.dx0, y, s.dx0 + 18, y + 18, this::back);
        D.fit(g, font(), title.getString(), s.dx0 + 18, y + 5, 1F, 0.6F, W() - 22, s.fg(), false, false);
        g.fill(s.dx0, y + 18, s.dx1, y + 19, s.line());
        return y + 19;
    }

    // ================================================================== inicio: todas las tiendas

    private List<JsonObject> visibleShops() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<JsonObject> out = new ArrayList<>();
        for (JsonObject o : Tiendas.list) {
            if (filterCat >= 0 && Tiendas.num(o, "cat", 0) != filterCat) {
                continue;
            }
            if (!q.isEmpty()) {
                String hay = (Tiendas.str(o, "title") + " " + Tiendas.str(o, "slogan") + " " + Tiendas.str(o, "ownerName") + " "
                        + Tiendas.str(o, "search")).toLowerCase(Locale.ROOT);
                if (!hay.contains(q) && !matchesItemName(o, q)) {
                    continue;
                }
            }
            out.add(o);
        }
        out.sort(Comparator.comparing((JsonObject o) -> !Tiendas.bool(o, "open", true))
                .thenComparing(o -> -score(o))
                .thenComparing(o -> -Tiendas.lng(o, "updated")));
        return out;
    }

    /** Busca también por el nombre de los objetos en el idioma del juego ("pan", "espada"...). */
    private boolean matchesItemName(JsonObject o, String q) {
        for (JsonElement e : Tiendas.arr(o, "items")) {
            if (itemName(e.getAsString()).toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    private static double score(JsonObject o) {
        int n = Tiendas.num(o, "reviews", 0);
        float st = Tiendas.flt(o, "stars");
        return (n > 0 ? st : 3.0) + Math.min(n, 10) * 0.05;
    }

    private void drawHome(G g, int mx, int my) {
        int top = brandHeader(g, mx, my);
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4;
        // buscador
        int sy = top + 4;
        D.rr(g, x0, sy, x1, sy + 14, 7, s.card());
        D.icon(g, D.SEARCH, x0 + 4, sy + 3, 8, s.sub());
        if (!"query".equals(editing)) {
            String q = query.isEmpty() ? Component.translatable("celular.shop.search").getString() : query;
            line(g, q, x0 + 15, sy + 4, x1 - x0 - 30, query.isEmpty() ? s.sub() : s.fg(), 0.7F);
        }
        if (!query.isEmpty()) {
            D.icon(g, D.CLOSE, x1 - 12, sy + 3, 8, s.sub());
            hit(x1 - 14, sy, x1, sy + 14, () -> query = "");
        }
        hit(x0, sy, x1 - 14, sy + 14, () -> startEditing("query", query, 40, x0 + 15, sy + 3, x1 - x0 - 30));
        // categorías
        int cy = sy + 18;
        drawChips(g, cy, mx, my);
        top = cy + 18;
        int bottom = s.cy1;
        if (!Tiendas.listLoaded) {
            spinner(g, (s.dx0 + s.dx1) / 2, (top + bottom) / 2, s.fg());
            return;
        }
        List<JsonObject> shops = visibleShops();
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top - homeScroll.off() + 2;
        int start = y;
        // mi tienda (o invitación a crear una)
        y += drawMineCard(g, y, mx, my, top, bottom) + 4;
        if (shops.isEmpty()) {
            Component c = Component.translatable(Tiendas.list.isEmpty() ? "celular.shop.empty" : "celular.shop.no_results");
            int h = wrap(g, c.getString(), x0 + 4, y + 18, x1 - x0 - 8, s.sub(), 0.75F, false);
            D.icon(g, D.SEARCH, (s.dx0 + s.dx1) / 2 - 8, y + 2, 16, D.alpha(s.sub(), 0.6F));
            wrapCentered(g, c.getString(), y + 22, x1 - x0 - 8, s.sub(), 0.75F);
            y += 26 + h;
        } else {
            textC(g, Component.translatable("celular.shop.count", shops.size()).withStyle(ChatFormatting.BOLD), x0 + 2, y, s.sub(), 0.65F);
            y += 9;
            for (JsonObject o : shops) {
                int h = cardHeight();
                if (y + h > top && y < bottom) {
                    drawCard(g, o, x0, y, x1, mx, my, top, bottom);
                }
                y += h + 5;
            }
        }
        g.noScissor();
        homeScroll.update(y - start + 6, bottom - top);
    }

    private void wrapCentered(G g, String t, int y, int w, int color, float sc) {
        List<FormattedCharSequence> lines = font().split(Component.literal(t), (int) (w / sc));
        for (FormattedCharSequence l : lines) {
            g.push();
            g.translate((s.dx0 + s.dx1) / 2F - font().width(l) * sc / 2F, y, 0);
            g.scale(sc, sc, 1);
            g.drawString(font(), l, 0, 0, color, false);
            g.pop();
            y += Math.round(10 * sc);
        }
    }

    private int chipWidth(int cat) {
        Component c = Component.translatable(cat < 0 ? "celular.shop.cat.all" : "celular.shop.cat." + cat);
        return (int) (font().width(c) * 0.6F) + (cat < 0 ? 10 : 20);
    }

    private void drawChips(G g, int y, int mx, int my) {
        int total = 0;
        for (int c = -1; c < CAT_ICON.length; c++) {
            total += chipWidth(c) + 3;
        }
        int maxOff = Math.max(0, total - W() + 6);
        if (chipFollow) {
            int cx = 0;
            for (int c = -1; c < filterCat; c++) {
                cx += chipWidth(c) + 3;
            }
            int cw = chipWidth(filterCat);
            if (cx < chipOff) {
                chipOff = cx;
            } else if (cx + cw > chipOff + W() - 8) {
                chipOff = cx + cw - W() + 8;
            }
            chipFollow = false;
        }
        chipOff = Math.max(0, Math.min(maxOff, chipOff));
        g.scissor(s.dx0, y, s.dx1, y + 14);
        int x = s.dx0 + 4 - (int) chipOff;
        for (int c = -1; c < CAT_ICON.length; c++) {
            int w = chipWidth(c);
            boolean on = filterCat == c;
            boolean h = s.in(mx, my, x, y, x + w, y + 13);
            D.rr(g, x, y, x + w, y + 13, 6, on ? BRAND : h ? D.mix(s.card(), BRAND, 0.15F) : s.card());
            int tx = x + 5;
            if (c >= 0) {
                item(g, CAT_ICON[c], 1, x + 3, y + 1.5F, 0.6F);
                tx = x + 15;
            }
            textC(g, Component.translatable(c < 0 ? "celular.shop.cat.all" : "celular.shop.cat." + c), tx, y + 4, on ? 0xFFFFFFFF : s.fg(), 0.6F);
            int cat = c;
            hitIn(x, y, x + w, y + 13, s.cy0, s.cy1, () -> {
                if (!dragging) {
                    filterCat = cat;
                    homeScroll.reset();
                }
            });
            x += w + 3;
        }
        g.noScissor();
        // degradado al final si hay más categorías a la derecha
        if (chipOff < maxOff) {
            g.fillGradient(s.dx1 - 10, y, s.dx1, y + 13, D.alpha(s.bg(), 0F), s.bg());
        }
    }

    private int drawMineCard(G g, int y, int mx, int my, int top, int bottom) {
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, h = 26;
        boolean hv = s.in(mx, my, x0, Math.max(y, top), x1, Math.min(y + h, bottom));
        if (Tiendas.hasMine()) {
            JsonObject m = Tiendas.mine;
            D.rr(g, x0, y, x1, y + h, 8, hv ? D.mix(s.card(), theme(m), 0.12F) : s.card());
            logo(g, m, x0 + 5, y + 5, 16, hv ? D.mix(s.card(), theme(m), 0.12F) : s.card());
            textC(g, Component.translatable("celular.shop.your_shop"), x0 + 26, y + 5, s.sub(), 0.55F);
            line(g, Tiendas.str(m, "title"), x0 + 26, y + 13, x1 - x0 - 50, s.fg(), 0.8F);
            D.icon(g, D.NEXT, x1 - 14, y + 8, 10, s.sub());
            hitIn(x0, y, x1, y + h, top, bottom, () -> openShop(Tiendas.str(Tiendas.mine, "owner")));
        } else {
            D.rr(g, x0, y, x1, y + h, 8, hv ? D.mix(BRAND, 0xFFFFFFFF, 0.1F) : BRAND);
            D.circle(g, x0 + 12, y + 13, 7, 0x40FFFFFF);
            plus(g, x0 + 12, y + 13, 8, 0xFFFFFFFF);
            textC(g, Component.translatable("celular.shop.cta_title").withStyle(ChatFormatting.BOLD), x0 + 22, y + 5, 0xFFFFFFFF, 0.65F);
            line(g, Component.translatable("celular.shop.cta_sub").getString(), x0 + 22, y + 15, x1 - x0 - 26, 0xE0FFFFFF, 0.55F);
            hitIn(x0, y, x1, y + h, top, bottom, this::openMine);
        }
        return h;
    }

    private int cardHeight() {
        return 58;
    }

    private void drawCard(G g, JsonObject o, int x0, int y, int x1, int mx, int my, int top, int bottom) {
        int h = cardHeight(), th = theme(o);
        boolean hv = s.in(mx, my, x0, Math.max(y, top), x1, Math.min(y + h, bottom));
        int cardBg = hv ? D.mix(s.card(), th, 0.1F) : s.card();
        D.rr(g, x0, y, x1, y + h, 8, cardBg);
        // portada
        int ch = 24;
        photo(g, Tiendas.lng(o, "cover"), x0, y, x1, y + ch, th);
        corners(g, x0, y, x1, y + ch, 8, s.bg());
        g.fillGradient(x0, y + ch - 10, x1, y + ch, 0x00000000, 0x60000000);
        // abierta o cerrada
        boolean open = Tiendas.bool(o, "open", true);
        Component st = Component.translatable(open ? "celular.shop.open" : "celular.shop.closed");
        int sw = (int) (font().width(st) * 0.5F) + 9;
        D.rr(g, x1 - sw - 3, y + 3, x1 - 3, y + 11, 4, 0xB0000000);
        D.circle(g, x1 - sw + 1, y + 7, 2, open ? GREEN : RED);
        textC(g, st, x1 - sw + 5, y + 5, 0xFFFFFFFF, 0.5F);
        if (System.currentTimeMillis() - Tiendas.lng(o, "created") < 2 * 86_400_000L) {
            Component nw = Component.translatable("celular.shop.new");
            int nwW = (int) (font().width(nw) * 0.5F) + 6;
            D.rr(g, x0 + 3, y + 3, x0 + 3 + nwW, y + 11, 4, BRAND);
            textC(g, nw, x0 + 6, y + 5, 0xFFFFFFFF, 0.5F);
        }
        // los primeros productos, sobre la portada abajo a la derecha
        JsonArray items = Tiendas.arr(o, "items");
        int show = Math.min(items.size(), Math.max(1, (x1 - x0 - 40) / 12));
        show = Math.min(show, 4);
        if (show > 0) {
            int iw = show * 11 + 3;
            D.rr(g, x1 - 3 - iw, y + ch - 13, x1 - 3, y + ch - 1, 4, 0xA0000000);
            for (int i = 0; i < show; i++) {
                item(g, items.get(i).getAsString(), 1, x1 - iw + i * 11, y + ch - 12, 0.62F);
            }
        }
        // logo y nombre (a todo lo ancho)
        logo(g, o, x0 + 5, y + ch - 8, 18, cardBg);
        int tx = x0 + 27;
        line(g, Tiendas.str(o, "title"), tx, y + ch + 3, x1 - tx - 4, s.fg(), 0.8F);
        // estrellas
        int ry = y + ch + 13;
        int n = Tiendas.num(o, "reviews", 0);
        if (n > 0) {
            int sx = tx + stars(g, tx, ry, Tiendas.flt(o, "stars"), 6) + 2;
            line(g, String.format(Locale.ROOT, "%.1f (%d)", Tiendas.flt(o, "stars"), n), sx, ry + 1, x1 - sx - 4, s.sub(), 0.55F);
        } else {
            line(g, Component.translatable("celular.shop.no_reviews").getString(), tx, ry + 1, x1 - tx - 4, s.sub(), 0.55F);
        }
        // distancia y frase
        int d = Tiendas.distance(o);
        String sl = Tiendas.str(o, "slogan");
        if (sl.isEmpty()) {
            sl = Component.translatable("celular.shop.by", Tiendas.str(o, "ownerName")).getString();
        }
        int lx = x0 + 6;
        if (d >= 0) {
            D.icon(g, D.PIN, lx, y + h - 11, 7, RED);
            String ds = distText(d);
            text(g, ds, lx + 8, y + h - 9.5F, s.fg(), 0.55F);
            lx += 8 + (int) (font().width(ds) * 0.55F) + 3;
            text(g, "·", lx, y + h - 9.5F, s.sub(), 0.55F);
            lx += 4;
        }
        line(g, sl, lx, y + h - 9.5F, x1 - lx - 5, s.sub(), 0.55F);
        String owner = Tiendas.str(o, "owner");
        hitIn(x0, y, x1, y + h, top, bottom, () -> {
            if (!dragging) {
                openShop(owner);
            }
        });
    }

    private static String distText(int d) {
        return d >= 1000 ? String.format(Locale.ROOT, "%.1f km", d / 1000F) : d + " m";
    }

    // ================================================================== una tienda

    private void drawShop(G g, int mx, int my) {
        JsonObject o = Tiendas.shop;
        int top = s.cy0, bottom = s.cy1;
        if (o == null) {
            backHeader(g, Component.translatable("celular.app.shop"), mx, my);
            if (Tiendas.shopGone) {
                wrapCentered(g, Component.translatable("celular.shop.gone").getString(), (top + bottom) / 2 - 10, W() - 16, s.sub(), 0.75F);
            } else {
                spinner(g, (s.dx0 + s.dx1) / 2, (top + bottom) / 2, s.fg());
            }
            return;
        }
        int th = theme(o);
        int x0 = s.dx0, x1 = s.dx1;
        g.scissor(x0, top, x1, bottom);
        int y = top - shopScroll.off();
        int start = y;
        // portada grande
        int coverH = Math.max(46, W() * 9 / 20);
        photo(g, Tiendas.lng(o, "cover"), x0, y, x1, y + coverH, th);
        g.fillGradient(x0, y, x1, y + 14, 0x60000000, 0x00000000);
        y += coverH;
        // logo y nombre
        int ls = 30;
        logo(g, o, x0 + 6, y - ls / 2, ls, s.bg());
        boolean open = Tiendas.bool(o, "open", true);
        Component st = Component.translatable(open ? "celular.shop.open" : "celular.shop.closed");
        int sw = (int) (font().width(st) * 0.6F) + 12;
        D.rr(g, x1 - sw - 5, y + 3, x1 - 5, y + 13, 5, open ? D.alpha(GREEN, 0.18F) : D.alpha(RED, 0.18F));
        D.circle(g, x1 - sw, y + 8, 2, open ? GREEN : RED);
        textC(g, st, x1 - sw + 4, y + 5, open ? GREEN : RED, 0.6F);
        y += ls / 2 + 4;
        y += wrapBold(g, Tiendas.str(o, "title"), x0 + 6, y, W() - 12, s.fg()) + 1;
        // dueño
        UUID ownerId = uuid(Tiendas.str(o, "owner"));
        D.faceRound(g, ownerId, x0 + 6, y, 8, th);
        line(g, Component.translatable("celular.shop.by", Tiendas.str(o, "ownerName")).getString(), x0 + 17, y + 1, W() - 24, s.sub(), 0.65F);
        y += 11;
        // estrellas, vistas y distancia
        int n = Tiendas.num(o, "reviews", 0);
        int sx = x0 + 6;
        if (n > 0) {
            sx += stars(g, sx, y, Tiendas.flt(o, "stars"), 7) + 3;
            String t = String.format(Locale.ROOT, "%.1f · %s", Tiendas.flt(o, "stars"),
                    Component.translatable("celular.shop.reviews_n", n).getString());
            text(g, t, sx, y + 1, s.sub(), 0.6F);
        } else {
            textC(g, Component.translatable("celular.shop.no_reviews"), sx, y + 1, s.sub(), 0.6F);
        }
        y += 10;
        String sl = Tiendas.str(o, "slogan");
        if (!sl.isEmpty()) {
            y += wrap(g, sl, x0 + 6, y, W() - 12, s.fg(), 0.7F, true) + 3;
        }
        // botones
        boolean mine = Tiendas.bool(o, "mine", false);
        int bw = (W() - 16) / 2;
        boolean hasLoc = Tiendas.obj(o, "loc") != null;
        if (hasLoc) {
            pill(g, x0 + 6, y, x0 + 6 + bw, y + 14, Component.translatable("celular.shop.go_there"), BRAND, mx, my, top, bottom, () -> goThere(o));
        } else {
            D.rr(g, x0 + 6, y, x0 + 6 + bw, y + 14, 7, s.card());
            Component nl = Component.translatable("celular.shop.no_location");
            float sc = Math.min(0.6F, (bw - 6) / (float) font().width(nl));
            textC(g, nl, x0 + 6 + bw / 2F - font().width(nl) * sc / 2, y + 7 - 4 * sc, s.sub(), sc);
        }
        if (mine) {
            pill(g, x1 - 6 - bw, y, x1 - 6, y + 14, Component.translatable("celular.shop.edit"), s.fg() == 0xFFFFFFFF ? 0xFF3A3A3C : 0xFF1C1C1E,
                    mx, my, top, bottom, this::openMine);
        } else {
            JsonObject my0 = Tiendas.obj(o, "myReview");
            pill(g, x1 - 6 - bw, y, x1 - 6, y + 14, Component.translatable(my0 != null ? "celular.shop.edit_review" : "celular.shop.write_review"),
                    GOLD, mx, my, top, bottom, () -> {
                        JsonObject r = Tiendas.obj(Tiendas.shop, "myReview");
                        reviewStars = r != null ? Tiendas.num(r, "stars", 5) : 5;
                        reviewText = r != null ? Tiendas.str(r, "text") : "";
                        go(REVIEW);
                    });
        }
        y += 19;
        // pestañas
        y = drawTabs(g, y, mx, my, top, bottom);
        switch (tab) {
            case 1 -> y = drawInfo(g, o, y, mx, my, top, bottom);
            case 2 -> y = drawGallery(g, o, y, mx, my, top, bottom);
            case 3 -> y = drawReviews(g, o, y, mx, my, top, bottom);
            default -> y = drawProducts(g, o, y, mx, my, top, bottom);
        }
        g.noScissor();
        shopScroll.update(y - start + 8, bottom - top);
        // flecha atrás encima de la portada
        D.circle(g, x0 + 11, top + 10, 7, 0x90000000);
        D.icon(g, D.BACK, x0 + 5, top + 4, 12, 0xFFFFFFFF);
        hit(x0 + 2, top + 1, x0 + 20, top + 19, this::back);
    }

    /** Título en negritas (si es largo, en letra un poco más chica). Devuelve el alto. */
    private int wrapBold(G g, String t, int x, int y, int w, int color) {
        Component c = Component.literal(t).withStyle(ChatFormatting.BOLD);
        float sc = font().width(c) > w * 1.6F ? 0.8F : 1F;
        List<FormattedCharSequence> lines = font().split(c, (int) (w / sc));
        int lh = Math.round(10 * sc);
        for (int i = 0; i < lines.size(); i++) {
            g.push();
            g.translate(x, y + i * lh, 0);
            g.scale(sc, sc, 1);
            g.drawString(font(), lines.get(i), 0, 0, color, false);
            g.pop();
        }
        return lines.size() * lh;
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }

    private int drawTabs(G g, int y, int mx, int my, int top, int bottom) {
        String[] keys = {"celular.shop.tab.products", "celular.shop.tab.info", "celular.shop.tab.photos", "celular.shop.tab.reviews"};
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4;
        D.rr(g, x0, y, x1, y + 14, 7, s.card());
        int w = (x1 - x0) / 4;
        float k = Anim.ease(this, tab, 16F);
        D.rr(g, x0 + 1 + Math.round(k * w), y + 1, x0 + Math.round(k * w) + w - 1, y + 13, 6, s.bg());
        for (int i = 0; i < 4; i++) {
            Component c = Component.translatable(keys[i]);
            float sc = Math.min(0.6F, (w - 4) / (float) font().width(c));
            int cx = x0 + i * w + w / 2;
            textC(g, c, cx - font().width(c) * sc / 2F, y + 7 - 4 * sc, tab == i ? s.fg() : s.sub(), sc);
            int t = i;
            hitIn(x0 + i * w, y, x0 + (i + 1) * w, y + 14, top, bottom, () -> tab = t);
        }
        return y + 18;
    }

    private int drawProducts(G g, JsonObject o, int y, int mx, int my, int top, int bottom) {
        JsonArray prods = Tiendas.arr(o, "products");
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4;
        if (prods.isEmpty()) {
            wrapCentered(g, Component.translatable("celular.shop.no_products").getString(), y + 8, W() - 20, s.sub(), 0.7F);
            return y + 30;
        }
        textC(g, Component.translatable("celular.shop.trade_hint"), x0 + 2, y, s.sub(), 0.55F);
        y += 9;
        for (JsonElement e : prods) {
            JsonObject p = e.getAsJsonObject();
            String note = Tiendas.str(p, "note");
            int h = note.isEmpty() ? 31 : 39;
            if (y + h > top && y < bottom) {
                drawProductRow(g, p, x0, y, x1, h, note);
            }
            y += h + 3;
        }
        return y;
    }

    private void drawProductRow(G g, JsonObject p, int x0, int y, int x1, int h, String note) {
        boolean out = Tiendas.bool(p, "out", false);
        D.rr(g, x0, y, x1, y + h, 6, s.card());
        String it = Tiendas.str(p, "item"), pr = Tiendas.str(p, "price");
        int n = Tiendas.num(p, "n", 1), pn = Tiendas.num(p, "pn", 1);
        // lo que se vende: el objeto, su nombre a todo lo ancho y cuántos
        item(g, it, 1, x0 + 4, y + 4, 1F);
        int tx = x0 + 23;
        line(g, itemName(it), tx, y + 5, x1 - tx - 4, s.fg(), 0.65F);
        text(g, "x" + n, tx, y + 14, s.sub(), 0.6F);
        // lo que pide a cambio: una pastilla dorada a la derecha
        String pc = "x" + pn;
        int pcw = (int) (font().width(pc) * 0.6F);
        int pw = 8 + 13 + 2 + pcw + 5;
        int px = x1 - 4 - pw, py = y + 13;
        D.rr(g, px, py, x1 - 4, py + 15, 6, D.alpha(GOLD, 0.2F));
        D.icon(g, D.SWITCH, px + 3, py + 4, 7, D.mix(s.sub(), GOLD, 0.5F));
        item(g, pr, 1, px + 10, py + 1.5F, 0.78F);
        text(g, pc, px + 25, py + 5, s.fg(), 0.6F);
        // el nombre de lo que pide (si cabe entre "xN" y la pastilla)
        int nx = tx + (int) (font().width("x" + n) * 0.6F) + 4;
        if (px - nx > 16) {
            line(g, "⇄ " + itemName(pr), nx, y + 14.5F, px - nx - 3, D.mix(s.sub(), GOLD, 0.35F), 0.5F);
        }
        if (!note.isEmpty()) {
            line(g, "“" + note + "”", x0 + 5, y + 31, x1 - x0 - 10, D.mix(s.sub(), BRAND, 0.5F), 0.55F);
        }
        if (out) {
            D.rr(g, x0, y, x1, y + h, 6, D.alpha(s.bg(), 0.55F));
            Component c = Component.translatable("celular.shop.sold_out");
            int cw = (int) (font().width(c) * 0.6F) + 8;
            D.rr(g, x0 + 4, y + h / 2 - 5, x0 + 4 + cw, y + h / 2 + 5, 5, RED);
            textC(g, c, x0 + 8, y + h / 2F - 2.4F, 0xFFFFFFFF, 0.6F);
        }
    }

    private int drawInfo(G g, JsonObject o, int y, int mx, int my, int top, int bottom) {
        int x0 = s.dx0 + 6, w = W() - 12;
        String desc = Tiendas.str(o, "desc"), guide = Tiendas.str(o, "guide");
        if (!desc.isEmpty()) {
            textC(g, Component.translatable("celular.shop.about").withStyle(ChatFormatting.BOLD), x0, y, s.fg(), 0.7F);
            y += 10;
            y += wrap(g, desc, x0, y, w, s.fg(), 0.65F, true) + 6;
        }
        if (!guide.isEmpty()) {
            int gh = wrap(g, guide, x0 + 6, y + 14, w - 12, s.fg(), 0.65F, false);
            D.rr(g, x0 - 2, y, x0 + w + 2, y + gh + 20, 6, D.alpha(theme(o), 0.14F));
            D.icon(g, D.NAV, x0 + 3, y + 3, 9, theme(o));
            textC(g, Component.translatable("celular.shop.guide").withStyle(ChatFormatting.BOLD), x0 + 15, y + 4, s.fg(), 0.7F);
            wrap(g, guide, x0 + 6, y + 14, w - 12, s.fg(), 0.65F, true);
            y += gh + 26;
        }
        JsonObject loc = Tiendas.obj(o, "loc");
        if (loc != null) {
            D.icon(g, D.PIN, x0, y, 9, RED);
            String coords = String.format(Locale.ROOT, "%d, %d, %d", Tiendas.num(loc, "x", 0), Tiendas.num(loc, "y", 0), Tiendas.num(loc, "z", 0));
            text(g, coords, x0 + 12, y + 1, s.fg(), 0.65F);
            int d = Tiendas.distance(o);
            String where = d >= 0 ? Component.translatable("celular.shop.away", distText(d)).getString()
                    : Component.translatable("celular.shop.other_dim", dimName(Tiendas.str(loc, "dim"))).getString();
            line(g, where, x0 + 12, y + 9, w - 14, s.sub(), 0.55F);
            y += 20;
        }
        text(g, Component.translatable("celular.shop.views", Tiendas.num(o, "views", 0)).getString(), x0, y, s.sub(), 0.55F);
        y += 9;
        if (desc.isEmpty() && guide.isEmpty() && loc == null) {
            wrapCentered(g, Component.translatable("celular.shop.no_info").getString(), y + 6, W() - 20, s.sub(), 0.7F);
            y += 24;
        }
        // operadores: borrar la tienda de otro
        if (Tiendas.bool(o, "canDelete", false) && !Tiendas.bool(o, "mine", false)) {
            y += 6;
            String owner = Tiendas.str(o, "owner");
            pill(g, x0, y, x0 + w, y + 13, Component.translatable(confirmDeleteShop ? "celular.shop.delete_sure" : "celular.shop.admin_delete"), RED,
                    mx, my, top, bottom, () -> {
                        if (confirmDeleteShop) {
                            Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.DELETE, owner, 0));
                            confirmDeleteShop = false;
                            back();
                        } else {
                            confirmDeleteShop = true;
                        }
                    });
            y += 17;
        }
        return y;
    }

    private static String dimName(String d) {
        return switch (d) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> d;
        };
    }

    private int drawGallery(G g, JsonObject o, int y, int mx, int my, int top, int bottom) {
        JsonArray gal = Tiendas.arr(o, "gallery");
        if (gal.isEmpty()) {
            wrapCentered(g, Component.translatable("celular.shop.no_photos").getString(), y + 8, W() - 20, s.sub(), 0.7F);
            return y + 30;
        }
        int x0 = s.dx0 + 4, gap = 3, cell = (W() - 8 - gap) / 2;
        for (int i = 0; i < gal.size(); i++) {
            int cx = x0 + (i % 2) * (cell + gap), cy = y + (i / 2) * (cell + gap);
            long id = gal.get(i).getAsLong();
            if (cy + cell > top && cy < bottom) {
                photo(g, id, cx, cy, cx + cell, cy + cell, theme(o));
                corners(g, cx, cy, cx + cell, cy + cell, 6, s.bg());
            }
            int idx = i;
            hitIn(cx, cy, cx + cell, cy + cell, top, bottom, () -> {
                if (!dragging) {
                    bigList.clear();
                    for (JsonElement e : Tiendas.arr(Tiendas.shop, "gallery")) {
                        bigList.add(e.getAsLong());
                    }
                    bigIndex = idx;
                    go(BIG);
                }
            });
        }
        return y + ((gal.size() + 1) / 2) * (cell + gap) + 4;
    }

    private int drawReviews(G g, JsonObject o, int y, int mx, int my, int top, int bottom) {
        int x0 = s.dx0 + 6, w = W() - 12;
        int n = Tiendas.num(o, "reviews", 0);
        if (n == 0) {
            wrapCentered(g, Component.translatable("celular.shop.no_reviews_long").getString(), y + 8, W() - 20, s.sub(), 0.7F);
            return y + 30;
        }
        // promedio grande
        float avg = Tiendas.flt(o, "stars");
        String big = String.format(Locale.ROOT, "%.1f", avg);
        text(g, big, x0, y, s.fg(), 2F);
        int bx = x0 + (int) (font().width(big) * 2F) + 6;
        stars(g, bx, y + 2, avg, 8);
        text(g, Component.translatable("celular.shop.reviews_n", n).getString(), bx, y + 12, s.sub(), 0.6F);
        y += 22;
        for (JsonElement e : Tiendas.arr(o, "reviewList")) {
            JsonObject r = e.getAsJsonObject();
            String t = Tiendas.str(r, "text");
            int th = wrap(g, t, x0 + 4, 0, w - 8, s.fg(), 0.62F, false);
            int h = 18 + th + (t.isEmpty() ? 0 : 3);
            if (y + h > top && y < bottom) {
                D.rr(g, x0 - 2, y, x0 + w + 2, y + h, 6, s.card());
                D.faceRound(g, uuid(Tiendas.str(r, "who")), x0 + 3, y + 4, 9, s.card());
                line(g, Tiendas.str(r, "name"), x0 + 16, y + 4, w - 60, s.fg(), 0.65F);
                stars(g, x0 + w - 33, y + 4, Tiendas.num(r, "stars", 0), 5);
                textC(g, D.ago(Tiendas.lng(r, "time")), x0 + 16, y + 11, s.sub(), 0.5F);
                wrap(g, t, x0 + 4, y + 17, w - 8, s.fg(), 0.62F, true);
            }
            y += h + 3;
        }
        return y;
    }

    private void goThere(JsonObject o) {
        JsonObject loc = Tiendas.obj(o, "loc");
        if (loc == null) {
            return;
        }
        CompassApp.addPlace(Tiendas.str(o, "title"), Tiendas.num(loc, "x", 0) + 0.5, Tiendas.num(loc, "y", 0),
                Tiendas.num(loc, "z", 0) + 0.5, Tiendas.str(loc, "dim"));
        PhoneHud.toast(D.APP_SHOP, "celular.app.shop", Component.translatable("celular.shop.compass_set", Tiendas.str(o, "title")));
        s.switchTo("compass");
    }

    // ================================================================== foto en grande

    private void drawBig(G g, int mx, int my) {
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, 0xFF000000);
        int top = s.cy0;
        boolean hb = s.in(mx, my, s.dx0 + 2, top + 2, s.dx0 + 16, top + 16);
        D.icon(g, D.BACK, s.dx0 + 3, top + 3, 12, hb ? BRAND : 0xFFFFFFFF);
        hit(s.dx0, top, s.dx0 + 18, top + 18, this::back);
        if (bigList.isEmpty()) {
            return;
        }
        bigIndex = Math.floorMod(bigIndex, bigList.size());
        int w = W(), y0 = (s.cy0 + s.cy1) / 2 - w / 2;
        photo(g, bigList.get(bigIndex), s.dx0, y0, s.dx1, y0 + w, BRAND);
        String c = (bigIndex + 1) + " / " + bigList.size();
        text(g, c, (s.dx0 + s.dx1) / 2F - font().width(c) * 0.35F, y0 + w + 6, 0xFFFFFFFF, 0.7F);
        if (bigList.size() > 1) {
            D.icon(g, D.PREV, s.dx0 + 4, y0 + w + 3, 12, 0xFFFFFFFF);
            D.icon(g, D.NEXT, s.dx1 - 16, y0 + w + 3, 12, 0xFFFFFFFF);
            hit(s.dx0, y0 + w, s.dx0 + 22, y0 + w + 20, () -> bigIndex--);
            hit(s.dx1 - 22, y0 + w, s.dx1, y0 + w + 20, () -> bigIndex++);
            hit(s.dx0 + w / 2, y0, s.dx1, y0 + w, () -> bigIndex++);
            hit(s.dx0, y0, s.dx0 + w / 2, y0 + w, () -> bigIndex--);
        }
    }

    // ================================================================== reseña

    private void drawReview(G g, int mx, int my) {
        JsonObject o = Tiendas.shop;
        int top = backHeader(g, Component.translatable("celular.shop.write_review"), mx, my);
        if (o == null) {
            return;
        }
        int x0 = s.dx0 + 6, w = W() - 12, y = top + 8;
        logo(g, o, x0, y, 18, s.bg());
        line(g, Tiendas.str(o, "title"), x0 + 24, y + 5, w - 26, s.fg(), 0.85F);
        y += 28;
        textC(g, Component.translatable("celular.shop.how_was"), x0, y, s.sub(), 0.65F);
        y += 10;
        int size = Math.min(18, (w - 16) / 5);
        int sx = (s.dx0 + s.dx1) / 2 - (5 * (size + 3)) / 2;
        for (int i = 0; i < 5; i++) {
            int xx = sx + i * (size + 3);
            boolean h = s.in(mx, my, xx, y, xx + size, y + size);
            float k = Anim.ease("rv" + i, reviewStars > i ? 1F : 0F, 18F);
            D.icon(g, D.STAR, xx, y, size, D.mix(D.alpha(s.sub(), 0.4F), GOLD, Math.max(k, h ? 0.5F : 0F)));
            int v = i + 1;
            hit(xx, y, xx + size, y + size, () -> reviewStars = v);
        }
        y += size + 8;
        // texto
        D.rr(g, x0, y, x0 + w, y + 36, 6, s.card());
        if (!"review".equals(editing)) {
            if (reviewText.isEmpty()) {
                wrap(g, Component.translatable("celular.shop.review_hint").getString(), x0 + 4, y + 4, w - 8, s.sub(), 0.62F, true);
            } else {
                wrap(g, reviewText, x0 + 4, y + 4, w - 8, s.fg(), 0.62F, true);
            }
        }
        int ry = y;
        hit(x0, y, x0 + w, y + 36, () -> startEditing("review", reviewText, 160, x0 + 4, ry + 4, w - 8));
        y += 42;
        pill(g, x0, y, x0 + w, y + 15, Component.translatable("celular.shop.send_review"), BRAND, mx, my, s.cy0, s.cy1, () -> {
            stopEditing(true);
            JsonObject r = new JsonObject();
            r.addProperty("owner", Tiendas.str(Tiendas.shop, "owner"));
            r.addProperty("stars", reviewStars);
            r.addProperty("text", reviewText);
            Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.REVIEW, r.toString(), reviewStars));
            back();
            tab = 3;
        });
        y += 20;
        if (Tiendas.obj(o, "myReview") != null) {
            pill(g, x0, y, x0 + w, y + 13, Component.translatable("celular.shop.delete_review"), 0xFF8E8E93, mx, my, s.cy0, s.cy1, () -> {
                Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.UNREVIEW, Tiendas.str(Tiendas.shop, "owner"), 0));
                back();
            });
        }
    }

    // ================================================================== mi tienda (crear y editar)

    /** Copia mi tienda al borrador la primera vez, y otra vez cuando el servidor confirma que se guardó. */
    private void syncDraft() {
        if (view != EDIT && view != PRODUCT && view != PICK && view != PHOTOS) {
            return;
        }
        if (!Tiendas.mineLoaded) {
            return;
        }
        boolean fresh = draft == null || savePending && Tiendas.mineVersion != seenMineVersion;
        if (fresh) {
            if (savePending && draft != null) {
                savePending = false;
                dirty = false;
            }
            JsonObject m = Tiendas.mine == null ? new JsonObject() : Tiendas.mine;
            draft = new JsonObject();
            for (String k : new String[]{"title", "slogan", "desc", "guide"}) {
                draft.addProperty(k, Tiendas.str(m, k));
            }
            draft.addProperty("cat", Tiendas.num(m, "cat", 0));
            draft.addProperty("color", Tiendas.num(m, "color", 0));
            draft.addProperty("open", Tiendas.bool(m, "open", true));
            draftProducts.clear();
            for (JsonElement e : Tiendas.arr(m, "products")) {
                draftProducts.add(e.getAsJsonObject().deepCopy());
            }
        }
        seenMineVersion = Tiendas.mineVersion;
    }

    private void save() {
        stopEditing(true);
        if (draft == null) {
            return;
        }
        if (Tiendas.str(draft, "title").isBlank()) {
            PhoneHud.toast(D.APP_SHOP, "celular.app.shop", Component.translatable("celular.shop.need_name"));
            return;
        }
        JsonObject out = draft.deepCopy();
        JsonArray prods = new JsonArray();
        for (JsonObject p : draftProducts) {
            prods.add(p);
        }
        out.add("products", prods);
        Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.SAVE, out.toString(), 0));
        savePending = true;
        seenMineVersion = Tiendas.mineVersion;
    }

    private void drawEdit(G g, int mx, int my) {
        boolean has = Tiendas.hasMine();
        int top = backHeader(g, Component.translatable(has ? "celular.shop.edit_title" : "celular.shop.create_title"), mx, my);
        if (!Tiendas.mineLoaded || draft == null) {
            spinner(g, (s.dx0 + s.dx1) / 2, (top + s.cy1) / 2, s.fg());
            return;
        }
        int bottom = s.cy1 - 22;
        int x0 = s.dx0 + 5, w = W() - 10;
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top + 4 - editScroll.off();
        int start = y;
        if (!has && draftProducts.isEmpty() && Tiendas.str(draft, "title").isEmpty()) {
            // presentación
            String intro = Component.translatable("celular.shop.intro").getString();
            int ih = wrap(g, intro, x0 + 6, 0, w - 12, s.fg(), 0.55F, false);
            D.rr(g, x0, y, x0 + w, y + ih + 28, 8, D.alpha(BRAND, 0.14F));
            D.app(g, D.APP_SHOP, x0 + 5, y + 5, 14);
            D.fit(g, font(), Component.translatable("celular.shop.intro_title").getString(), x0 + 23, y + 8, 0.7F, 0.5F, w - 27, s.fg(), false, false);
            wrap(g, intro, x0 + 6, y + 23, w - 12, s.fg(), 0.55F, true);
            y += ih + 34;
        }
        y = field(g, "title", "celular.shop.f.title", "celular.shop.f.title_hint", com.celular.tienda.Tiendas.L_TITLE, x0, y, w, mx, my, top, bottom, false);
        y = field(g, "slogan", "celular.shop.f.slogan", "celular.shop.f.slogan_hint", com.celular.tienda.Tiendas.L_SLOGAN, x0, y, w, mx, my, top, bottom, false);
        y = field(g, "desc", "celular.shop.f.desc", "celular.shop.f.desc_hint", com.celular.tienda.Tiendas.L_DESC, x0, y, w, mx, my, top, bottom, true);
        y = field(g, "guide", "celular.shop.f.guide", "celular.shop.f.guide_hint", com.celular.tienda.Tiendas.L_GUIDE, x0, y, w, mx, my, top, bottom, true);
        // categoría
        y = section(g, "celular.shop.f.cat", x0, y);
        int cols = 2, gap = 3, cw = (w - gap) / cols;
        for (int c = 0; c < CAT_ICON.length; c++) {
            int cx = x0 + (c % cols) * (cw + gap), cy = y + (c / cols) * 15;
            boolean on = Tiendas.num(draft, "cat", 0) == c;
            boolean h = s.in(mx, my, cx, Math.max(cy, top), cx + cw, Math.min(cy + 13, bottom));
            D.rr(g, cx, cy, cx + cw, cy + 13, 6, on ? BRAND : h ? D.mix(s.card(), BRAND, 0.15F) : s.card());
            item(g, CAT_ICON[c], 1, cx + 3, cy + 1.5F, 0.6F);
            line(g, Component.translatable("celular.shop.cat." + c).getString(), cx + 15, cy + 4, cw - 18, on ? 0xFFFFFFFF : s.fg(), 0.55F);
            int cat = c;
            hitIn(cx, cy, cx + cw, cy + 13, top, bottom, () -> {
                draft.addProperty("cat", cat);
                dirty = true;
            });
        }
        y += ((CAT_ICON.length + cols - 1) / cols) * 15 + 4;
        // color
        y = section(g, "celular.shop.f.color", x0, y);
        int dot = Math.min(12, (w - 7 * 3) / 8);
        for (int c = 0; c < COLORS.length; c++) {
            int cx = x0 + c * (dot + 3) + dot / 2, cy = y + dot / 2;
            boolean on = Tiendas.num(draft, "color", 0) == c;
            if (on) {
                D.circle(g, cx, cy, dot / 2 + 2, s.fg());
                D.circle(g, cx, cy, dot / 2 + 1, s.bg());
            }
            D.circle(g, cx, cy, dot / 2, COLORS[c]);
            int col = c;
            hitIn(cx - dot / 2, cy - dot / 2, cx + dot / 2, cy + dot / 2, top, bottom, () -> {
                draft.addProperty("color", col);
                dirty = true;
            });
        }
        y += dot + 8;
        // abierta
        D.rr(g, x0, y, x0 + w, y + 16, 6, s.card());
        textC(g, Component.translatable("celular.shop.f.open"), x0 + 5, y + 5, s.fg(), 0.65F);
        Anim.toggle(g, x0 + w - 24, y + 3, Tiendas.bool(draft, "open", true), "shop_open");
        hitIn(x0, y, x0 + w, y + 16, top, bottom, () -> {
            draft.addProperty("open", !Tiendas.bool(draft, "open", true));
            dirty = true;
        });
        y += 22;
        // fotos y ubicación (necesitan que la tienda ya exista)
        if (has) {
            y = drawEditPhotos(g, x0, y, w, mx, my, top, bottom);
            y = section(g, "celular.shop.f.location", x0, y);
            JsonObject loc = Tiendas.obj(Tiendas.mine, "loc");
            String where = loc == null ? Component.translatable("celular.shop.no_location").getString()
                    : String.format(Locale.ROOT, "%d, %d, %d · %s", Tiendas.num(loc, "x", 0), Tiendas.num(loc, "y", 0), Tiendas.num(loc, "z", 0),
                    dimName(Tiendas.str(loc, "dim")));
            D.icon(g, D.PIN, x0, y, 9, loc == null ? s.sub() : RED);
            line(g, where, x0 + 12, y + 2, w - 12, loc == null ? s.sub() : s.fg(), 0.6F);
            y += 12;
            pill(g, x0, y, x0 + w, y + 14, Component.translatable("celular.shop.set_here"), BRAND, mx, my, top, bottom,
                    () -> Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.HERE)));
            y += 20;
        } else {
            D.rr(g, x0, y, x0 + w, y + 22, 6, D.alpha(GOLD, 0.15F));
            wrap(g, Component.translatable("celular.shop.save_first").getString(), x0 + 5, y + 4, w - 10, s.fg(), 0.55F, true);
            y += 28;
        }
        // productos
        y = section(g, "celular.shop.f.products", x0, y);
        for (int i = 0; i < draftProducts.size(); i++) {
            JsonObject p = draftProducts.get(i);
            int h = 22;
            if (y + h > top && y < bottom) {
                boolean hv = s.in(mx, my, x0, Math.max(y, top), x0 + w, Math.min(y + h, bottom));
                D.rr(g, x0, y, x0 + w, y + h, 6, hv ? D.mix(s.card(), BRAND, 0.1F) : s.card());
                item(g, Tiendas.str(p, "item"), Tiendas.num(p, "n", 1), x0 + 3, y + 3, 1F);
                D.icon(g, D.SWITCH, x0 + 22, y + 7, 8, s.sub());
                item(g, Tiendas.str(p, "price"), Tiendas.num(p, "pn", 1), x0 + 33, y + 3, 1F);
                line(g, itemName(Tiendas.str(p, "item")), x0 + 53, y + 4, w - 70, s.fg(), 0.55F);
                String sub = Tiendas.bool(p, "out", false) ? Component.translatable("celular.shop.sold_out").getString() : Tiendas.str(p, "note");
                line(g, sub, x0 + 53, y + 12, w - 70, Tiendas.bool(p, "out", false) ? RED : s.sub(), 0.5F);
                D.icon(g, D.NEXT, x0 + w - 12, y + 6, 9, s.sub());
            }
            int idx = i;
            hitIn(x0, y, x0 + w, y + h, top, bottom, () -> {
                if (!dragging) {
                    product = draftProducts.get(idx).deepCopy();
                    productIndex = idx;
                    go(PRODUCT);
                }
            });
            y += h + 3;
        }
        if (draftProducts.size() < com.celular.tienda.Tiendas.MAX_PRODUCTS) {
            pill(g, x0, y, x0 + w, y + 14, Component.translatable("celular.shop.add_product"), D.mix(BRAND, 0xFF000000, 0.15F), mx, my, top, bottom,
                    () -> {
                        product = new JsonObject();
                        product.addProperty("n", 1);
                        product.addProperty("pn", 1);
                        product.addProperty("price", "minecraft:emerald");
                        productIndex = -1;
                        go(PRODUCT);
                    });
            y += 20;
        }
        // borrar tienda
        if (has) {
            y += 6;
            pill(g, x0, y, x0 + w, y + 13, Component.translatable(confirmDeleteShop ? "celular.shop.delete_sure" : "celular.shop.delete_shop"),
                    confirmDeleteShop ? RED : 0xFF8E8E93, mx, my, top, bottom, () -> {
                        if (confirmDeleteShop) {
                            Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.DELETE));
                            confirmDeleteShop = false;
                            draft = null;
                            back.clear();
                            view = HOME;
                        } else {
                            confirmDeleteShop = true;
                        }
                    });
            y += 18;
        }
        g.noScissor();
        editScroll.update(y - start + 6, bottom - top);
        // barra de guardar abajo
        int by = s.cy1 - 20;
        g.fill(s.dx0, by - 2, s.dx1, s.cy1, s.bg());
        g.fill(s.dx0, by - 2, s.dx1, by - 1, s.line());
        boolean busy = savePending;
        Component sv = Component.translatable(busy ? "celular.shop.saving" : has ? (dirty ? "celular.shop.save" : "celular.shop.saved_short")
                : "celular.shop.create");
        pill(g, x0, by + 1, x0 + w, by + 17, sv, dirty || !has ? BRAND : 0xFF8E8E93, mx, my, s.cy0, s.cy1, () -> {
            if (!savePending) {
                save();
            }
        });
    }

    private int section(G g, String key, int x0, int y) {
        textC(g, Component.translatable(key).withStyle(ChatFormatting.BOLD), x0 + 1, y, s.sub(), 0.6F);
        return y + 9;
    }

    private int field(G g, String key, String label, String hint, int max, int x0, int y, int w, int mx, int my, int top, int bottom, boolean multi) {
        y = section(g, label, x0, y);
        String v = Tiendas.str(draft, key);
        int th = multi && !v.isEmpty() ? Math.min(60, wrap(g, v, 0, 0, w - 8, 0, 0.62F, false)) : 7;
        int h = th + 8;
        boolean hv = s.in(mx, my, x0, Math.max(y, top), x0 + w, Math.min(y + h, bottom));
        D.rr(g, x0, y, x0 + w, y + h, 6, hv ? D.mix(s.card(), BRAND, 0.1F) : s.card());
        if (!key.equals(editing)) {
            if (v.isEmpty()) {
                line(g, Component.translatable(hint).getString(), x0 + 4, y + 4, w - 8, s.sub(), 0.62F);
            } else if (multi) {
                g.scissor(x0, Math.max(top, y), x0 + w, Math.max(Math.max(top, y), Math.min(bottom, y + h)));
                wrap(g, v, x0 + 4, y + 4, w - 8, s.fg(), 0.62F, true);
                g.noScissor();
            } else {
                line(g, v, x0 + 4, y + 4, w - 8, s.fg(), 0.62F);
            }
        }
        int fy = y;
        hitIn(x0, y, x0 + w, y + h, top, bottom, () -> {
            if (!dragging) {
                startEditing(key, Tiendas.str(draft, key), max, x0 + 4, fy + 3, w - 8);
            }
        });
        return y + h + 5;
    }

    private int drawEditPhotos(G g, int x0, int y, int w, int mx, int my, int top, int bottom) {
        JsonObject m = Tiendas.mine;
        y = section(g, "celular.shop.f.photos", x0, y);
        int th = theme(m);
        // portada y logo
        int coverH = 34;
        photo(g, Tiendas.lng(m, "cover"), x0, y, x0 + w, y + coverH, th);
        corners(g, x0, y, x0 + w, y + coverH, 6, s.bg());
        g.fillGradient(x0, y + coverH - 12, x0 + w, y + coverH, 0x00000000, 0x70000000);
        textC(g, Component.translatable("celular.shop.change_cover"), x0 + w - 4 - font().width(Component.translatable("celular.shop.change_cover")) * 0.55F,
                y + coverH - 8, 0xFFFFFFFF, 0.55F);
        hitIn(x0 + 26, y, x0 + w, y + coverH, top, bottom, () -> pickPhoto(1));
        logo(g, m, x0 + 5, y + coverH - 14, 18, s.bg());
        hitIn(x0 + 3, y + coverH - 16, x0 + 25, y + coverH + 6, top, bottom, () -> pickPhoto(0));
        y += coverH + 8;
        textC(g, Component.translatable("celular.shop.logo_hint"), x0 + 28, y - 6, s.sub(), 0.5F);
        y += 4;
        // galería
        JsonArray gal = Tiendas.arr(m, "gallery");
        int gap = 3, cell = (w - 3 * gap) / 4;
        int n = gal.size() + (gal.size() < com.celular.tienda.Tiendas.MAX_GALLERY ? 1 : 0);
        for (int i = 0; i < n; i++) {
            int cx = x0 + (i % 4) * (cell + gap), cy = y + (i / 4) * (cell + gap);
            if (i < gal.size()) {
                long id = gal.get(i).getAsLong();
                photo(g, id, cx, cy, cx + cell, cy + cell, th);
                corners(g, cx, cy, cx + cell, cy + cell, 4, s.bg());
                if (confirmPhoto == id) {
                    g.fill(cx, cy, cx + cell, cy + cell, 0xB0FF453A);
                    D.icon(g, D.TRASH, cx + cell / 2 - 5, cy + cell / 2 - 5, 10, 0xFFFFFFFF);
                }
                hitIn(cx, cy, cx + cell, cy + cell, top, bottom, () -> {
                    if (confirmPhoto == id) {
                        Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.DEL_PHOTO, "", id));
                        confirmPhoto = 0;
                    } else {
                        confirmPhoto = id;
                    }
                });
            } else {
                boolean h = s.in(mx, my, cx, Math.max(cy, top), cx + cell, Math.min(cy + cell, bottom));
                D.rr(g, cx, cy, cx + cell, cy + cell, 4, h ? D.mix(s.card(), BRAND, 0.2F) : s.card());
                plus(g, cx + cell / 2, cy + cell / 2, 8, BRAND);
                hitIn(cx, cy, cx + cell, cy + cell, top, bottom, () -> pickPhoto(2));
            }
        }
        y += ((n + 3) / 4) * (cell + gap);
        if (confirmPhoto != 0) {
            textC(g, Component.translatable("celular.shop.tap_again_delete"), x0, y, RED, 0.5F);
            y += 7;
        }
        if (uploadingAt != 0 && System.currentTimeMillis() - uploadingAt < 15000) {
            spinner(g, x0 + 6, y + 5, BRAND);
            textC(g, Component.translatable("celular.shop.uploading"), x0 + 16, y + 2, s.sub(), 0.55F);
            y += 12;
        }
        return y + 6;
    }

    private void pickPhoto(int slot) {
        if (dragging) {
            return;
        }
        photoSlot = slot;
        go(PHOTOS);
    }

    // ------------------------------------------------------------------ elegir foto de la galería

    private void drawPhotos(G g, int mx, int my) {
        String k = photoSlot == 0 ? "celular.shop.pick_logo" : photoSlot == 1 ? "celular.shop.pick_cover" : "celular.shop.pick_gallery";
        int top = backHeader(g, Component.translatable(k), mx, my);
        List<Path> photos = Photos.gallery();
        if (photos.isEmpty()) {
            D.icon(g, D.CAMERA, (s.dx0 + s.dx1) / 2 - 12, top + 26, 24, s.sub());
            wrapCentered(g, Component.translatable("celular.shop.no_gallery").getString(), top + 56, W() - 20, s.sub(), 0.7F);
            pill(g, s.dx0 + 14, top + 86, s.dx1 - 14, top + 100, Component.translatable("celular.gallery.open_camera"), BRAND, mx, my, s.cy0, s.cy1,
                    () -> s.openApp("camera"));
            return;
        }
        int bottom = s.cy1, gap = 2, cell = (W() - 2 * gap) / 3;
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top + 2 - photoScroll.off();
        for (int i = 0; i < photos.size(); i++) {
            int cx = s.dx0 + (i % 3) * (cell + gap), cy = y + (i / 3) * (cell + gap);
            if (cy + cell > top && cy < bottom) {
                ResourceLocation tex = Photos.local(photos.get(i));
                if (tex != null) {
                    g.blit(tex, cx, cy, cell, cell, 0, 0, Photos.SIZE, Photos.SIZE, Photos.SIZE, Photos.SIZE);
                } else {
                    g.fill(cx, cy, cx + cell, cy + cell, s.card());
                }
            }
            Path p = photos.get(i);
            hitIn(cx, cy, cx + cell, cy + cell, top, bottom, () -> {
                if (!dragging) {
                    upload(p, photoSlot);
                    back();
                }
            });
        }
        g.noScissor();
        photoScroll.update(((photos.size() + 2) / 3) * (cell + gap) + 4, bottom - top);
    }

    /** Sube una foto de la galería como logo, portada o a la galería de la tienda (en pedazos, como Instacraft). */
    static boolean upload(Path p, int slot) {
        BufferedImage img = Photos.read(p);
        if (img == null) {
            return false;
        }
        return uploadImage(img, slot);
    }

    static boolean uploadImage(BufferedImage img, int slot) {
        byte[] data = Photos.jpeg(img, 0.85F);
        if (data != null && data.length > CelularNet.MAX_PHOTO) {
            data = Photos.jpeg(img, 0.6F);
        }
        if (data == null || data.length > CelularNet.MAX_PHOTO) {
            return false;
        }
        int total = (data.length + CelularNet.CHUNK - 1) / CelularNet.CHUNK;
        int session = (int) (Math.random() * Integer.MAX_VALUE);
        for (int i = 0; i < total; i++) {
            int from = i * CelularNet.CHUNK, len = Math.min(CelularNet.CHUNK, data.length - from);
            byte[] part = new byte[len];
            System.arraycopy(data, from, part, 0, len);
            Net.toServer(new TiendaNet.Subir(session, i, total, slot, part));
        }
        ClientHooks.tap();
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            for (App a : ps.apps) {
                if (a instanceof ShopApp sa) {
                    sa.uploadingAt = System.currentTimeMillis();
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ un producto

    private void drawProduct(G g, int mx, int my) {
        int top = backHeader(g, Component.translatable(productIndex < 0 ? "celular.shop.new_product" : "celular.shop.edit_product"), mx, my);
        if (product == null) {
            return;
        }
        int bottom = s.cy1;
        int x0 = s.dx0 + 5, w = W() - 10;
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top + 6 - prodScroll.off(), start = y;
        y = slot(g, 0, "celular.shop.you_sell", "item", "n", x0, y, w, mx, my, top, bottom);
        // flecha del trueque
        D.icon(g, D.SWITCH, (s.dx0 + s.dx1) / 2 - 6, y - 1, 12, BRAND);
        y += 14;
        y = slot(g, 1, "celular.shop.you_ask", "price", "pn", x0, y, w, mx, my, top, bottom);
        // nota
        y = section(g, "celular.shop.f.note", x0, y);
        D.rr(g, x0, y, x0 + w, y + 15, 6, s.card());
        if (!"note".equals(editing)) {
            String nt = Tiendas.str(product, "note");
            line(g, nt.isEmpty() ? Component.translatable("celular.shop.f.note_hint").getString() : nt, x0 + 4, y + 4, w - 8,
                    nt.isEmpty() ? s.sub() : s.fg(), 0.62F);
        }
        int ny = y;
        hitIn(x0, y, x0 + w, y + 15, top, bottom, () -> startEditing("note", Tiendas.str(product, "note"), com.celular.tienda.Tiendas.L_NOTE,
                x0 + 4, ny + 3, w - 8));
        y += 20;
        // agotado
        D.rr(g, x0, y, x0 + w, y + 16, 6, s.card());
        textC(g, Component.translatable("celular.shop.f.out"), x0 + 5, y + 5, s.fg(), 0.62F);
        Anim.toggle(g, x0 + w - 24, y + 3, Tiendas.bool(product, "out", false), "shop_out");
        hitIn(x0, y, x0 + w, y + 16, top, bottom, () -> product.addProperty("out", !Tiendas.bool(product, "out", false)));
        y += 22;
        boolean ok = !Tiendas.str(product, "item").isEmpty() && !Tiendas.str(product, "price").isEmpty();
        pill(g, x0, y, x0 + w, y + 15, Component.translatable("celular.shop.done"), ok ? BRAND : 0xFF8E8E93, mx, my, top, bottom, () -> {
            stopEditing(true);
            if (!ok) {
                return;
            }
            if (productIndex >= 0 && productIndex < draftProducts.size()) {
                draftProducts.set(productIndex, product);
            } else {
                draftProducts.add(product);
            }
            dirty = true;
            back();
        });
        y += 20;
        if (productIndex >= 0) {
            pill(g, x0, y, x0 + w, y + 13, Component.translatable("celular.shop.remove_product"), RED, mx, my, top, bottom, () -> {
                if (productIndex < draftProducts.size()) {
                    draftProducts.remove(productIndex);
                    dirty = true;
                }
                back();
            });
            y += 18;
        }
        g.noScissor();
        prodScroll.update(y - start + 6, bottom - top);
    }

    /** Recuadro de un lado del trueque: el objeto (se toca para elegirlo) y, abajo, la cantidad con - y +. */
    private int slot(G g, int which, String label, String itemKey, String nKey, int x0, int y, int w, int mx, int my, int top, int bottom) {
        y = section(g, label, x0, y);
        int h = 44;
        D.rr(g, x0, y, x0 + w, y + h, 7, s.card());
        String id = Tiendas.str(product, itemKey);
        boolean hv = s.in(mx, my, x0, Math.max(y, top), x0 + w, Math.min(y + 24, bottom));
        D.rr(g, x0 + 3, y + 3, x0 + 23, y + 23, 5, hv ? D.mix(s.bg(), BRAND, 0.2F) : s.bg());
        if (id.isEmpty()) {
            plus(g, x0 + 13, y + 13, 8, BRAND);
            line(g, Component.translatable("celular.shop.choose_item").getString(), x0 + 27, y + 9, w - 31, BRAND, 0.62F);
        } else {
            item(g, id, 1, x0 + 5, y + 5, 1F);
            line(g, itemName(id), x0 + 27, y + 6, w - 31, s.fg(), 0.62F);
            textC(g, Component.translatable("celular.shop.tap_change"), x0 + 27, y + 15, s.sub(), 0.5F);
        }
        hitIn(x0, y, x0 + w, y + 24, top, bottom, () -> {
            if (!dragging) {
                pickFor = which;
                go(PICK);
            }
        });
        // cantidad
        int cy = y + 26;
        g.fill(x0 + 4, cy - 1, x0 + w - 4, cy, s.line());
        textC(g, Component.translatable("celular.shop.amount"), x0 + 5, cy + 5, s.sub(), 0.55F);
        int n = Tiendas.num(product, nKey, 1);
        int bx = x0 + w - 48;
        boolean hm = s.in(mx, my, bx, cy + 1, bx + 14, cy + 16), hp = s.in(mx, my, bx + 32, cy + 1, bx + 46, cy + 16);
        D.circle(g, bx + 7, cy + 8, 6, hm ? BRAND : s.bg());
        g.fill(bx + 4, cy + 7, bx + 10, cy + 9, hm ? 0xFFFFFFFF : s.fg());
        D.circle(g, bx + 39, cy + 8, 6, hp ? BRAND : s.bg());
        plus(g, bx + 39, cy + 8, 6, hp ? 0xFFFFFFFF : s.fg());
        String ns = String.valueOf(n);
        if (!nKey.equals(editing)) {
            float sc = Math.min(0.8F, 16F / Math.max(1, font().width(ns)));
            text(g, ns, bx + 23 - font().width(ns) * sc / 2, cy + 5, s.fg(), sc);
        }
        hitIn(bx, cy, bx + 15, cy + 16, top, bottom, () -> product.addProperty(nKey, Math.max(1, n - (Minecraft.getInstance().options.keyShift.isDown() ? 10 : 1))));
        hitIn(bx + 31, cy, bx + 46, cy + 16, top, bottom, () -> product.addProperty(nKey, Math.min(9999, n + (Minecraft.getInstance().options.keyShift.isDown() ? 10 : 1))));
        hitIn(bx + 15, cy, bx + 31, cy + 16, top, bottom, () -> startEditing(nKey, String.valueOf(n), 4, bx + 15, cy + 4, 16));
        return y + h + 4;
    }

    // ------------------------------------------------------------------ elegir un objeto

    private List<Item> searchItems(String q) {
        String key = q.trim().toLowerCase(Locale.ROOT);
        if (key.equals(pickResultsFor)) {
            return pickResults;
        }
        pickResultsFor = key;
        Set<Item> out = new LinkedHashSet<>();
        Minecraft mc = Minecraft.getInstance();
        // primero lo que traigo en el inventario
        if (key.isEmpty() && mc.player != null) {
            for (ItemStack st : com.celular.plat.Plat.mainAndOffhand(mc.player.getInventory())) {
                if (!st.isEmpty()) {
                    out.add(st.getItem());
                }
            }
            for (String c : new String[]{"minecraft:emerald", "minecraft:diamond", "minecraft:gold_ingot", "minecraft:iron_ingot"}) {
                out.add(Tiendas.stack(c).getItem());
            }
        }
        if (!key.isEmpty()) {
            for (Item it : ForgeRegistries.ITEMS.getValues()) {
                if (it == Items.AIR || out.size() >= 160) {
                    continue;
                }
                String id = Tiendas.itemId(it);
                String name = new ItemStack(it).getHoverName().getString().toLowerCase(Locale.ROOT);
                if (name.contains(key) || id.contains(key)) {
                    out.add(it);
                }
            }
        }
        pickResults = new ArrayList<>(out);
        return pickResults;
    }

    private void drawPick(G g, int mx, int my) {
        int top = backHeader(g, Component.translatable(pickFor == 0 ? "celular.shop.you_sell" : "celular.shop.you_ask"), mx, my);
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4;
        int sy = top + 4;
        D.rr(g, x0, sy, x1, sy + 14, 7, s.card());
        D.icon(g, D.SEARCH, x0 + 4, sy + 3, 8, s.sub());
        if (!"pick".equals(editing)) {
            String q = pickQuery.isEmpty() ? Component.translatable("celular.shop.search_item").getString() : pickQuery;
            line(g, q, x0 + 15, sy + 4, x1 - x0 - 20, pickQuery.isEmpty() ? s.sub() : s.fg(), 0.7F);
        }
        hit(x0, sy, x1, sy + 14, () -> startEditing("pick", pickQuery, 30, x0 + 15, sy + 3, x1 - x0 - 20));
        int ty = sy + 18;
        String q = "pick".equals(editing) ? s.boxValue() : pickQuery;
        textC(g, Component.translatable(q.isBlank() ? "celular.shop.your_inventory" : "celular.shop.results"), x0 + 1, ty, s.sub(), 0.55F);
        top = ty + 9;
        List<Item> items = searchItems(q);
        int bottom = s.cy1, cell = 20, cols = Math.max(1, (x1 - x0) / cell);
        int pad = (x1 - x0 - cols * cell) / 2;
        g.scissor(s.dx0, top, s.dx1, bottom);
        int y = top - pickScroll.off();
        Item hover = null;
        for (int i = 0; i < items.size(); i++) {
            int cx = x0 + pad + (i % cols) * cell, cy = y + (i / cols) * cell;
            if (cy + cell > top && cy < bottom) {
                boolean h = s.in(mx, my, cx, Math.max(cy, top), cx + cell, Math.min(cy + cell, bottom));
                D.rr(g, cx + 1, cy + 1, cx + cell - 1, cy + cell - 1, 4, h ? D.mix(s.card(), BRAND, 0.3F) : s.card());
                g.renderItem(new ItemStack(items.get(i)), cx + 2, cy + 2);
                if (h) {
                    hover = items.get(i);
                }
            }
            Item it = items.get(i);
            hitIn(cx, cy, cx + cell, cy + cell, top, bottom, () -> {
                if (!dragging) {
                    product.addProperty(pickFor == 0 ? "item" : "price", Tiendas.itemId(it));
                    stopEditing(false);
                    back();
                }
            });
        }
        g.noScissor();
        pickScroll.update(((items.size() + cols - 1) / cols) * cell + 4, bottom - top);
        if (items.isEmpty()) {
            wrapCentered(g, Component.translatable("celular.shop.no_items").getString(), top + 14, W() - 20, s.sub(), 0.7F);
        }
        if (hover != null) {
            String name = new ItemStack(hover).getHoverName().getString();
            int tw = (int) (font().width(name) * 0.6F) + 8;
            int tx = Math.max(s.dx0 + 2, Math.min(s.dx1 - 2 - tw, mx - tw / 2));
            g.push();
            g.translate(0, 0, 300);
            D.rr(g, tx, my - 14, tx + tw, my - 4, 4, 0xE0000000);
            text(g, name, tx + 4, my - 12, 0xFFFFFFFF, 0.6F);
            g.pop();
        }
    }

    // ================================================================== escribir textos

    private EditBox box;
    private int boxMax;

    private void startEditing(String key, String value, int max, int x, int y, int w) {
        stopEditing(true);
        editing = key;
        boxMax = max;
        box = s.box(x, y, w, 10, "celular.shop.type", max);
        box.setValue(value == null ? "" : value);
        if ("query".equals(key) || "pick".equals(key)) {
            box.setResponder(v -> {
                if ("query".equals(key)) {
                    query = v;
                    homeScroll.reset();
                } else {
                    pickScroll.reset();
                }
            });
        }
    }

    /** Termina de escribir: guarda lo escrito en su lugar ({@code keep}) o lo descarta. */
    private void stopEditing(boolean keep) {
        if (editing == null) {
            return;
        }
        String key = editing, v = s.boxValue();
        editing = null;
        box = null;
        s.removeBox();
        if (!keep && !"query".equals(key)) {
            return;
        }
        switch (key) {
            case "query" -> query = v;
            case "pick" -> pickQuery = v;
            case "review" -> reviewText = v.trim();
            case "note" -> {
                if (product != null) {
                    product.addProperty("note", v.trim());
                }
            }
            case "n", "pn" -> {
                if (product != null) {
                    try {
                        product.addProperty(key, Math.max(1, Math.min(9999, Integer.parseInt(v.trim()))));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            default -> {
                if (draft != null && !Tiendas.str(draft, key).equals(v.trim())) {
                    draft.addProperty(key, v.trim());
                    dirty = true;
                }
            }
        }
    }

    /** Mientras se escribe: un marco alrededor de la caja y el contador de letras. */
    private void drawEditor(G g, int mx, int my) {
        if (box == null) {
            return;
        }
        int x0 = box.getX() - 3, y0 = box.getY() - 3, x1 = box.getX() + box.getWidth() + 3, y1 = box.getY() + box.getHeight() + 1;
        D.rrLine(g, x0, y0, x1, y1, 4, BRAND);
        if (boxMax > 20) {
            String c = box.getValue().length() + "/" + boxMax;
            text(g, c, x1 - font().width(c) * 0.5F - 1, y1 + 1, s.sub(), 0.5F);
        }
    }

    // ================================================================== entrada

    @Override
    boolean click(double x, double y, int b) {
        pressX = x;
        pressY = y;
        dragging = false;
        if (editing != null && (box == null || !box.isMouseOver(x, y))) {
            stopEditing(true);
        }
        return clickHits(x, y);
    }

    @Override
    boolean release(double x, double y, int b) {
        dragging = false;
        return false;
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        if (Math.abs(x - pressX) + Math.abs(y - pressY) > 4) {
            dragging = true;
        }
        if (view == HOME && pressY >= s.cy0 + 43 && pressY < s.cy0 + 57) {
            chipOff -= dx;
            return true;
        }
        Scroll sc = current();
        if (sc != null) {
            sc.drag(dy);
        }
        return true;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        if (view == HOME && y >= s.cy0 + 43 && y < s.cy0 + 57) {
            chipOff -= d * 20;
            return true;
        }
        Scroll sc = current();
        if (sc != null) {
            sc.wheel(d);
        }
        return true;
    }

    private Scroll current() {
        return switch (view) {
            case HOME -> homeScroll;
            case SHOP -> shopScroll;
            case EDIT -> editScroll;
            case PICK -> pickScroll;
            case PHOTOS -> photoScroll;
            case PRODUCT -> prodScroll;
            default -> null;
        };
    }

    @Override
    boolean key(int key) {
        if (editing != null && (key == 257 || key == 335)) {
            stopEditing(true);
            return true;
        }
        if (view == BIG && (key == 262 || key == 263)) {
            bigIndex += key == 262 ? 1 : -1;
            return true;
        }
        return false;
    }

    // ================================================================== para la prueba automática

    void testGo(String what) {
        switch (what) {
            case "home" -> {
                back.clear();
                view = HOME;
                filterCat = -1;
                query = "";
                homeScroll.reset();
            }
            case "edit" -> openMine();
            case "product" -> {
                if (!draftProducts.isEmpty()) {
                    product = draftProducts.get(0).deepCopy();
                    productIndex = 0;
                    go(PRODUCT);
                }
            }
            case "pick" -> {
                if (product == null) {
                    product = new JsonObject();
                }
                pickFor = 0;
                go(PICK);
            }
            case "review" -> go(REVIEW);
            default -> {
                if (what.startsWith("tab")) {
                    tab = what.charAt(3) - '0';
                    shopScroll.reset();
                } else if (what.startsWith("cat")) {
                    filterCat = Integer.parseInt(what.substring(3));
                    chipFollow = true;
                } else if (what.startsWith("q:")) {
                    query = what.substring(2);
                } else if (what.startsWith("scroll:")) {
                    Scroll sc = current();
                    if (sc != null) {
                        sc.target = sc.pos = Integer.parseInt(what.substring(7));
                    }
                }
            }
        }
    }

    void testDraft(JsonObject d, List<JsonObject> prods) {
        draft = d;
        draftProducts.clear();
        draftProducts.addAll(prods);
        dirty = true;
    }

    void testSave() {
        save();
    }

    boolean testSaved() {
        return !savePending && Tiendas.hasMine();
    }
}
