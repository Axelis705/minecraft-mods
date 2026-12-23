package com.celular.client;

import com.celular.mobdex.Mobdex;
import com.celular.net.MobdexNet;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Mobdex: las criaturas que has fotografiado con la cámara, numeradas (también las de otros mods). Cada 10 % se abre un regalo. Las
 * que faltan salen como "???" con su número, para saber cuántas quedan.
 */
final class MobdexApp extends App {
    static final int RED = 0xFFE5484D, BG = 0xFF117A6E, BG2 = 0xFF06383F, GOLD = 0xFFFFC94A;
    private final Scroll scroll = new Scroll();
    private int filter;
    private String open;
    private int giftOpen;
    private long giftAt;

    MobdexApp(PhoneScreen s) {
        super(s, D.APP_MOBDEX, "mobdex");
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
        MobdexDex.ask();
        open = null;
        giftOpen = 0;
        scroll.reset();
    }

    @Override
    boolean back() {
        if (giftOpen > 0) {
            giftOpen = 0;
            return true;
        }
        if (open != null) {
            open = null;
            return true;
        }
        return false;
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

    private void item(G g, ItemStack st, float x, float y, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.renderItem(st, 0, 0);
        g.pop();
    }

    private static String name(String type) {
        EntityType<?> t = MobdexDex.type(type);
        return t == null ? type : t.getDescription().getString();
    }

    private ResourceLocation photo(String type) {
        Path p = MobdexDex.photo(type);
        return Files.exists(p) ? Photos.local(p) : null;
    }

    // ================================================================== dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fillGradient(s.dx0, s.dy0, s.dx1, s.dy1, BG, BG2);
        if (MobdexDex.data == null) {
            spinner(g, (s.dx0 + s.dx1) / 2, (s.cy0 + s.cy1) / 2, 0xFFFFFFFF);
            return;
        }
        if (giftOpen > 0) {
            drawGift(g, mx, my);
        } else if (open != null) {
            drawEntry(g, mx, my);
        } else {
            drawList(g, mx, my);
        }
        drawPress(g);
    }

    private void drawList(G g, int mx, int my) {
        List<String> dex = Mobdex.dex();
        int total = dex.size(), have = MobdexDex.count();
        int x0 = s.dx0 + 5, x1 = s.dx1 - 5, w = x1 - x0;
        int y = s.cy0 + 3;
        // encabezado: la "pokébola" de Minecraft (un ojo de ender) y el conteo
        item(g, new ItemStack(net.minecraft.world.item.Items.ENDER_EYE), x0, y, 0.75F);
        text(g, "Mobdex", x0 + 14, y + 3, 0xFFFFFFFF, 1F);
        String c = have + "/" + total;
        text(g, c, x1 - font().width(c) * 0.75F, y + 4, 0xFFFFE6A8, 0.75F);
        y += 16;
        // barra con los regalos
        float k = total == 0 ? 0 : have / (float) total;
        D.rr(g, x0, y, x1, y + 5, 2, 0x50000000);
        D.rr(g, x0, y, x0 + Math.round(w * k), y + 5, 2, GOLD);
        y += 8;
        text(g, tr("celular.mobdex.percent", Math.round(k * 100)), x0, y, 0xFFFFE6A8, 0.55F);
        y += 8;
        // los 10 regalos en dos filas de 5
        java.util.Set<Integer> opened = new java.util.HashSet<>();
        for (JsonElement e : Tiendas.arr(MobdexDex.data, "gifts")) {
            opened.add(e.getAsInt());
        }
        int gw = (w - 4 * 3) / 5;
        for (int i = 1; i <= 10; i++) {
            int gx = x0 + ((i - 1) % 5) * (gw + 3), gy = y + ((i - 1) / 5) * 21;
            boolean done = opened.contains(i);
            boolean ready = !done && have >= Mobdex.threshold(i, total);
            float pulse = ready ? 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 160.0) : 0;
            D.rr(g, gx, gy, gx + gw, gy + 19, 5, done ? 0x40000000 : ready ? D.mix(0xFFFFB020, 0xFFFFF0A0, pulse) : 0x30FFFFFF);
            item(g, new ItemStack(done ? net.minecraft.world.item.Items.BARREL : net.minecraft.world.item.Items.CHEST), gx + gw / 2 - 4, gy + 1, 0.55F);
            String pc = (i * 10) + "%";
            float ps = Math.min(0.45F, (gw - 2) / (float) font().width(pc));
            text(g, pc, gx + gw / 2F - font().width(pc) * ps / 2F, gy + 12, done ? 0x90FFFFFF : ready ? 0xFF5A2600 : 0xFFFFFFFF, ps);
            int gi = i;
            if (ready) {
                hit(gx, gy, gx + gw, gy + 19, () -> {
                    giftOpen = gi;
                    giftAt = System.currentTimeMillis();
                    Net.toServer(new MobdexNet.Pide(MobdexNet.Pide.GIFT, "", gi));
                });
            }
        }
        y += 44;
        // filtro
        String[] tabs = {"celular.mobdex.all", "celular.mobdex.have", "celular.mobdex.missing"};
        int tw = w / 3;
        D.rr(g, x0, y, x1, y + 13, 6, 0x40000000);
        D.rr(g, x0 + 1 + filter * tw, y + 1, x0 + (filter + 1) * tw - 1, y + 12, 5, 0x50FFFFFF);
        for (int i = 0; i < 3; i++) {
            String t = tr(tabs[i]);
            float sc = Math.min(0.6F, (tw - 4) / (float) font().width(t));
            text(g, t, x0 + i * tw + tw / 2F - font().width(t) * sc / 2F, y + 6.5F - 4 * sc, 0xFFFFFFFF, sc);
            int fi = i;
            hit(x0 + i * tw, y, x0 + (i + 1) * tw, y + 13, () -> {
                filter = fi;
                scroll.reset();
            });
        }
        y += 16;
        // la cuadrícula
        List<String> shown = new ArrayList<>();
        for (String t : dex) {
            boolean got = MobdexDex.caught(t);
            if (filter == 0 || filter == 1 && got || filter == 2 && !got) {
                shown.add(t);
            }
        }
        int top = y, bottom = s.cy1, cols = 3, gap = 3, cell = (w - (cols - 1) * gap) / cols;
        g.scissor(s.dx0, top, s.dx1, bottom);
        int yy = top - scroll.off();
        for (int i = 0; i < shown.size(); i++) {
            String t = shown.get(i);
            int cx = x0 + (i % cols) * (cell + gap), cy = yy + (i / cols) * (cell + 9 + gap);
            if (cy + cell + 9 < top || cy > bottom) {
                continue;
            }
            boolean got = MobdexDex.caught(t);
            ResourceLocation tex = got ? photo(t) : null;
            if (tex != null) {
                g.blit(tex, cx, cy, cell, cell, 0, 0, com.celular.client.Photos.SIZE, com.celular.client.Photos.SIZE, com.celular.client.Photos.SIZE,
                        com.celular.client.Photos.SIZE);
            } else {
                D.rr(g, cx, cy, cx + cell, cy + cell, 5, got ? 0x60FFFFFF : 0x40000000);
                String q = got ? name(t).substring(0, 1).toUpperCase() : "?";
                text(g, q, cx + cell / 2F - font().width(q) * 0.9F, cy + cell / 2F - 7, got ? 0xFFFFFFFF : 0x60FFFFFF, 1.8F);
            }
            String num = String.format("#%03d", Mobdex.number(t));
            text(g, num, cx + 2, cy + 2, 0xFFFFFFFF, 0.45F);
            String nm = got ? name(t) : "???";
            text(g, D.cut(font(), nm, (int) (cell / 0.5F)), cx, cy + cell + 1.5F, got ? 0xFFFFFFFF : 0x90FFFFFF, 0.5F);
            hitIn(cx, cy, cx + cell, cy + cell + 8, top, bottom, () -> open = t);
        }
        g.noScissor();
        scroll.update(((shown.size() + cols - 1) / cols) * (cell + 9 + gap) + 4, bottom - top);
        if (shown.isEmpty()) {
            text(g, tr(filter == 1 ? "celular.mobdex.none_yet" : "celular.mobdex.all_done"), x0 + 2, top + 6, 0xFFFFE6A8, 0.6F);
        }
    }

    private void drawEntry(G g, int mx, int my) {
        int x0 = s.dx0 + 5, x1 = s.dx1 - 5, w = x1 - x0, y = s.cy0 + 3;
        boolean hb = s.in(mx, my, s.dx0 + 2, y, s.dx0 + 16, y + 14);
        D.icon(g, D.BACK, s.dx0 + 3, y + 1, 12, hb ? GOLD : 0xFFFFFFFF);
        hit(s.dx0, y - 2, s.dx0 + 18, y + 16, () -> open = null);
        String num = String.format("#%03d", Mobdex.number(open));
        text(g, num, s.dx0 + 20, y + 3, 0xFFFFE6A8, 0.9F);
        y += 18;
        boolean got = MobdexDex.caught(open);
        int ps = Math.min(w, s.cy1 - y - 60);
        ResourceLocation tex = got ? photo(open) : null;
        int px = (s.dx0 + s.dx1) / 2 - ps / 2;
        D.rr(g, px - 2, y - 2, px + ps + 2, y + ps + 2, 6, 0xFFFFFFFF);
        if (tex != null) {
            g.blit(tex, px, y, ps, ps, 0, 0, Photos.SIZE, Photos.SIZE, Photos.SIZE, Photos.SIZE);
        } else {
            g.fill(px, y, px + ps, y + ps, 0xFF2A1010);
            String q = got ? name(open).substring(0, 1).toUpperCase() : "?";
            text(g, q, px + ps / 2F - font().width(q) * 1.5F, y + ps / 2F - 12, 0x90FFFFFF, 3F);
        }
        y += ps + 6;
        String nm = got ? name(open) : "???";
        D.fit(g, font(), nm, (s.dx0 + s.dx1) / 2F, y, 1F, 0.6F, w, 0xFFFFFFFF, true, true);
        y += 12;
        if (got) {
            long t = Tiendas.lng(Tiendas.obj(MobdexDex.data, "caught"), open);
            String when = tr("celular.mobdex.caught_on", java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate());
            D.fit(g, font(), when, (s.dx0 + s.dx1) / 2F, y, 0.6F, 0.45F, w, 0xFFFFE6A8, false, true);
            y += 9;
            String mod = open.substring(0, open.indexOf(':'));
            D.fit(g, font(), tr("celular.mobdex.from", mod.equals("minecraft") ? "Minecraft" : mod), (s.dx0 + s.dx1) / 2F, y, 0.55F, 0.45F, w,
                    0xC0FFFFFF, false, true);
        } else {
            for (var l : font().split(Component.translatable("celular.mobdex.how"), (int) (w / 0.55F))) {
                g.push();
                g.translate((s.dx0 + s.dx1) / 2F - font().width(l) * 0.55F / 2F, y, 0);
                g.scale(0.55F, 0.55F, 1);
                g.drawString(font(), l, 0, 0, 0xFFFFE6A8, false);
                g.pop();
                y += 6;
            }
            y += 4;
            boolean h = s.in(mx, my, x0, y, x1, y + 14);
            D.rr(g, x0, y, x1, y + 14, 7, h ? 0xFFFFFFFF : 0xE0FFFFFF);
            String t = tr("celular.mobdex.open_camera");
            text(g, t, (s.dx0 + s.dx1) / 2F - font().width(t) * 0.35F, y + 4, BG2, 0.7F);
            hit(x0, y, x1, y + 14, () -> ClientHooks.open(new CameraScreen(0)));
        }
    }

    private void drawGift(G g, int mx, int my) {
        int cx = (s.dx0 + s.dx1) / 2, cy = (s.cy0 + s.cy1) / 2;
        long t = System.currentTimeMillis() - giftAt;
        int x0 = s.dx0 + 5, x1 = s.dx1 - 5;
        text(g, tr("celular.mobdex.gift_title", giftOpen * 10), cx - font().width(tr("celular.mobdex.gift_title", giftOpen * 10)) * 0.4F, s.cy0 + 8,
                0xFFFFE6A8, 0.8F);
        if (t < 1200) {
            // el cofre tiembla y brilla
            float shake = (float) Math.sin(t / 25.0) * (t / 1200F) * 3;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4 + t / 300.0;
                int r = 20 + (int) (t / 40);
                g.fill(cx + (int) (Math.cos(a) * r) - 1, cy + (int) (Math.sin(a) * r) - 1, cx + (int) (Math.cos(a) * r) + 2,
                        cy + (int) (Math.sin(a) * r) + 2, GOLD);
            }
            item(g, new ItemStack(net.minecraft.world.item.Items.CHEST), cx - 16 + shake, cy - 16, 2F);
            return;
        }
        if (t < 1500) {
            g.fill(s.dx0, s.dy0, s.dx1, s.dy1, D.alpha(0xFFFFFFFF, 1 - (t - 1200) / 300F));
        }
        text(g, tr("celular.mobdex.you_got"), cx - font().width(tr("celular.mobdex.you_got")) * 0.4F, cy - 30, 0xFFFFFFFF, 0.8F);
        List<ItemStack> items = Mobdex.giftItems(giftOpen);
        int n = items.size(), iw = 26;
        int sx = cx - n * iw / 2;
        for (int i = 0; i < n; i++) {
            ItemStack st = items.get(i);
            D.rr(g, sx + i * iw + 1, cy - 14, sx + i * iw + iw - 1, cy + 12, 6, 0x50FFFFFF);
            item(g, st, sx + i * iw + 5, cy - 9, 1F);
            text(g, "x" + st.getCount(), sx + i * iw + 4, cy + 4, 0xFFFFFFFF, 0.55F);
        }
        boolean h = s.in(mx, my, x0, cy + 24, x1, cy + 38);
        D.rr(g, x0, cy + 24, x1, cy + 38, 7, h ? 0xFFFFFFFF : 0xE0FFFFFF);
        String ok = tr("celular.mobdex.great");
        text(g, ok, cx - font().width(ok) * 0.35F, cy + 28, BG2, 0.7F);
        hit(x0, cy + 24, x1, cy + 38, () -> giftOpen = 0);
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

    void testOpen(String type) {
        open = type;
    }

    void testGift(int k) {
        giftOpen = k;
        giftAt = System.currentTimeMillis() - 2000;
    }
}
