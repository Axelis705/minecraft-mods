package com.celular.client;

import com.celular.mascota.Catalogo;
import com.celular.net.MascotaNet;
import com.celular.plat.client.G;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Petcraft: la mascota de bolsillo del equipo. Nace de un huevo, crece (bebé, niño y adulto) con los cuidados y las misiones diarias,
 * y su aspecto cambia con lo que más hace el equipo. Con las monedas de las misiones se le compra comida, juguetes, ropa y fondos para
 * su cuarto. Varios jugadores la cuidan juntos con un código de equipo.
 */
final class PetApp extends App {
    static final int BRAND = 0xFFFF8FB1, BRAND2 = 0xFFB07CFF, GOLD = 0xFFFFC21A, GREEN = 0xFF30D158, RED = 0xFFFF453A;
    private static final int HOME = 0, FRIDGE = 1, SHOP = 2, MISSIONS = 3, TEAM = 4, NEW = 5, CLOSET = 6;
    private int view = HOME;
    private int shopTab;
    private final Scroll scroll = new Scroll();
    // adoptar
    private int newColor;
    private String newName = "";
    private String joinCode = "";
    private String editing;
    private EditBox box;
    private boolean confirmLeave;
    // corazones al acariciar
    private final List<float[]> hearts = new ArrayList<>();
    private long lastFrame;

    PetApp(PhoneScreen s) {
        super(s, D.APP_PET, "pet");
    }

    @Override
    void enter() {
        view = HOME;
        scroll.reset();
        Mascota.ask();
    }

    @Override
    void leave() {
        stopEditing(false);
    }

    private void go(int v) {
        stopEditing(true);
        view = v;
        scroll.reset();
        confirmLeave = false;
    }

    @Override
    boolean back() {
        if (editing != null) {
            stopEditing(false);
            return true;
        }
        if (view != HOME && view != NEW) {
            go(HOME);
            return true;
        }
        if (view == NEW && Mascota.has()) {
            go(HOME);
            return true;
        }
        return false;
    }

    // ================================================================== ayudas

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

    private void line(G g, String t, float x, float y, int w, int color, float sc) {
        text(g, D.cut(font(), t, (int) (w / sc)), x, y, color, sc);
    }

    private void centerText(G g, String t, float y, int color, float sc) {
        text(g, t, (s.dx0 + s.dx1) / 2F - font().width(t) * sc / 2F, y, color, sc);
    }

    private int wrap(G g, String t, int x, int y, int w, int color, float sc, boolean draw) {
        List<FormattedCharSequence> lines = font().split(Component.literal(t), (int) (w / sc));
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

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private void item(G g, String id, float x, float y, float sc) {
        g.push();
        g.translate(x, y, 0);
        g.scale(sc, sc, 1);
        g.renderItem(Tiendas.stack(id), 0, 0);
        g.pop();
    }

    private boolean pill(G g, int x0, int y0, int x1, int y1, String t, int color, int mx, int my, Runnable run) {
        boolean h = s.in(mx, my, x0, y0, x1, y1);
        D.rr(g, x0, y0, x1, y1, (y1 - y0) / 2, h ? D.mix(color, 0xFFFFFFFF, 0.15F) : color);
        float sc = Math.min(0.75F, (x1 - x0 - 6) / (float) Math.max(1, font().width(t)));
        text(g, t, (x0 + x1) / 2F - font().width(t) * sc / 2F, (y0 + y1) / 2F - 4 * sc, 0xFFFFFFFF, sc);
        hit(x0, y0, x1, y1, run);
        return h;
    }

    private void coins(G g, int xr, int y) {
        String c = String.valueOf(Tiendas.num(Mascota.team, "coins", 0));
        int w = (int) (font().width(c) * 0.7F) + 18;
        D.rr(g, xr - w, y, xr, y + 12, 6, D.alpha(GOLD, 0.22F));
        item(g, "minecraft:gold_nugget", xr - w + 2, y + 1, 0.62F);
        text(g, c, xr - w + 14, y + 3, s.fg(), 0.7F);
    }

    private int petHeader(G g, String title, boolean arrow, int mx, int my) {
        int y = s.cy0;
        g.fill(s.dx0, y, s.dx1, y + 18, s.bg());
        int tx = s.dx0 + 5;
        if (arrow) {
            boolean h = s.in(mx, my, s.dx0 + 2, y + 2, s.dx0 + 16, y + 16);
            D.icon(g, D.BACK, s.dx0 + 3, y + 3, 12, h ? BRAND : s.fg());
            hit(s.dx0, y, s.dx0 + 18, y + 18, this::back);
            tx = s.dx0 + 18;
        } else {
            D.app(g, D.APP_PET, s.dx0 + 5, y + 3, 12);
            tx = s.dx0 + 20;
        }
        int cw = Mascota.has() ? (int) (font().width(String.valueOf(Tiendas.num(Mascota.team, "coins", 0))) * 0.7F) + 22 : 0;
        D.fit(g, font(), title, tx, y + 5, 1F, 0.6F, s.dx1 - tx - cw - 2, s.fg(), false, false);
        if (Mascota.has()) {
            coins(g, s.dx1 - 4, y + 3);
        }
        g.fill(s.dx0, y + 18, s.dx1, y + 19, s.line());
        return y + 19;
    }

    private static int stage(JsonObject pet) {
        return Tiendas.num(pet, "stage", 0);
    }

    // ================================================================== dibujo

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, s.bg());
        if (Mascota.team == null) {
            spinner(g, (s.dx0 + s.dx1) / 2, (s.cy0 + s.cy1) / 2, s.fg());
            return;
        }
        if (!Mascota.has() && view != NEW) {
            view = NEW;
        }
        switch (view) {
            case NEW -> drawNew(g, mx, my);
            case FRIDGE -> drawFridge(g, mx, my);
            case SHOP -> drawShop(g, mx, my);
            case MISSIONS -> drawMissions(g, mx, my);
            case TEAM -> drawTeam(g, mx, my);
            case CLOSET -> drawShop(g, mx, my);
            default -> drawHome(g, mx, my);
        }
        if (box != null) {
            D.rrLine(g, box.getX() - 3, box.getY() - 3, box.getX() + box.getWidth() + 3, box.getY() + box.getHeight() + 1, 4, BRAND);
        }
        drawPress(g);
    }

    // ------------------------------------------------------------------ el cuarto

    private void drawHome(G g, int mx, int my) {
        JsonObject pet = Mascota.pet();
        int top = petHeader(g, Tiendas.str(pet, "name"), false, mx, my);
        int x0 = s.dx0, x1 = s.dx1;
        // el cuarto ocupa lo que sobra arriba de las barras y los botones (en pantallas chicas no se enciman)
        int below = 30 + 18 + 2 * BTN_H + 3 + 8;
        int rh = Math.max(50, Math.min(Math.round(W() * 1.05F), s.cy1 - top - below));
        // fondo del cuarto
        Catalogo.Cosa bg = Catalogo.get(Tiendas.str(pet, "bg"));
        Mascota.background(g, bg == null ? 0 : bg.sprite(), x0, top, x1, top + rh);
        boolean sleeping = Tiendas.bool(pet, "sleeping", false);
        if (sleeping) {
            g.fill(x0, top, x1, top + rh, 0x900A0A28);
        }
        // la mascota
        int st = stage(pet);
        int size0 = Math.min(W() - 16, rh - 10);
        int size = size0 >= 48 ? size0 / 24 * 24 : size0;
        float hop = 0;
        if (Mascota.recent("play", 2000)) {
            hop = (float) Math.abs(Math.sin(System.currentTimeMillis() / 140.0)) * size / 6F;
        }
        int px = (x0 + x1) / 2 - size / 2, py = top + rh - size - 2;
        Mascota.draw(g, pet, px, py, size, hop);
        hit(px + size / 5, py + size / 4, px + size * 4 / 5, py + size, () -> {
            Mascota.send(MascotaNet.Pide.PET, "", 0);
            for (int i = 0; i < 4; i++) {
                hearts.add(new float[]{(float) (px + size / 2 + (Math.random() - 0.5) * size / 2), py + size / 3F, 0});
            }
        });
        drawHearts(g);
        // etapa
        String stg = tr("celular.pet.stage." + st);
        int sw = (int) (font().width(stg) * 0.6F) + 8;
        D.rr(g, x0 + 4, top + 4, x0 + 4 + sw, top + 14, 5, 0xA0000000);
        text(g, stg, x0 + 8, top + 6.5F, 0xFFFFFFFF, 0.6F);
        int y = top + rh + 4;
        if (st == 0) {
            int left = Math.max(0, com.celular.mascota.Mascotas.HATCH_SECONDS - Tiendas.num(pet, "age", 0));
            String t = tr("celular.pet.hatch_in", left / 60 + ":" + String.format(Locale.ROOT, "%02d", left % 60));
            centerText(g, t, y + 2, s.fg(), 0.75F);
            y += 12;
            wrapCenter(g, tr("celular.pet.egg_hint"), y, s.sub(), 0.6F);
            y += 24;
        } else {
            // barras
            y = bar(g, y, "minecraft:apple", tr("celular.pet.hunger"), Tiendas.flt(pet, "hunger"), 0xFFFF9F0A);
            y = bar(g, y, "minecraft:poppy", tr("celular.pet.happy"), Tiendas.flt(pet, "happy"), BRAND);
            y = bar(g, y, "minecraft:glowstone_dust", tr("celular.pet.energy"), Tiendas.flt(pet, "energy"), 0xFF64D2FF);
            // crecimiento
            if (st < 3) {
                float xp = Tiendas.flt(pet, "xp");
                int goal = st == 1 ? com.celular.mascota.Mascotas.XP_KID : com.celular.mascota.Mascotas.XP_ADULT;
                int from = st == 1 ? 0 : com.celular.mascota.Mascotas.XP_KID;
                float k = Math.max(0, Math.min(1, (xp - from) / (goal - from)));
                line(g, tr("celular.pet.grows", Math.round(k * 100)), x0 + 6, y + 1, W() - 12, s.sub(), 0.55F);
                y += 8;
                D.rr(g, x0 + 6, y, x1 - 6, y + 3, 1, s.card());
                D.rr(g, x0 + 6, y, x0 + 6 + Math.round((W() - 12) * k), y + 3, 1, BRAND2);
                y += 6;
            } else {
                String style = Tiendas.str(pet, "style");
                y += wrap(g, style.isEmpty() ? tr("celular.pet.style_none") : tr("celular.pet.style." + style), x0 + 6, y + 1, W() - 12, s.sub(),
                        0.5F, true) + 3;
            }
        }
        // botones
        int bw = (W() - 16) / 3, by = Math.max(y + 2, s.cy1 - 2 * BTN_H - 6);
        boolean egg = st == 0;
        round(g, x0 + 4, by, bw, "minecraft:cookie", tr("celular.pet.feed"), !egg && !sleeping, mx, my, () -> go(FRIDGE));
        round(g, x0 + 8 + bw, by, bw, "minecraft:slime_ball", tr("celular.pet.play"), !egg && !sleeping, mx, my,
                () -> Mascota.send(MascotaNet.Pide.PLAY, "", 0));
        round(g, x0 + 12 + 2 * bw, by, bw, sleeping ? "minecraft:clock" : "minecraft:red_bed", tr(sleeping ? "celular.pet.wake" : "celular.pet.sleep"),
                !egg, mx, my, () -> Mascota.send(MascotaNet.Pide.SLEEP, "", 0));
        by += BTN_H + 3;
        round(g, x0 + 4, by, bw, "minecraft:emerald", tr("celular.pet.shop"), true, mx, my, () -> {
            shopTab = 0;
            go(SHOP);
        });
        int done = 0;
        for (JsonElement e : Tiendas.arr(Tiendas.obj(Mascota.team, "missions"), "list")) {
            done += Tiendas.bool(e.getAsJsonObject(), "done", false) ? 1 : 0;
        }
        round(g, x0 + 8 + bw, by, bw, "minecraft:writable_book", tr("celular.pet.missions") + " " + done + "/3", true, mx, my, () -> go(MISSIONS));
        round(g, x0 + 12 + 2 * bw, by, bw, "minecraft:player_head", tr("celular.pet.team"), true, mx, my, () -> go(TEAM));
    }

    private void wrapCenter(G g, String t, int y, int color, float sc) {
        for (FormattedCharSequence l : font().split(Component.literal(t), (int) ((W() - 12) / sc))) {
            g.push();
            g.translate((s.dx0 + s.dx1) / 2F - font().width(l) * sc / 2F, y, 0);
            g.scale(sc, sc, 1);
            g.drawString(font(), l, 0, 0, s.sub(), false);
            g.pop();
            y += Math.round(10 * sc);
        }
    }

    private int bar(G g, int y, String icon, String label, float v, int color) {
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6;
        item(g, icon, x0, y, 0.55F);
        line(g, label, x0 + 11, y + 2, 40, s.sub(), 0.55F);
        int bx = x0 + 11 + Math.min(40, (int) (font().width(label) * 0.55F) + 3);
        bx = Math.max(bx, x0 + 46);
        D.rr(g, bx, y + 2, x1, y + 7, 2, s.card());
        int w = Math.round((x1 - bx) * Math.max(0, Math.min(100, v)) / 100F);
        if (w > 0) {
            D.rr(g, bx, y + 2, bx + w, y + 7, 2, v < 25 ? RED : color);
        }
        return y + 10;
    }

    /** Botón con el dibujo arriba y el nombre abajo (así el nombre cabe aunque la pantalla sea chica). */
    private void round(G g, int x, int y, int w, String icon, String label, boolean on, int mx, int my, Runnable run) {
        int h = BTN_H;
        boolean hv = on && s.in(mx, my, x, y, x + w, y + h);
        D.rr(g, x, y, x + w, y + h, 6, hv ? D.mix(s.card(), BRAND, 0.25F) : s.card());
        item(g, icon, x + w / 2F - 5.5F, y + 2, 0.7F);
        float sc = Math.min(0.5F, (w - 4) / (float) Math.max(1, font().width(label)));
        text(g, label, x + w / 2F - font().width(label) * sc / 2F, y + 15, on ? s.fg() : D.alpha(s.sub(), 0.6F), sc);
        if (on) {
            hit(x, y, x + w, y + h, run);
        }
    }

    private static final int BTN_H = 21;

    private void drawHearts(G g) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1F, (now - lastFrame) / 1000F);
        lastFrame = now;
        for (int i = hearts.size() - 1; i >= 0; i--) {
            float[] h = hearts.get(i);
            h[2] += dt;
            h[1] -= dt * 30;
            h[0] += (float) Math.sin(h[2] * 8 + i) * dt * 10;
            if (h[2] > 1.2F) {
                hearts.remove(i);
                continue;
            }
            D.icon(g, D.HEART_FULL, (int) h[0] - 4, (int) h[1] - 4, 8, D.alpha(0xFFFF5A8A, 1 - h[2] / 1.2F));
        }
    }

    // ------------------------------------------------------------------ el refri

    private void drawFridge(G g, int mx, int my) {
        int top = petHeader(g, tr("celular.pet.fridge"), true, mx, my);
        JsonObject food = Tiendas.obj(Mascota.team, "food");
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, y = top + 4;
        int any = 0;
        for (Catalogo.Cosa c : Catalogo.COSAS) {
            if (c.kind() != Catalogo.FOOD) {
                continue;
            }
            int n = Tiendas.num(food, c.id(), 0);
            if (n <= 0) {
                continue;
            }
            any++;
            boolean h = s.in(mx, my, x0, y, x1, y + 22);
            D.rr(g, x0, y, x1, y + 22, 6, h ? D.mix(s.card(), BRAND, 0.2F) : s.card());
            item(g, c.icon(), x0 + 3, y + 3, 1F);
            line(g, tr("celular.pet.item." + c.id()) + " x" + n, x0 + 22, y + 4, x1 - x0 - 26, s.fg(), 0.62F);
            line(g, effects(c), x0 + 22, y + 13, x1 - x0 - 26, s.sub(), 0.5F);
            hit(x0, y, x1, y + 22, () -> {
                Mascota.send(MascotaNet.Pide.FEED, c.id(), 0);
                go(HOME);
            });
            y += 25;
        }
        if (any == 0) {
            wrapCenter(g, tr("celular.pet.fridge_empty"), y + 10, s.sub(), 0.7F);
            y += 40;
        }
        pill(g, x0, y + 4, x1, y + 18, tr("celular.pet.buy_food"), BRAND2, mx, my, () -> {
            shopTab = 0;
            go(SHOP);
        });
    }

    private static String effects(Catalogo.Cosa c) {
        StringBuilder b = new StringBuilder();
        if (c.hunger() > 0) {
            b.append(tr("celular.pet.fx_hunger", c.hunger())).append("  ");
        }
        if (c.happy() > 0) {
            b.append(tr("celular.pet.fx_happy", c.happy())).append("  ");
        }
        if (c.energy() > 0) {
            b.append(tr("celular.pet.fx_energy", c.energy()));
        }
        return b.toString().trim();
    }

    // ------------------------------------------------------------------ la tienda y el ropero

    private boolean owns(String id) {
        for (JsonElement e : Tiendas.arr(Mascota.team, "owned")) {
            if (e.getAsString().equals(id)) {
                return true;
            }
        }
        return false;
    }

    private void drawShop(G g, int mx, int my) {
        int top = petHeader(g, tr("celular.pet.shop"), true, mx, my);
        String[] tabs = {"celular.pet.tab.food", "celular.pet.tab.toys", "celular.pet.tab.clothes", "celular.pet.tab.rooms"};
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, tw = (x1 - x0) / 4;
        D.rr(g, x0, top + 3, x1, top + 16, 6, s.card());
        float k = Anim.ease(this, shopTab, 16F);
        D.rr(g, x0 + 1 + Math.round(k * tw), top + 4, x0 + Math.round(k * tw) + tw - 1, top + 15, 5, s.bg());
        for (int i = 0; i < 4; i++) {
            String t = tr(tabs[i]);
            float sc = Math.min(0.6F, (tw - 4) / (float) font().width(t));
            text(g, t, x0 + i * tw + tw / 2F - font().width(t) * sc / 2F, top + 9.5F - 4 * sc, shopTab == i ? s.fg() : s.sub(), sc);
            int ti = i;
            hit(x0 + i * tw, top + 3, x0 + (i + 1) * tw, top + 16, () -> {
                shopTab = ti;
                scroll.reset();
            });
        }
        int listTop = top + 20, bottom = s.cy1;
        List<Catalogo.Cosa> items = new ArrayList<>();
        for (Catalogo.Cosa c : Catalogo.COSAS) {
            int kind = c.kind();
            int tab = kind == Catalogo.FOOD ? 0 : kind == Catalogo.TOY ? 1 : kind == Catalogo.BG ? 3 : 2;
            if (tab == shopTab) {
                items.add(c);
            }
        }
        int cols = shopTab == 3 ? 2 : 3, gap = 3;
        int cw = (x1 - x0 - (cols - 1) * gap) / cols;
        int chh = shopTab == 3 ? cw * 4 / 3 + 14 : cw + 16;
        g.scissor(s.dx0, listTop, s.dx1, bottom);
        int y0 = listTop - scroll.off();
        JsonObject pet = Mascota.pet();
        int coins = Tiendas.num(Mascota.team, "coins", 0);
        for (int i = 0; i < items.size(); i++) {
            Catalogo.Cosa c = items.get(i);
            int cx = x0 + (i % cols) * (cw + gap), cy = y0 + (i / cols) * (chh + gap);
            if (cy + chh < listTop || cy > bottom) {
                continue;
            }
            boolean owned = c.kind() != Catalogo.FOOD && owns(c.id());
            String slot = c.kind() == Catalogo.HAT ? "hat" : c.kind() == Catalogo.BODY ? "body" : c.kind() == Catalogo.FACE ? "face"
                    : c.kind() == Catalogo.BG ? "bg" : "";
            boolean worn = !slot.isEmpty() && c.id().equals(Tiendas.str(pet, slot));
            boolean h = s.in(mx, my, cx, Math.max(cy, listTop), cx + cw, Math.min(cy + chh, bottom));
            D.rr(g, cx, cy, cx + cw, cy + chh, 6, worn ? D.mix(s.card(), GREEN, 0.25F) : h ? D.mix(s.card(), BRAND, 0.18F) : s.card());
            int ph = chh - 16;
            if (c.kind() == Catalogo.FOOD || c.kind() == Catalogo.TOY) {
                float sc = Math.min(1.5F, (cw - 8) / 16F);
                item(g, c.icon(), cx + cw / 2F - 8 * sc, cy + ph / 2F - 8 * sc + 1, sc);
            } else if (c.kind() == Catalogo.BG) {
                Mascota.background(g, c.sprite(), cx + 3, cy + 3, cx + cw - 3, cy + ph);
            } else {
                int ps = Math.min(cw, ph) - 2;
                Mascota.drawItem(g, c.id(), pet, cx + cw / 2 - ps / 2, cy + 1, ps);
            }
            String name = tr("celular.pet.item." + c.id());
            line(g, name, cx + 3, cy + ph + 1, cw - 6, s.fg(), 0.5F);
            String price = owned ? tr(worn ? "celular.pet.worn" : "celular.pet.owned") : String.valueOf(c.price());
            if (owned || c.price() == 0) {
                line(g, owned ? price : tr("celular.pet.free"), cx + 3, cy + ph + 8, cw - 6, worn ? GREEN : s.sub(), 0.5F);
            } else {
                item(g, "minecraft:gold_nugget", cx + 2, cy + ph + 6, 0.42F);
                text(g, price, cx + 10, cy + ph + 8, coins >= c.price() ? s.fg() : RED, 0.5F);
            }
            hitIn(cx, cy, cx + cw, cy + chh, listTop, bottom, () -> {
                if (owned) {
                    Mascota.send(MascotaNet.Pide.EQUIP, c.id(), 0);
                } else {
                    Mascota.send(MascotaNet.Pide.BUY, c.id(), 1);
                }
            });
        }
        g.noScissor();
        scroll.update(((items.size() + cols - 1) / cols) * (chh + gap) + 4, bottom - listTop);
    }

    // ------------------------------------------------------------------ misiones

    private void drawMissions(G g, int mx, int my) {
        int top = petHeader(g, tr("celular.pet.missions"), true, mx, my);
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, y = top + 4;
        JsonObject m = Tiendas.obj(Mascota.team, "missions");
        y += wrap(g, tr("celular.pet.missions_hint"), x0 + 2, y, x1 - x0 - 4, s.sub(), 0.55F, true) + 2;
        // cuánto falta para las de mañana
        LocalDateTime now = LocalDateTime.now(ZoneId.systemDefault());
        long mins = java.time.Duration.between(now, LocalDate.now().plusDays(1).atStartOfDay()).toMinutes();
        line(g, tr("celular.pet.new_in", mins / 60, mins % 60), x0 + 2, y, x1 - x0, s.sub(), 0.5F);
        y += 9;
        for (JsonElement e : Tiendas.arr(m, "list")) {
            JsonObject q = e.getAsJsonObject();
            Catalogo.Tipo tp = Catalogo.tipo(Tiendas.str(q, "type"));
            boolean done = Tiendas.bool(q, "done", false);
            int goal = Tiendas.num(q, "goal", 1), prog = Tiendas.num(q, "prog", 0);
            D.rr(g, x0, y, x1, y + 30, 7, done ? D.mix(s.card(), GREEN, 0.2F) : s.card());
            if (tp != null) {
                item(g, tp.icon(), x0 + 4, y + 7, 1F);
            }
            line(g, tr("celular.pet.m." + Tiendas.str(q, "type"), goal), x0 + 24, y + 4, x1 - x0 - 50, s.fg(), 0.6F);
            String p = prog + "/" + goal;
            text(g, p, x0 + 24, y + 13, s.sub(), 0.55F);
            D.rr(g, x0 + 24, y + 21, x1 - 30, y + 24, 1, s.bg());
            int bw = Math.round((x1 - 30 - x0 - 24) * Math.min(1F, prog / (float) goal));
            if (bw > 0) {
                D.rr(g, x0 + 24, y + 21, x0 + 24 + bw, y + 24, 1, done ? GREEN : BRAND);
            }
            if (done) {
                D.circle(g, x1 - 12, y + 15, 7, GREEN);
                text(g, "✓", x1 - 15, y + 11, 0xFFFFFFFF, 1F);
            } else {
                item(g, "minecraft:gold_nugget", x1 - 26, y + 4, 0.5F);
                text(g, "+" + Tiendas.num(q, "coins", 0), x1 - 17, y + 5.5F, GOLD, 0.55F);
            }
            y += 33;
        }
        boolean bonus = Tiendas.bool(m, "bonus", false);
        D.rr(g, x0, y, x1, y + 16, 7, bonus ? D.mix(s.card(), GREEN, 0.2F) : D.alpha(GOLD, 0.15F));
        line(g, tr(bonus ? "celular.pet.bonus_done" : "celular.pet.bonus"), x0 + 5, y + 5, x1 - x0 - 10, s.fg(), 0.55F);
        y += 22;
        // la marca de estilo
        JsonObject traits = Tiendas.obj(Mascota.pet(), "traits");
        if (traits != null && traits.size() > 0) {
            text(g, tr("celular.pet.team_does"), x0 + 2, y, s.sub(), 0.55F);
            y += 9;
            for (String k : Catalogo.ESTILOS) {
                int n = Tiendas.num(traits, k, 0);
                if (n > 0 && y < s.cy1 - 8) {
                    line(g, tr("celular.pet.trait." + k, n), x0 + 6, y, x1 - x0 - 8, s.fg(), 0.5F);
                    y += 7;
                }
            }
        }
    }

    // ------------------------------------------------------------------ equipo

    private void drawTeam(G g, int mx, int my) {
        int top = petHeader(g, tr("celular.pet.team"), true, mx, my);
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, y = top + 6;
        String code = Tiendas.str(Mascota.team, "code");
        text(g, tr("celular.pet.your_code"), x0 + 2, y, s.sub(), 0.55F);
        y += 9;
        D.rr(g, x0, y, x1, y + 24, 8, D.alpha(BRAND, 0.18F));
        float sc = Math.min(1.6F, (x1 - x0 - 30) / (float) font().width(code));
        text(g, code, (x0 + x1 - 18) / 2F - font().width(code) * sc / 2F, y + 12 - 4 * sc, s.fg(), sc);
        boolean hc = s.in(mx, my, x1 - 20, y, x1, y + 24);
        D.icon(g, D.LINK, x1 - 16, y + 6, 12, hc ? BRAND : s.fg());
        hit(x1 - 20, y, x1, y + 24, () -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(code);
            PhoneHud.toast(D.APP_PET, "celular.app.pet", Component.translatable("celular.pet.copied"));
        });
        y += 27;
        y += wrap(g, tr("celular.pet.code_hint"), x0 + 2, y, x1 - x0 - 4, s.sub(), 0.5F, true) + 4;
        // miembros
        JsonArray members = Tiendas.arr(Mascota.team, "members");
        text(g, tr("celular.pet.members", members.size(), com.celular.mascota.Mascotas.MAX_MEMBERS), x0 + 2, y, s.sub(), 0.55F);
        y += 9;
        for (JsonElement e : members) {
            JsonObject mm = e.getAsJsonObject();
            D.faceRound(g, uuid(Tiendas.str(mm, "id")), x0 + 4, y, 9, s.bg());
            line(g, Tiendas.str(mm, "name"), x0 + 17, y + 1, x1 - x0 - 30, s.fg(), 0.62F);
            D.circle(g, x1 - 6, y + 4, 2, Tiendas.bool(mm, "online", false) ? GREEN : D.alpha(s.sub(), 0.6F));
            y += 12;
        }
        y += 4;
        // unirme a otro
        text(g, tr("celular.pet.join_other"), x0 + 2, y, s.sub(), 0.55F);
        y += 9;
        y = codeInput(g, x0, y, x1, mx, my) + 6;
        pill(g, x0, y, x1, y + 13, tr(confirmLeave ? "celular.pet.leave_sure" : "celular.pet.leave"), confirmLeave ? RED : 0xFF8E8E93, mx, my, () -> {
            if (confirmLeave) {
                Mascota.send(MascotaNet.Pide.LEAVE, "", 0);
                confirmLeave = false;
                go(HOME);
            } else {
                confirmLeave = true;
            }
        });
    }

    private int codeInput(G g, int x0, int y, int x1, int mx, int my) {
        int bw = 34;
        D.rr(g, x0, y, x1 - bw - 3, y + 14, 6, s.card());
        if (!"code".equals(editing)) {
            line(g, joinCode.isEmpty() ? "ABC-123" : joinCode, x0 + 5, y + 4, x1 - x0 - bw - 10, joinCode.isEmpty() ? s.sub() : s.fg(), 0.7F);
        }
        int fy = y;
        hit(x0, y, x1 - bw - 3, y + 14, () -> startEditing("code", joinCode, 8, x0 + 5, fy + 3, x1 - x0 - bw - 10));
        pill(g, x1 - bw, y, x1, y + 14, tr("celular.pet.join"), BRAND2, mx, my, () -> {
            stopEditing(true);
            if (!joinCode.isBlank()) {
                Mascota.send(MascotaNet.Pide.JOIN, joinCode, 0);
                joinCode = "";
                go(HOME);
            }
        });
        return y + 14;
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (Exception e) {
            return new UUID(0, 0);
        }
    }

    // ------------------------------------------------------------------ adoptar

    private void drawNew(G g, int mx, int my) {
        int top = petHeader(g, "Petcraft", false, mx, my);
        int x0 = s.dx0 + 4, x1 = s.dx1 - 4, y = top + 4;
        // el huevo elegido, grande, sobre el cuarto
        int rh = Math.min(70, W() * 2 / 3);
        Mascota.background(g, 1, s.dx0, top, s.dx1, top + rh);
        JsonObject egg = new JsonObject();
        egg.addProperty("color", newColor);
        egg.addProperty("stage", 0);
        int es = Math.min(rh - 4, 72) / 24 * 24;
        Mascota.draw(g, egg, (s.dx0 + s.dx1) / 2 - es / 2, top + rh - es, es, 0);
        y = top + rh + 4;
        wrapCenter(g, tr("celular.pet.adopt_hint"), y, s.sub(), 0.55F);
        y += wrap(g, tr("celular.pet.adopt_hint"), 0, 0, W() - 12, 0, 0.55F, false) + 4;
        // colores
        int d = Math.min(12, (W() - 8 - 7 * 3) / 8);
        int cx0 = (s.dx0 + s.dx1) / 2 - (8 * d + 7 * 3) / 2;
        int[] cols = {0xFF6EC4FF, 0xFFFFA858, 0xFFB080FF, 0xFF76D68C, 0xFFFF8AB6, 0xFFFFD65C, 0xFFFF6E60, 0xFFE2E6F0};
        for (int i = 0; i < 8; i++) {
            int cx = cx0 + i * (d + 3) + d / 2, cy = y + d / 2;
            if (i == newColor) {
                D.circle(g, cx, cy, d / 2 + 2, s.fg());
                D.circle(g, cx, cy, d / 2 + 1, s.bg());
            }
            D.circle(g, cx, cy, d / 2, cols[i]);
            int c = i;
            hit(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2, () -> newColor = c);
        }
        y += d + 6;
        // nombre
        D.rr(g, x0, y, x1, y + 14, 6, s.card());
        if (!"name".equals(editing)) {
            line(g, newName.isEmpty() ? tr("celular.pet.name_hint") : newName, x0 + 5, y + 4, x1 - x0 - 10, newName.isEmpty() ? s.sub() : s.fg(), 0.7F);
        }
        int ny = y;
        hit(x0, y, x1, y + 14, () -> startEditing("name", newName, com.celular.mascota.Mascotas.L_NAME, x0 + 5, ny + 3, x1 - x0 - 10));
        y += 18;
        pill(g, x0, y, x1, y + 15, tr("celular.pet.adopt"), BRAND, mx, my, () -> {
            stopEditing(true);
            JsonObject o = new JsonObject();
            o.addProperty("name", newName.isBlank() ? tr("celular.pet.default_name") : newName);
            o.addProperty("color", newColor);
            Mascota.send(MascotaNet.Pide.CREATE, o.toString(), newColor);
            go(HOME);
        });
        y += 21;
        text(g, tr("celular.pet.have_code"), x0 + 2, y, s.sub(), 0.55F);
        y += 9;
        codeInput(g, x0, y, x1, mx, my);
    }

    // ================================================================== escribir

    private void startEditing(String key, String value, int max, int x, int y, int w) {
        stopEditing(true);
        editing = key;
        box = s.box(x, y, w, 10, "celular.shop.type", max);
        box.setValue(value == null ? "" : value);
    }

    private void stopEditing(boolean keep) {
        if (editing == null) {
            return;
        }
        String key = editing, v = s.boxValue().trim();
        editing = null;
        box = null;
        s.removeBox();
        if (!keep) {
            return;
        }
        switch (key) {
            case "name" -> newName = v;
            case "code" -> joinCode = v.toUpperCase(Locale.ROOT);
            default -> {
            }
        }
    }

    @Override
    boolean click(double x, double y, int b) {
        if (editing != null && (box == null || !box.isMouseOver(x, y))) {
            stopEditing(true);
        }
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

    @Override
    boolean key(int key) {
        if (editing != null && (key == 257 || key == 335)) {
            stopEditing(true);
            return true;
        }
        return false;
    }

    // ================================================================== para la prueba automática

    void testGo(String what) {
        switch (what) {
            case "home" -> go(HOME);
            case "fridge" -> go(FRIDGE);
            case "missions" -> go(MISSIONS);
            case "team" -> go(TEAM);
            case "new" -> go(NEW);
            default -> {
                if (what.startsWith("shop")) {
                    shopTab = what.charAt(4) - '0';
                    go(SHOP);
                }
            }
        }
    }
}
