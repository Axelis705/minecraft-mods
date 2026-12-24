package com.celular.client;

import com.celular.plat.Ids;
import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Dibujos que usan todas las pantallas del celular: rectángulos redondeados, iconos, caras de jugadores, colores. */
public final class D {
    public static final ResourceLocation APPS = Ids.mod("textures/gui/apps.png");
    public static final ResourceLocation UI = Ids.mod("textures/gui/ui.png");
    public static final ResourceLocation WALLS = Ids.mod("textures/gui/wallpapers.png");
    /** Cuántos fondos trae el celular (en wallpapers.png, 6 por fila, de 360 × 780). */
    public static final int WALL_COUNT = 12;
    public static final int WALL_W = 360, WALL_H = 780;
    /** Fondos nuevos: cálido (el de fábrica), durazno, navidad y nevada. */
    public static final int WALL_CALIDO = 8;

    // iconos de ui.png (96 × 96 cada uno, 8 por fila; el orden es el de herramientas/fuentes/iconos.txt)
    public static final int HEART = 0, HEART_FULL = 1, HOME = 2, PLUS = 3, USER = 4, CALL = 5, HANGUP = 6, CAMERA = 7, SWITCH = 8,
            TRASH = 9, BACK = 10, SEND = 11, STAR = 12, WIFI = 13, BATTERY = 14, SIGNAL = 15, GALLERY = 16, GEAR = 17, MIC = 18,
            BELL = 19, CLOCK = 20, PEOPLE = 21, CLOSE = 22, WALLPAPER = 23, NEXT = 24, PLAY = 25, PAUSE = 26, PREV = 27, SKIP = 28,
            SHUFFLE = 29, REPEAT = 30, REPEAT1 = 31, FOLDER = 32, NOTE = 33, VOL_LOW = 34, VOL_HIGH = 35, REFRESH = 36, DOWN = 37, SUN = 38,
            MOON = 39, RAIN = 40, STORM = 41, CLOUD = 42, PIN = 43, NAV = 44, SKULL = 45, LOCK = 46, SLIDERS = 47, UPLOAD = 48, SPEAKER = 49,
            HEADPHONES = 50, GLOBE = 51, CROWN = 52, THUMB = 53, DOWNLOAD = 54, QUEUE = 55, CHAT = 56, MAP = 57, NOTES = 58, FLASH = 59,
            WALLET = 60, STOPWATCH = 61, ALARM = 62, LINK = 63,
            SEARCH = 64, LYRICS = 65, STEPS = 66, PICK = 67, SWORD = 68, FLAME = 69, TROPHY = 70, CHART = 71, TARGET = 72, WAVE = 73,
            MONITOR = 74, CAST = 75, JUMP = 76, MEDAL = 77, CALENDAR = 78, WING = 79, CHECK = 80, PALETTE = 81, WAND = 82, BOLT = 83, DROP = 84, UNDO = 85, STORE = 86;
    // apps de apps.png (192 × 192 cada una, 8 por fila)
    public static final int APP_INSTA = 0, APP_CAMERA = 1, APP_GALLERY = 2, APP_PHONE = 3, APP_PATREON = 4, APP_SETTINGS = 5, APP_MUSIC = 6,
            APP_WEATHER = 7, APP_COMPASS = 8, APP_CALC = 9, APP_FLASH = 10, APP_MESSAGES = 11, APP_NOTES = 12, APP_MAP = 13, APP_WALLET = 14,
            APP_ACTIVITY = 15, APP_SHOP = 16, APP_PET = 17, APP_BOOM = 18, APP_SLEEP = 19, APP_MOBDEX = 20, APP_XCRAFT = 21, APP_FUNDAS = 22, APP_STORE = 23, APP_DOODLE = 24, APP_DRAFT = 25;

    private D() {
    }

    public static void rr(G g, float x0, float y0, float x1, float y1, float r, int c) {
        Nitido.rr(g, x0, y0, x1, y1, r, c);
    }

    /** Borde fino de un rectángulo redondeado. */
    public static void rrLine(G g, float x0, float y0, float x1, float y1, float r, int c) {
        Nitido.borde(g, x0, y0, x1, y1, r, 0.5F, c);
    }

    public static void rrLine(G g, float x0, float y0, float x1, float y1, float r, float grosor, int c) {
        Nitido.borde(g, x0, y0, x1, y1, r, grosor, c);
    }

    /** Rayita finísima para separar renglones. */
    public static void hair(G g, float x0, float y, float x1, int c) {
        Nitido.raya(g, x0, y, x1, c);
    }

    /** Sombra suave debajo de una tarjeta. */
    public static void shadow(G g, float x0, float y0, float x1, float y1, float r, float blur, int c) {
        Nitido.sombra(g, x0, y0, x1, y1, r, blur, c);
    }

    /** Redondea las esquinas de algo ya dibujado, pintándolas del color de atrás. */
    public static void round(G g, float x0, float y0, float x1, float y1, float r, int atras) {
        Nitido.hueco(g, x0, y0, x1, y1, r, atras);
    }

    public static void circle(G g, float cx, float cy, float rad, int c) {
        rr(g, cx - rad, cy - rad, cx + rad, cy + rad, rad, c);
    }

    /** Un anillo (o un pedazo, de 0 a 1, desde arriba y en el sentido del reloj) de radio {@code r} y grosor {@code t}, con puntas redondas. */
    public static void arc(G g, float cx, float cy, float r, float t, float frac, int c) {
        if (frac <= 0.001F) {
            return;
        }
        int q = Math.min(720, Math.round(frac * 720));
        Nitido.dibujo(g, "arco:" + t + ":" + q, cx - r, cy - r, 2 * r, 2 * r, c, d -> {
            d.setStroke(new java.awt.BasicStroke(t, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            float m = r - t / 2;
            d.draw(q >= 720 ? new java.awt.geom.Ellipse2D.Float(t / 2, t / 2, 2 * m, 2 * m)
                    : new java.awt.geom.Arc2D.Float(t / 2, t / 2, 2 * m, 2 * m, 90, -q / 2F, java.awt.geom.Arc2D.OPEN));
        });
    }

    /** Un polígono con los puntos x, y, x, y... */
    static java.awt.Shape poly(float... p) {
        java.awt.geom.Path2D.Float s = new java.awt.geom.Path2D.Float();
        for (int i = 2; i < p.length; i += 2) {
            s.append(new java.awt.geom.Line2D.Float(p[i - 2], p[i - 1], p[i], p[i + 1]), i > 2);
        }
        s.closePath();
        return s;
    }

    /** Una flecha de navegación que apunta hacia {@code rad} (0 = arriba, en el sentido del reloj), con orilla de otro color. */
    public static void arrow(G g, float cx, float cy, float r, double rad, int c, int orilla) {
        int q = Math.floorMod((int) Math.round(Math.toDegrees(rad) / 2), 180);
        for (int i = orilla == 0 ? 1 : 0; i < 2; i++) {
            float z = i == 0 ? 1F : orilla == 0 ? 1F : 0.72F;
            Nitido.dibujo(g, "flecha:" + q + ":" + i, cx - r, cy - r, 2 * r, 2 * r, i == 0 ? orilla : c, d -> {
                d.translate(r, r);
                d.rotate(Math.toRadians(q * 2));
                java.awt.Shape p = poly(0, -0.92F * r * z, 0.66F * r * z, 0.74F * r * z, 0, 0.42F * r * z, -0.66F * r * z, 0.74F * r * z);
                d.setStroke(new java.awt.BasicStroke(0.14F * r, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                d.fill(p);
                d.draw(p);
            });
        }
    }

    public static void icon(G g, int idx, int x, int y, int size, int argb) {
        Nitido.imagen(g, UI, (idx % 8) * 96, (idx / 8) * 96, 96, 96, x, y, size, size, 0, argb);
    }

    public static void app(G g, int idx, int x, int y, int size) {
        Nitido.imagen(g, APPS, (idx % 8) * 192, (idx / 8) * 192, 192, 192, x, y, size, size, 0, 0xFFFFFFFF);
    }

    /** El fondo de pantalla {@code i} recortado al centro para llenar el recuadro. */
    public static void wall(G g, int i, int x, int y, int w, int h) {
        int uw = Math.min(WALL_W, Math.round(WALL_H * (w / (float) h)));
        g.blit(WALLS, x, y, w, h, (i % 6) * WALL_W + (WALL_W - uw) / 2F, (i / 6) * WALL_H, uw, WALL_H, WALL_W * 6, WALL_H * 2);
    }

    /** Muestra chiquita de un fondo, con las esquinas redondas. */
    public static void wallMini(G g, int i, float x, float y, float w, float h, float r) {
        int uw = Math.min(WALL_W, Math.round(WALL_H * (w / h)));
        Nitido.imagen(g, WALLS, (i % 6) * WALL_W + (WALL_W - uw) / 2, (i / 6) * WALL_H, uw, WALL_H, x, y, w, h, r, 0xFFFFFFFF);
    }

    public static ResourceLocation skin(UUID id) {
        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        PlayerInfo info = conn != null && id != null ? conn.getPlayerInfo(id) : null;
        UUID u = id == null ? new UUID(0, 0) : id;
        //#if MC >= 26.1
        //$$ return info != null ? info.getSkin().body().texturePath() : DefaultPlayerSkin.get(u).body().texturePath();
        //#elif MC >= 1.20.2
        //$$ return info != null ? info.getSkin().texture() : DefaultPlayerSkin.get(u).texture();
        //#else
        return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(u);
        //#endif
    }

    /** La cara del jugador (con su "sombrero"). */
    public static void face(G g, UUID id, int x, int y, int size) {
        ResourceLocation s = skin(id);
        g.blit(s, x, y, size, size, 8, 8, 8, 8, 64, 64);
        g.blit(s, x, y, size, size, 40, 8, 8, 8, 64, 64);
    }

    /** Cara con un marco redondeado alrededor. */
    public static void faceRound(G g, UUID id, int x, int y, int size, int ring) {
        rr(g, x - 1, y - 1, x + size + 1, y + size + 1, Math.max(2, size / 4), ring);
        face(g, id, x, y, size);
        round(g, x, y, x + size, y + size, Math.max(2, size / 4F), ring);
    }

    /**
     * Escribe {@code s} a escala {@code max}, o más chico si no cabe en {@code w} (hasta {@code min}; si aun así no cabe, se corta con
     * "…"). {@code x} es el borde izquierdo, o el centro si {@code center}. Para que nada se salga de la pantalla en celulares chicos.
     */
    public static float fit(G g, Font f, String s, float x, float y, float max, float min, int w, int color, boolean shadow, boolean center) {
        int tw = f.width(s);
        float sc = tw <= 0 ? max : Math.max(min, Math.min(max, w / (float) tw));
        String t = tw * sc > w + 0.5F ? cut(f, s, (int) (w / sc)) : s;
        g.push();
        g.translate(x, y + (max - sc) * 3.5F, 0);          // si se achica, queda centrado a la misma altura
        g.scale(sc, sc, 1);
        g.drawString(f, t, center ? -f.width(t) / 2 : 0, 0, color, shadow);
        g.pop();
        return sc;
    }

    /**
     * Un texto en una línea centrada en {@code yMid} (escala {@code max}, o hasta un 20% más chico); si no cabe, en dos líneas a escala
     * 0.65 (lo que siga se corta). Para filas y tarjetas en celulares chicos.
     */
    public static void label(G g, Font f, net.minecraft.network.chat.Component text, float x, float yMid, int w, int color, float max) {
        int tw = f.width(text);
        float sc = tw <= 0 ? max : Math.min(max, w / (float) tw);
        String str = text.getString();
        // una línea si se lee bien; una sola palabra larga nunca se parte a la mitad ("Notification" / "s"): se achica
        if (sc >= Math.min(max * 0.8F, 0.7F) || str.indexOf(' ') < 0) {
            float k = Math.max(0.5F, sc);
            fit(g, f, str, x, yMid - 4 * k, k, k, w, color, false, false);
            return;
        }
        float s2 = Math.min(max, 0.65F);
        java.util.List<net.minecraft.util.FormattedCharSequence> lines = f.split(text, (int) (w / s2));
        while (lines.size() > 2 && s2 > 0.5F) {
            s2 -= 0.05F;                        // antes de cortar el final, un poco más chico
            lines = f.split(text, (int) (w / s2));
        }
        int n = Math.min(2, lines.size());
        float y = yMid - (n * 9 * s2) / 2F;
        for (int k = 0; k < n; k++) {
            g.push();
            g.translate(x, y + k * 9 * s2, 0);
            g.scale(s2, s2, 1);
            g.drawString(f, lines.get(k), 0, 0, color, false);
            g.pop();
        }
    }

    public static String cut(Font f, String s, int w) {
        if (f.width(s) <= w) {
            return s;
        }
        return f.plainSubstrByWidth(s, Math.max(0, w - f.width("…"))) + "…";
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return (int) (aa + (ba - aa) * t) << 24 | (int) (ar + (br - ar) * t) << 16 | (int) (ag + (bg - ag) * t) << 8 | (int) (ab + (bb - ab) * t);
    }

    public static int alpha(int c, float a) {
        return Math.max(0, Math.min(255, (int) ((c >>> 24) * a))) << 24 | (c & 0xFFFFFF);
    }

    public static float easeOut(float t) {
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    public static float easeBack(float t) {
        t = Math.max(0, Math.min(1, t));
        float c1 = 1.70158F, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }

    /** "ahora", "hace 5 min", "hace 2 h", "hace 3 d". */
    public static net.minecraft.network.chat.Component ago(long time) {
        long s = Math.max(0, (System.currentTimeMillis() - time) / 1000);
        if (s < 60) {
            return net.minecraft.network.chat.Component.translatable("celular.time.now");
        }
        if (s < 3600) {
            return net.minecraft.network.chat.Component.translatable("celular.time.min", s / 60);
        }
        if (s < 86400) {
            return net.minecraft.network.chat.Component.translatable("celular.time.hour", s / 3600);
        }
        return net.minecraft.network.chat.Component.translatable("celular.time.day", s / 86400);
    }

    /** Color HSV (h en grados, s y v de 0 a 1) a ARGB opaco. */
    public static int hsv(float h, float sat, float v) {
        float c = v * sat, x = c * (1 - Math.abs((h / 60F) % 2 - 1)), m = v - c;
        float r, g, b;
        int k = (int) Math.floor(Math.floorMod((int) h, 360) / 60F);
        switch (k) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        return 0xFF000000 | Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
    }

    /** Portada de una canción: degradado de su color con una nota (las canciones de la carpeta no traen imagen). */
    public static void cover(G g, int hue, int x, int y, int size, int r) {
        int a = hsv(hue, 0.65F, 0.95F), b = hsv(hue + 40, 0.75F, 0.55F);
        if (r > 0) {
            rr(g, x, y, x + size, y + size, r, b);
            rr(g, x + 1, y + 1, x + size - 1, y + size * 2 / 3, Math.max(1, r - 1), mix(a, b, 0.25F));
        } else {
            g.fillGradient(x, y, x + size, y + size, a, b);
        }
        int is = Math.max(6, size * 5 / 9);
        icon(g, NOTE, x + (size - is) / 2, y + (size - is) / 2, is, 0xE6FFFFFF);
    }

    public static String clock(int secs) {
        return String.format(java.util.Locale.ROOT, "%d:%02d", secs / 60, secs % 60);
    }
}
