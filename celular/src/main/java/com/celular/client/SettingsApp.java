package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** Ajustes: fondo de pantalla, modo oscuro, notificaciones, sonido de la cámara y la cuadrícula del visor. */
final class SettingsApp extends App {
    private boolean walls;

    SettingsApp(PhoneScreen s) {
        super(s, D.APP_SETTINGS, "settings");
    }

    @Override
    void enter() {
        walls = false;
        scroll.reset();
    }

    private final Scroll scroll = new Scroll();
    private static final String[] TOGGLES = {"dark", "lock", "notifications", "msg_toasts", "shutter", "grid", "music_mute", "music_toasts",
            "speaker", "hear_others", "party", "lyrics_mine", "lyrics_others", "lyrics_subs", "lyrics_net", "share_location",
            "activity_toasts", "walk", "lyrics_world", "lyrics_neon"};

    private boolean value(int i) {
        return switch (i) {
            case 0 -> Prefs.dark;
            case 1 -> Prefs.lockScreen;
            case 2 -> Prefs.notifications;
            case 3 -> Prefs.msgToasts;
            case 4 -> Prefs.shutterSound;
            case 5 -> Prefs.grid;
            case 6 -> Prefs.muteGameMusic;
            case 7 -> Prefs.musicToasts;
            case 8 -> Prefs.speaker;
            case 9 -> Prefs.hearOthers;
            case 10 -> Prefs.partyNotes;
            case 11 -> Prefs.lyricsMine;
            case 12 -> Prefs.lyricsOthers;
            case 13 -> Prefs.lyricsSubs;
            case 14 -> Prefs.lyricsNet;
            case 15 -> Prefs.shareLocation;
            case 16 -> Prefs.activityToasts;
            case 17 -> Prefs.walk;
            case 18 -> Prefs.lyricsWorld;
            default -> Prefs.lyricsNeon;
        };
    }

    private void flip(int i) {
        switch (i) {
            case 0 -> Prefs.dark = !Prefs.dark;
            case 1 -> Prefs.lockScreen = !Prefs.lockScreen;
            case 2 -> Prefs.notifications = !Prefs.notifications;
            case 3 -> Prefs.msgToasts = !Prefs.msgToasts;
            case 4 -> Prefs.shutterSound = !Prefs.shutterSound;
            case 5 -> Prefs.grid = !Prefs.grid;
            case 6 -> Prefs.muteGameMusic = !Prefs.muteGameMusic;
            case 7 -> Prefs.musicToasts = !Prefs.musicToasts;
            case 8 -> Prefs.speaker = !Prefs.speaker;
            case 9 -> Prefs.hearOthers = !Prefs.hearOthers;
            case 10 -> Prefs.partyNotes = !Prefs.partyNotes;
            case 11 -> Prefs.lyricsMine = !Prefs.lyricsMine;
            case 12 -> Prefs.lyricsOthers = !Prefs.lyricsOthers;
            case 13 -> Prefs.lyricsSubs = !Prefs.lyricsSubs;
            case 14 -> {
                Prefs.lyricsNet = !Prefs.lyricsNet;
                com.celular.music.Letras.internet = Prefs.lyricsNet;
                if (Prefs.lyricsNet) {
                    com.celular.music.Letras.olvidar();      // volver a buscar las que no se encontraron sin internet
                }
            }
            case 16 -> Prefs.activityToasts = !Prefs.activityToasts;
            case 17 -> {
                Prefs.walk = !Prefs.walk;
                Caminar.terminar();
                Caminar.empezar();
            }
            case 18 -> Prefs.lyricsWorld = !Prefs.lyricsWorld;
            case 19 -> Prefs.lyricsNeon = !Prefs.lyricsNeon;
            default -> {
                Prefs.shareLocation = !Prefs.shareLocation;
                com.celular.plat.Net.toServer(new com.celular.net.AppNet.Req(com.celular.net.AppNet.Req.SHARE, null, Prefs.shareLocation ? 1 : 0, ""));
            }
        }
        Prefs.save();
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        hits.clear();
        Font f = font();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, s.bg());
        if (walls) {
            drawWalls(g, mx, my);
            return;
        }
        int top = header(g, "celular.app.settings", false, mx, my);
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6;
        // todo lo de abajo se desplaza
        int[] colors = {0xFF6E6862, 0xFF5856D6, 0xFFFF3B30, 0xFF30D158, 0xFFFF9F0A, 0xFF34C759, 0xFFFA233B, 0xFFFF2D55, 0xFF1DB954, 0xFF0A84FF,
                0xFFBF5AF2, 0xFFFF2D92, 0xFF64D2FF, 0xFFFFD60A, 0xFF30B0C7, 0xFFFF9500, 0xFFFF9F0A, 0xFF34C759, 0xFFBF5AF2, 0xFFFF2D92};
        int[] icons = {D.MOON, D.LOCK, D.BELL, D.CHAT, D.CAMERA, D.GALLERY, D.NOTE, D.NOTE, D.SPEAKER, D.HEADPHONES, D.STAR, D.NOTE, D.QUEUE, D.CHAT,
                D.GLOBE, D.PIN, D.STEPS, D.STEPS, D.STAR, D.BOLT};
        Component about = Component.translatable("celular.settings.about").withStyle(ChatFormatting.BOLD);
        java.util.List<net.minecraft.util.FormattedCharSequence> aboutLines = f.split(Component.translatable("celular.settings.about_text"),
                (int) ((x1 - x0 - 4) / 0.75F));
        int content = 6 + 28 + TOGGLES.length * 22 + 10 + 11 + aboutLines.size() * 8 + 6;
        scroll.update(content, s.cy1 - top);
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int y = top + 6 - scroll.off();
        // fondo de pantalla
        D.rr(g, x0, y, x1, y + 22, 9, s.card());
        boolean hw = s.in(mx, my, x0, Math.max(y, top), x1, y + 22);
        D.rr(g, x0 + 4, y + 4, x0 + 18, y + 18, 4, 0xFF5E5CE6);
        D.icon(g, D.WALLPAPER, x0 + 5, y + 5, 12, 0xFFFFFFFF);
        D.label(g, f, Component.translatable("celular.settings.wallpaper"), x0 + 23, y + 11, x1 - x0 - 40, hw ? s.accent() : s.fg(), 0.88F);
        D.icon(g, D.NEXT, x1 - 12, y + 6, 10, s.sub());
        hitIn(x0, y, x1, y + 22, top, s.cy1, () -> {
            walls = true;
            scroll.reset();
        });
        y += 28;
        D.rr(g, x0, y, x1, y + TOGGLES.length * 22, 9, s.card());
        for (int i = 0; i < TOGGLES.length; i++) {
            int ry = y + i * 22;
            D.rr(g, x0 + 4, ry + 4, x0 + 18, ry + 18, 4, colors[i]);
            D.icon(g, icons[i], x0 + 5, ry + 5, 12, 0xFFFFFFFF);
            // en una línea si cabe; si no, en dos (en pantallas de 240 de alto antes se cortaban casi todos: "Notificatio…")
            D.label(g, f, Component.translatable("celular.settings." + TOGGLES[i]), x0 + 23, ry + 11, x1 - x0 - 52, s.fg(), 0.88F);
            boolean on = value(i);
            int sx = x1 - 26, sy = ry + 6;
            Anim.toggle(g, sx, sy, on, "set:" + TOGGLES[i]);
            if (i < TOGGLES.length - 1) {
                D.hair(g, x0 + 23, ry + 21, x1, s.line());
            }
            int ti = i;
            hitIn(x0, ry, x1, ry + 22, top, s.cy1, () -> flip(ti));
        }
        y += TOGGLES.length * 22 + 10;
        // acerca de
        g.drawString(f, about, x0 + 2, y, s.sub(), false);
        y += 11;
        for (net.minecraft.util.FormattedCharSequence l : aboutLines) {
            g.push();
            g.translate(x0 + 2, y, 0);
            g.scale(0.75F, 0.75F, 1);
            g.drawString(f, l, 0, 0, s.sub(), false);
            g.pop();
            y += 8;
        }
        g.noScissor();
    }

    private void drawWalls(G g, int mx, int my) {
        int top = header(g, "celular.settings.wallpaper", true, mx, my);
        int gap = 6, c = (s.dw() - 14 - 2 * gap) / 3, ch = Math.round(c * 2F), rows = (D.WALL_COUNT + 2) / 3;
        scroll.update(rows * (ch + gap) + 40, s.cy1 - top);
        g.scissor(s.dx0, top, s.dx1, s.cy1);
        int y0 = top + 4 - scroll.off();
        for (int k = 0; k < D.WALL_COUNT; k++) {
            int i = (k + D.WALL_CALIDO) % D.WALL_COUNT;          // primero los nuevos
            int x = s.dx0 + 7 + (k % 3) * (c + gap), y = y0 + (k / 3) * (ch + gap);
            if (y > s.cy1 || y + ch < top) {
                continue;
            }
            D.wallMini(g, i, x, y, c, ch, 6);
            if (Prefs.wallpaper == i) {
                D.rrLine(g, x - 2, y - 2, x + c + 2, y + ch + 2, 8, 1.2F, s.accent());
            } else if (s.in(mx, my, x, y, x + c, y + ch)) {
                D.rr(g, x, y, x + c, y + ch, 6, 0x30FFFFFF);
            }
            hitIn(x, y, x + c, y + ch, top, s.cy1, () -> {
                Prefs.wallpaper = i;
                Prefs.save();
            });
        }
        centered(g, Component.translatable("celular.settings.wallpaper_photo"), y0 + rows * (ch + gap) + 4, s.sub());
        g.noScissor();
    }

    @Override
    boolean click(double x, double y, int b) {
        if (walls) {
            if (headerArrow(x, y)) {
                walls = false;
                scroll.reset();
                ClientHooks.tap();
                return true;
            }
            clickHits(x, y);
            return true;
        }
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

    @Override
    boolean back() {
        if (walls) {
            walls = false;
            scroll.reset();
            return true;
        }
        return false;
    }
}
