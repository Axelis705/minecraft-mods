package com.celular.client;

import com.celular.Celular;
import com.celular.plat.Ids;
import com.celular.plat.client.G;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * El "dibujante nítido": hace la letra, las esquinas redondas, los iconos y las sombras al tamaño exacto en píxeles del monitor (no en
 * los píxeles grandes de la interfaz de Minecraft), para que el celular se vea liso como uno de verdad. Cada dibujo se guarda como
 * textura blanca que luego se tiñe; las que no se usan en un rato se borran.
 */
final class Nitido {
    private Nitido() {
    }

    /** Tamaño de la letra (en unidades de la interfaz): con este, las mayúsculas miden 7 como las de Minecraft. */
    private static final float EM = 9.4F;

    // ------------------------------------------------------------------ texturas guardadas

    private record Clave(String tipo, int a, int b, int c, int d, int e) {
    }

    private static final class Tx {
        ResourceLocation rl;
        int w, h, base;
        long uso;
    }

    private static final Map<Clave, Tx> CACHE = new LinkedHashMap<>(512, 0.75F, true);
    private static final Map<ResourceLocation, BufferedImage> FUENTES = new HashMap<>();
    private static int cuenta;
    /** Píxeles guardados en total (para no llenar la memoria de video). */
    private static long pixeles;
    private static long limpiado;

    private static Tx buscar(Clave k) {
        Tx t = CACHE.get(k);
        if (t != null) {
            t.uso = System.currentTimeMillis();
        }
        return t;
    }

    private static Tx guardar(Clave k, BufferedImage bi) {
        int w = bi.getWidth(), h = bi.getHeight();
        NativeImage n = new NativeImage(w, h, false);
        int[] px = bi.getRGB(0, 0, w, h, null, 0, w);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Tex.set(n, x, y, px[y * w + x]);
            }
        }
        Tx t = new Tx();
        t.w = w;
        t.h = h;
        t.rl = Tex.upload(Ids.mod("nitido/" + cuenta++), n);
        t.uso = System.currentTimeMillis();
        CACHE.put(k, t);
        pixeles += (long) w * h;
        limpiar();
        return t;
    }

    /** Borra lo que lleva rato sin usarse (nunca lo de este cuadro: en las versiones nuevas se dibuja un poco después). */
    private static void limpiar() {
        long now = System.currentTimeMillis();
        if (CACHE.size() < 700 && pixeles < 12_000_000 || now - limpiado < 1000) {
            return;
        }
        limpiado = now;
        for (Iterator<Tx> it = CACHE.values().iterator(); it.hasNext() && (CACHE.size() > 450 || pixeles > 8_000_000); ) {
            Tx t = it.next();
            if (now - t.uso < 4000) {
                break;                       // van de la menos usada a la más usada
            }
            Tex.release(t.rl);
            pixeles -= (long) t.w * t.h;
            it.remove();
        }
    }

    // ------------------------------------------------------------------ de unidades de la interfaz a píxeles del monitor

    private static float gs = 1, a = 1, tx, ty;
    /** Píxeles del monitor por unidad, contando la escala que lleve puesta el dibujo. */
    private static float s = 1;
    private static boolean recto = true;

    private static void medir(G g) {
        float[] m = g.matriz();
        gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
        recto = Math.abs(m[1]) < 1e-4F && m[0] > 0;
        a = Math.max(1e-4F, recto ? m[0] : (float) Math.hypot(m[0], m[1]));
        tx = m[2];
        ty = m[3];
        s = a * gs;
    }

    /** Desde aquí se dibuja en píxeles del monitor. Si está girado, el origen es el del dibujo (sin ajustar a los píxeles). */
    private static void entrar(G g) {
        g.push();
        if (recto) {
            g.translate(-tx / a, -ty / a, 0);
        }
        g.scale(1F / s, 1F / s, 1F);
    }

    private static int px(float x) {
        return Math.round(recto ? tx * gs + x * s : x * s);
    }

    private static int py(float y) {
        return Math.round(recto ? ty * gs + y * s : y * s);
    }

    // ------------------------------------------------------------------ rectángulos redondeados

    private static int gris(double cov) {
        return (int) Math.round(Math.max(0, Math.min(1, cov)) * 255) << 24 | 0xFFFFFF;
    }

    /** Un disco de radio r (tipo "disco"), un aro de grosor t ("aro") o lo de afuera del disco ("hueco"). */
    private static Tx forma(String tipo, int r, int t) {
        Clave k = new Clave(tipo, r, t, 0, 0, 0);
        Tx x = buscar(k);
        if (x != null) {
            return x;
        }
        int n = 2 * r;
        BufferedImage bi = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                double d = Math.hypot(i + 0.5 - r, j + 0.5 - r), in = r - d + 0.5;
                double c = switch (tipo) {
                    case "aro" -> Math.min(in, 1) - Math.max(0, Math.min(1, r - t - d + 0.5));
                    case "hueco" -> 1 - Math.max(0, Math.min(1, in));
                    default -> in;
                };
                bi.setRGB(i, j, gris(c));
            }
        }
        return guardar(k, bi);
    }

    private static void esquinas(G g, Tx t, int x0, int y0, int x1, int y1, int r, int c) {
        g.blitTint(t.rl, x0, y0, r, r, 0, 0, r, r, t.w, t.h, c);
        g.blitTint(t.rl, x1 - r, y0, r, r, t.w - r, 0, r, r, t.w, t.h, c);
        g.blitTint(t.rl, x0, y1 - r, r, r, 0, t.h - r, r, r, t.w, t.h, c);
        g.blitTint(t.rl, x1 - r, y1 - r, r, r, t.w - r, t.h - r, r, r, t.w, t.h, c);
    }

    static void rr(G g, float x0, float y0, float x1, float y1, float rad, int c) {
        if (c >>> 24 == 0 || x1 <= x0 || y1 <= y0) {
            return;
        }
        medir(g);
        int ax = px(x0), ay = py(y0), bx = Math.max(ax + 1, px(x1)), by = Math.max(ay + 1, py(y1));
        int r = Math.min(Math.round(rad * s), Math.min(bx - ax, by - ay) / 2);
        entrar(g);
        if (r < 1) {
            g.fill(ax, ay, bx, by, c);
        } else {
            if (ax + r < bx - r) {
                g.fill(ax + r, ay, bx - r, by, c);
            }
            if (ay + r < by - r) {
                g.fill(ax, ay + r, ax + r, by - r, c);
                g.fill(bx - r, ay + r, bx, by - r, c);
            }
            esquinas(g, forma("disco", r, 0), ax, ay, bx, by, r, c);
        }
        g.pop();
    }

    /** El borde (de {@code grosor} unidades) de un rectángulo redondeado. */
    static void borde(G g, float x0, float y0, float x1, float y1, float rad, float grosor, int c) {
        medir(g);
        int ax = px(x0), ay = py(y0), bx = Math.max(ax + 1, px(x1)), by = Math.max(ay + 1, py(y1));
        int r = Math.max(1, Math.min(Math.round(rad * s), Math.min(bx - ax, by - ay) / 2)), t = Math.max(1, Math.min(r, Math.round(grosor * s)));
        entrar(g);
        if (ax + r < bx - r) {
            g.fill(ax + r, ay, bx - r, ay + t, c);
            g.fill(ax + r, by - t, bx - r, by, c);
        }
        if (ay + r < by - r) {
            g.fill(ax, ay + r, ax + t, by - r, c);
            g.fill(bx - t, ay + r, bx, by - r, c);
        }
        esquinas(g, forma("aro", r, t), ax, ay, bx, by, r, c);
        g.pop();
    }

    /** Pinta solo las esquinas de afuera de un rectángulo redondeado (para redondear lo que ya está dibujado). */
    static void hueco(G g, float x0, float y0, float x1, float y1, float rad, int c) {
        medir(g);
        int ax = px(x0), ay = py(y0), bx = px(x1), by = py(y1);
        int r = Math.min(Math.round(rad * s), Math.min(bx - ax, by - ay) / 2);
        if (r < 1) {
            return;
        }
        entrar(g);
        esquinas(g, forma("hueco", r, 0), ax, ay, bx, by, r, c);
        g.pop();
    }

    /** Una rayita finísima (de un píxel del monitor, o casi) de x0 a x1. */
    static void raya(G g, float x0, float y, float x1, int c) {
        medir(g);
        int t = Math.max(1, Math.round(s * 0.3F)), ax = px(x0), ay = py(y), bx = px(x1);
        entrar(g);
        g.fill(ax, ay, bx, ay + t, c);
        g.pop();
    }

    /** Sombra suave de un rectángulo redondeado; {@code b} es qué tanto se difumina. */
    static void sombra(G g, float x0, float y0, float x1, float y1, float rad, float b, int c) {
        medir(g);
        int ax = px(x0), ay = py(y0), bx = px(x1), by = py(y1);
        int f = Math.max(1, Math.round(b * s)), r = Math.max(f, Math.round(rad * s)), n = r + f;
        r = Math.min(r, Math.min(bx - ax, by - ay) / 2);
        n = r + f;
        if (r < 1) {
            return;
        }
        Clave k = new Clave("sombra", r, f, 0, 0, 0);
        Tx t = buscar(k);
        if (t == null) {
            int m = 2 * n;
            BufferedImage bi = new BufferedImage(m, m, BufferedImage.TYPE_INT_ARGB);
            for (int j = 0; j < m; j++) {
                for (int i = 0; i < m; i++) {
                    double d = Math.hypot(i + 0.5 - n, j + 0.5 - n) - r;       // < 0 adentro
                    double q = Math.max(0, Math.min(1, (f - d) / (2.0 * f)));
                    bi.setRGB(i, j, gris(q * q * (3 - 2 * q)));
                }
            }
            t = guardar(k, bi);
        }
        ax -= f;
        ay -= f;
        bx += f;
        by += f;
        entrar(g);
        esquinas(g, t, ax, ay, bx, by, n, c);
        int w = bx - ax - 2 * n, h = by - ay - 2 * n;
        if (w > 0) {
            g.blitTint(t.rl, ax + n, ay, w, n, n, 0, 1, n, t.w, t.h, c);
            g.blitTint(t.rl, ax + n, by - n, w, n, n, n, 1, n, t.w, t.h, c);
        }
        if (h > 0) {
            g.blitTint(t.rl, ax, ay + n, n, h, 0, n, n, 1, t.w, t.h, c);
            g.blitTint(t.rl, bx - n, ay + n, n, h, n, n, n, 1, t.w, t.h, c);
        }
        if (w > 0 && h > 0) {
            g.fill(ax + n, ay + n, bx - n, by - n, c);
        }
        g.pop();
    }

    // ------------------------------------------------------------------ imágenes e iconos

    static BufferedImage fuente(ResourceLocation rl) {
        BufferedImage bi = FUENTES.get(rl);
        if (bi == null) {
            try (InputStream in = Minecraft.getInstance().getResourceManager().getResource(rl).orElseThrow().open()) {
                BufferedImage q = javax.imageio.ImageIO.read(in);
                bi = new BufferedImage(q.getWidth(), q.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D d = bi.createGraphics();
                d.drawImage(q, 0, 0, null);
                d.dispose();
            } catch (Exception ex) {
                Celular.LOGGER.warn("No se pudo leer {}", rl, ex);
                bi = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            }
            FUENTES.put(rl, bi);
        }
        return bi;
    }

    /** Achica (promediando) o agranda (suave) un pedazo de imagen al tamaño exacto. */
    private static BufferedImage escalar(BufferedImage src, int u, int v, int cw, int ch, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        u = Math.max(0, Math.min(u, src.getWidth() - 1));
        v = Math.max(0, Math.min(v, src.getHeight() - 1));
        cw = Math.min(cw, src.getWidth() - u);
        ch = Math.min(ch, src.getHeight() - v);
        int[] p = src.getRGB(u, v, cw, ch, null, 0, cw);
        double kx = cw / (double) w, ky = ch / (double) h;
        for (int j = 0; j < h; j++) {
            double y0 = j * ky, y1 = y0 + ky;
            if (ky < 1) {
                y0 = Math.max(0, Math.min(ch - 1, y0 + ky / 2 - 0.5));
                y1 = y0 + 1;
            }
            for (int i = 0; i < w; i++) {
                double x0 = i * kx, x1 = x0 + kx;
                if (kx < 1) {
                    x0 = Math.max(0, Math.min(cw - 1, x0 + kx / 2 - 0.5));
                    x1 = x0 + 1;
                }
                double sa = 0, sr = 0, sg = 0, sb = 0, sw = 0;
                for (int y = (int) y0; y < Math.min(ch, Math.ceil(y1 - 1e-6)); y++) {
                    double wy = Math.min(y1, y + 1) - Math.max(y0, y);
                    for (int x = (int) x0; x < Math.min(cw, Math.ceil(x1 - 1e-6)); x++) {
                        double q = wy * (Math.min(x1, x + 1) - Math.max(x0, x));
                        int c = p[y * cw + x];
                        double al = (c >>> 24) * q;
                        sa += al;
                        sr += (c >> 16 & 255) * al;
                        sg += (c >> 8 & 255) * al;
                        sb += (c & 255) * al;
                        sw += q;
                    }
                }
                int c = sa <= 0 ? 0xFFFFFF : (int) Math.round(sa / sw) << 24 | (int) Math.round(sr / sa) << 16 | (int) Math.round(sg / sa) << 8
                        | (int) Math.round(sb / sa);
                out.setRGB(i, j, c);
            }
        }
        return out;
    }

    /** Un pedazo (u, v, cw × ch) de una imagen del mod en (x, y, w × h), teñido y, si se pide, con las esquinas redondas. */
    static void imagen(G g, ResourceLocation rl, int u, int v, int cw, int ch, float x, float y, float w, float h, float rad, int c) {
        medir(g);
        int ax = px(x), ay = py(y), W = Math.max(1, Math.round(w * s)), H = Math.max(1, Math.round(h * s)), r = Math.min(Math.round(rad * s), Math.min(W, H) / 2);
        Clave k = new Clave(rl.getPath(), u, v, W, H, r);
        Tx t = buscar(k);
        if (t == null) {
            BufferedImage bi = escalar(fuente(rl), u, v, cw, ch, W, H);
            for (int j = 0; j < r; j++) {
                for (int i = 0; i < r; i++) {
                    double q = Math.max(0, Math.min(1, r - Math.hypot(i + 0.5 - r, j + 0.5 - r) + 0.5));
                    if (q < 1) {
                        for (int e = 0; e < 4; e++) {
                            int qx = (e & 1) == 0 ? i : W - 1 - i, qy = (e & 2) == 0 ? j : H - 1 - j, o = bi.getRGB(qx, qy);
                            bi.setRGB(qx, qy, (int) Math.round((o >>> 24) * q) << 24 | (o & 0xFFFFFF));
                        }
                    }
                }
            }
            t = guardar(k, bi);
        }
        entrar(g);
        g.blitTint(t.rl, ax, ay, W, H, 0, 0, W, H, W, H, c);
        g.pop();
    }

    /**
     * Un dibujo cualquiera con orillas lisas (anillos, agujas, la luna). {@code pinta} dibuja en unidades de la interfaz dentro de w × h;
     * {@code clave} debe cambiar cuando cambie el dibujo.
     */
    static void dibujo(G g, String clave, float x, float y, float w, float h, int c, java.util.function.Consumer<Graphics2D> pinta) {
        medir(g);
        int W = Math.max(1, Math.round(w * s)), H = Math.max(1, Math.round(h * s)), ax = px(x), ay = py(y);
        Clave k = new Clave("d:" + clave, W, H, 0, 0, 0);
        Tx t = buscar(k);
        if (t == null) {
            BufferedImage bi = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            Graphics2D d = bi.createGraphics();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            d.scale(W / (double) w, H / (double) h);
            d.setColor(java.awt.Color.WHITE);
            pinta.accept(d);
            d.dispose();
            t = guardar(k, bi);
        }
        entrar(g);
        g.blitTint(t.rl, ax, ay, W, H, 0, 0, W, H, W, H, c);
        g.pop();
    }

    // ------------------------------------------------------------------ letra

    private static java.awt.Font media, negrita;
    private static boolean probada;
    private static final FontRenderContext FRC = new FontRenderContext(new AffineTransform(), true, true);
    private static final Map<Integer, Float> ANCHOS = new HashMap<>();

    /** La letra gruesa, para escribir en una foto (null si no se pudo cargar). */
    static java.awt.Font gruesa() {
        return hayLetra() ? negrita : null;
    }

    /** ¿Se pudo cargar la letra del celular? (si no, se usa la de Minecraft). */
    static boolean hayLetra() {
        if (!probada) {
            probada = true;
            try {
                media = leer("media");
                negrita = leer("negrita");
                raster("Aa", false, 20);
            } catch (Throwable ex) {
                Celular.LOGGER.warn("No se pudo cargar la letra del celular; se usa la de Minecraft", ex);
                media = null;
            }
        }
        return media != null;
    }

    /** La letra negrita a ese tamaño, para dibujar con Java (o una del sistema si no se pudo leer). */
    static java.awt.Font negrita(float tam) {
        return hayLetra() ? negrita.deriveFont(tam) : new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, Math.round(tam));
    }

    private static java.awt.Font leer(String n) throws Exception {
        try (InputStream in = Nitido.class.getResourceAsStream("/assets/celular/letra/" + n + ".ttf")) {
            return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in);
        }
    }

    private static boolean tiene(int cp) {
        return media.canDisplay(cp);
    }

    /** Ancho de una letra (los símbolos que la letra no trae, como el japonés, van con la de Minecraft). */
    static float ancho(int cp, Style st) {
        boolean b = st != null && st.isBold();
        int k = cp << 1 | (b ? 1 : 0);
        Float w = ANCHOS.get(k);
        if (w == null) {
            String c = new String(Character.toChars(cp));
            w = tiene(cp) ? (float) (b ? negrita : media).deriveFont(200F).getStringBounds(c, FRC).getWidth() / 200F * EM
                    : (float) Minecraft.getInstance().font.width(c);
            ANCHOS.put(k, w);
        }
        return w;
    }

    private static BufferedImage raster(String t, boolean b, float tam) {
        java.awt.Font f = (b ? negrita : media).deriveFont(tam);
        int w = (int) Math.ceil(f.getStringBounds(t, FRC).getWidth()) + 4, base = (int) Math.ceil(tam * 1.02F) + 1, h = base + (int) Math.ceil(tam * 0.32F) + 1;
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D d = bi.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        d.setColor(java.awt.Color.WHITE);
        d.setFont(f);
        d.drawString(t, 2F, (float) base);
        d.dispose();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                bi.setRGB(x, y, bi.getRGB(x, y) | 0xFFFFFF);
            }
        }
        return bi;
    }

    /** Un pedazo de texto del mismo estilo. */
    private static final class Tramo {
        final StringBuilder t = new StringBuilder();
        boolean bold, under, strike, mc;
        int color;
        float ancho;
    }

    /** Escribe {@code seq} con la letra del celular (x, y: arriba a la izquierda, como la de Minecraft). Devuelve la x donde termina. */
    static int texto(G g, FormattedCharSequence seq, float x, float y, int color, boolean shadow) {
        java.util.List<Tramo> l = new java.util.ArrayList<>();
        seq.accept((i, st, cp) -> {
            boolean mc = !tiene(cp);
            int c = st.getColor() == null ? color : color & 0xFF000000 | st.getColor().getValue() & 0xFFFFFF;
            Tramo t = l.isEmpty() ? null : l.get(l.size() - 1);
            if (t == null || t.bold != st.isBold() || t.mc != mc || t.color != c || t.under != st.isUnderlined() || t.strike != st.isStrikethrough()) {
                t = new Tramo();
                t.bold = st.isBold();
                t.under = st.isUnderlined();
                t.strike = st.isStrikethrough();
                t.mc = mc;
                t.color = c;
                l.add(t);
            }
            t.t.appendCodePoint(cp);
            t.ancho += ancho(cp, st);
            return true;
        });
        for (Tramo t : l) {
            String str = t.t.toString();
            if (t.mc) {
                g.push();
                g.translate(x, y, 0);
                g.drawString(Minecraft.getInstance().font, str, 0, 0, t.color, shadow);
                g.pop();
            } else if (!str.isBlank()) {
                medir(g);
                float tam = Math.max(5F, Math.round(EM * s * 4) / 4F);
                Clave k = new Clave(t.bold ? "B" + str : "M" + str, Math.round(tam * 4), 0, 0, 0, 0);
                Tx q = buscar(k);
                if (q == null) {
                    q = guardar(k, raster(str, t.bold, tam));
                    q.base = (int) Math.ceil(tam * 1.02F) + 1;
                }
                int ax = px(x) - 2, ay = py(y + 7F) - q.base;
                entrar(g);
                if (shadow) {
                    int o = Math.max(1, Math.round(s * 0.35F));
                    g.blitTint(q.rl, ax, ay + o, q.w, q.h, 0, 0, q.w, q.h, q.w, q.h, D.alpha(0xFF000000, 0.28F * (t.color >>> 24) / 255F));
                }
                g.blitTint(q.rl, ax, ay, q.w, q.h, 0, 0, q.w, q.h, q.w, q.h, t.color);
                g.pop();
            }
            if (t.under) {
                raya(g, x, y + 8.4F, x + t.ancho, t.color);
            }
            if (t.strike) {
                raya(g, x, y + 4F, x + t.ancho, t.color);
            }
            x += t.ancho;
        }
        return (int) Math.ceil(x);
    }

    static int texto(G g, String str, float x, float y, int color, boolean shadow) {
        return texto(g, sink -> StringDecomposer.iterateFormatted(str, Style.EMPTY, sink), x, y, color, shadow);
    }
}
