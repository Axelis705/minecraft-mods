package com.celular.client;

import com.celular.net.DraftNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import com.celular.plat.client.G;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Lo que el celular sabe de Draft! (la sala donde estoy, las salas abiertas y las temáticas) y cómo se dibuja una carta. */
public final class Draft {
    static JsonObject sala, lista;
    static int version;
    static long receivedAt;
    /** La última temática que escogí. */
    static String tema = "mobs";

    private Draft() {
    }

    public static void received(DraftNet.Datos m) {
        JsonObject o;
        try {
            o = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        if (Tiendas.bool(o, "list", false)) {
            lista = o;
            return;
        }
        int antes = sala == null ? -1 : fase();
        sala = o.has("id") ? o : null;
        receivedAt = System.currentTimeMillis();
        version++;
        if (sala != null) {
            tema = Tiendas.str(sala, "theme");
        }
        // empezó y yo andaba en otra app del celular (si la cerré a la mitad, no se vuelve a abrir sola)
        if (fase() != 0 && fase() != 3 && fase() >= 0 && (antes == 0 || antes == 3) && ClientHooks.screen() instanceof PhoneScreen) {
            ClientHooks.open(new DraftScreen());
        }
    }

    public static void reset() {
        sala = null;
        lista = null;
        for (Object v : IMAGENES.values()) {
            if (v instanceof ResourceLocation r) {
                Tex.release(r);
            }
        }
        IMAGENES.clear();
    }

    static void send(int what, long n, String s) {
        Net.toServer(new DraftNet.Pide(what, n, s));
    }

    static void send(int what) {
        send(what, 0, "");
    }

    static int fase() {
        return sala == null ? -1 : Tiendas.num(sala, "phase", 0);
    }

    /** El nombre de una carta o temática: si es una clave de traducción, en el idioma del juego. */
    static String nombre(JsonObject o, String campo) {
        return Component.translatable(Tiendas.str(o, campo)).getString();
    }

    /** La pregunta de esta partida ("" si no hay). */
    static String pregunta() {
        String q = sala == null ? "" : Tiendas.str(sala, "question");
        return q.isEmpty() ? "" : Component.translatable(q).getString();
    }

    // ------------------------------------------------------------------ las imágenes

    /** textura de cada carta ("tema/carta"); "" = no hay. */
    private static final Map<String, Object> IMAGENES = new HashMap<>();
    static final int IW = 384, IH = 480;

    /** {@code nombre}: para pintarle una si no hay archivo (null = no hace falta: tiene objeto del juego). */
    private static ResourceLocation imagen(String tema, String id, String nombre) {
        String k = tema + "/" + id;
        Object v = IMAGENES.get(k);
        if (v == null) {
            v = "";
            try {
                BufferedImage bi = leer(k);
                if (bi == null && nombre != null) {
                    bi = pintada(id, nombre);
                }
                if (bi != null) {
                    v = Tex.upload(Ids.mod("draft_img/" + k), Tex.toNative(bi));
                }
            } catch (Exception | LinkageError e) {
                com.celular.Celular.LOGGER.warn("Draft!: no se pudo leer la imagen {}", k, e);
            }
            IMAGENES.put(k, v);
        }
        return v instanceof ResourceLocation r ? r : null;
    }

    /** Primero .minecraft/celular/draft/tema/carta.png (o .jpg); si no, la del mod o de un paquete de recursos. Se recorta a 4:5. */
    private static BufferedImage leer(String k) throws java.io.IOException {
        BufferedImage q = null;
        for (String ext : new String[]{".png", ".jpg", ".jpeg"}) {
            Path p = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("celular/draft/" + k + ext);
            if (Files.isRegularFile(p)) {
                q = javax.imageio.ImageIO.read(p.toFile());
                break;
            }
        }
        if (q == null) {
            for (String ext : new String[]{".png", ".jpg"}) {
                var r = Minecraft.getInstance().getResourceManager().getResource(Ids.mod("textures/gui/draft/" + k + ext));
                if (r.isPresent()) {
                    try (var in = r.get().open()) {
                        q = javax.imageio.ImageIO.read(in);
                    }
                    break;
                }
            }
        }
        if (q == null) {
            return null;
        }
        int w = q.getWidth(), h = q.getHeight(), cw = Math.min(w, Math.round(h * 0.8F)), ch = Math.min(h, Math.round(w / 0.8F));
        BufferedImage bi = new BufferedImage(IW, IH, BufferedImage.TYPE_INT_RGB);
        Graphics2D d = bi.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        d.setColor(java.awt.Color.WHITE);
        d.fillRect(0, 0, IW, IH);
        d.drawImage(q, 0, 0, IW, IH, (w - cw) / 2, (h - ch) / 3, (w - cw) / 2 + cw, (h - ch) / 3 + ch, null);
        d.dispose();
        return bi;
    }

    /** Una carta sin foto: colores propios, rayos, puntitos y un escudo con sus iniciales (siempre igual para el mismo nombre). */
    private static BufferedImage pintada(String id, String nombre) {
        int h = id.hashCode() * 31, tono = Math.floorMod(h, 360);
        java.awt.Color claro = new java.awt.Color(D.hsv(tono, 0.62F, 0.98F)), oscuro = new java.awt.Color(D.hsv((tono + 45) % 360, 0.72F, 0.38F)),
                vivo = new java.awt.Color(D.hsv((tono + 180) % 360, 0.5F, 1F));
        BufferedImage bi = new BufferedImage(IW, IH, BufferedImage.TYPE_INT_RGB);
        Graphics2D d = bi.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        double cx = IW / 2.0, cy = IH * 0.45;
        d.setPaint(new java.awt.RadialGradientPaint((float) cx, (float) cy, IH * 0.72F, new float[]{0, 1}, new java.awt.Color[]{claro, oscuro}));
        d.fillRect(0, 0, IW, IH);
        // rayos que salen del centro
        int rayos = 11 + Math.floorMod(h >> 8, 5);
        d.setColor(new java.awt.Color(255, 255, 255, 34));
        for (int i = 0; i < rayos; i++) {
            double a = i * 2 * Math.PI / rayos + (h & 63) / 40.0, b = a + Math.PI / rayos;
            d.fill(new java.awt.Polygon(new int[]{(int) cx, (int) (cx + Math.cos(a) * IH), (int) (cx + Math.cos(b) * IH)},
                    new int[]{(int) cy, (int) (cy + Math.sin(a) * IH), (int) (cy + Math.sin(b) * IH)}, 3));
        }
        // puntitos que crecen hacia abajo
        d.setColor(new java.awt.Color(0, 0, 0, 40));
        for (int y = 0; y < 16; y++) {
            double t = Math.max(0, y - 6) / 10.0 * 11;
            for (int x = 0; x < 15; x++) {
                d.fill(new java.awt.geom.Ellipse2D.Double(x * 28 + (y % 2) * 14 - t / 2, IH - (16 - y) * 24 - t / 2, t, t));
            }
        }
        // el escudo: círculo, rombo, hexágono o estrella
        int lados = new int[]{40, 4, 6, 10}[Math.floorMod(h >> 14, 4)];
        for (int capa = 0; capa < 3; capa++) {
            double rad = IW * (0.375 - capa * 0.028);
            java.awt.geom.Path2D q = new java.awt.geom.Path2D.Double();
            for (int i = 0; i < lados; i++) {
                double a = i * 2 * Math.PI / lados - Math.PI / 2, rr = lados == 4 ? rad * 1.14 : lados == 10 && i % 2 == 1 ? rad * 0.8 : rad;
                if (i == 0) {
                    q.append(new java.awt.geom.Line2D.Double(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr, cx + Math.cos(a) * rr, cy + Math.sin(a) * rr), false);
                } else {
                    q.lineTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
                }
            }
            q.closePath();
            d.setPaint(capa == 0 ? new java.awt.Color(0, 0, 0, 70) : capa == 1 ? java.awt.Color.WHITE : new java.awt.GradientPaint(0, (float) (cy - rad), oscuro.brighter(), 0, (float) (cy + rad), oscuro));
            d.fill(q);
        }
        StringBuilder t = new StringBuilder();
        for (String p : nombre.split("[\\s-]+")) {
            if (!p.isEmpty() && t.length() < 2) {
                t.appendCodePoint(Character.toUpperCase(p.codePointAt(0)));
            }
        }
        d.setFont(Nitido.negrita(t.length() > 1 ? 132F : 170F));
        var fm = d.getFontMetrics();
        int tx = (int) (cx - fm.stringWidth(t.toString()) / 2.0), ty = (int) (cy + (fm.getAscent() - fm.getDescent()) / 2.0);
        d.setColor(new java.awt.Color(0, 0, 0, 120));
        d.drawString(t.toString(), tx + 5, ty + 7);
        d.setColor(vivo.brighter());
        d.drawString(t.toString(), tx, ty);
        d.dispose();
        return bi;
    }

    // ------------------------------------------------------------------ una carta

    static int alto(float w) {
        return Math.round(w * 1.38F);
    }

    private static int tono(String id, boolean abajo) {
        int h = Math.floorMod(id.hashCode() * 31, 360);
        return D.hsv(abajo ? (h + 38) % 360 : h, 0.58F, abajo ? 0.52F : 0.86F);
    }

    /** La carta boca abajo. */
    static void reverso(G g, float x, float y, float w) {
        float h = alto(w), b = Math.max(1F, w * 0.055F), r = w * 0.11F;
        D.shadow(g, x + 0.5F, y + 1.5F, x + w - 0.5F, y + h + 1, r, Math.max(1.5F, w * 0.06F), 0x60000000);
        D.rr(g, x, y, x + w, y + h, r, 0xFFFFFFFF);
        D.rr(g, x + b, y + b, x + w - b, y + h - b, r * 0.8F, DraftApp.ROSA);
        D.rr(g, x + b * 2.2F, y + b * 2.2F, x + w - b * 2.2F, y + h - b * 2.2F, r * 0.6F, 0xFF6B2A6E);
        D.circle(g, x + w / 2, y + h / 2, w * 0.27F, DraftApp.ORO);
        D.circle(g, x + w / 2, y + h / 2, w * 0.23F, 0xFF4A1B62);
        float sc = w * 0.034F;
        D.fit(g, Letra.get(), ChatFormatting.BOLD + "D!", x + w / 2, y + h / 2 - 3.6F * sc, sc, sc * 0.5F, Math.round(w * 0.4F) + 2, DraftApp.ORO, false, true);
    }

    /** La carta de {@code w} de ancho en (x, y): su imagen (o el objeto del juego, o sus iniciales) y su nombre si es grande. */
    static void carta(G g, String tema, JsonObject c, float x, float y, float w, int marco) {
        String id = Tiendas.str(c, "k"), n = nombre(c, "n");
        float h = alto(w), b = Math.max(1F, w * 0.045F), r = w * 0.11F;
        boolean grande = w >= 40;
        float pie = grande ? w * 0.2F : 0;
        D.shadow(g, x + 0.5F, y + 1.5F, x + w - 0.5F, y + h + 1, r, Math.max(1.5F, w * 0.06F), 0x60000000);
        D.rr(g, x, y, x + w, y + h, r, marco);
        float ix = x + b, iy = y + b, iw = w - 2 * b, ih = h - 2 * b - pie;
        ResourceLocation rl = imagen(tema, id, c.has("i") ? null : n);
        if (rl != null) {
            // la imagen es de 4:5: se recorta un poquito de abajo si hace falta
            float ve = Math.min(IH, IW * ih / iw), ue = Math.min(IW, IH * iw / ih);
            // con medidas enteras en los dos (si no, asomaba un hilito de la imagen por la orilla)
            int jx = Math.round(ix), jy = Math.round(iy), jw = Math.round(ix + iw) - jx, jh = Math.round(iy + ih) - jy;
            g.blit(rl, jx, jy, jw, jh, Math.round((IW - ue) / 2), 0, Math.round(ue), Math.round(ve), IW, IH);
            D.round(g, jx, jy, jx + jw, jy + jh, r * 0.8F, marco);
        } else {
            D.rr(g, ix, iy, ix + iw, iy + ih, r * 0.8F, tono(id, true));
            D.circle(g, ix + iw * 0.5F, iy + ih * 0.42F, iw * 0.40F, tono(id, false));
            D.circle(g, ix + iw * 0.36F, iy + ih * 0.30F, iw * 0.09F, 0x50FFFFFF);
            if (c.has("i")) {
                float sc = iw * 0.62F / 16F;
                g.push();
                g.translate(ix + iw / 2 - 8 * sc, iy + ih * 0.42F - 8 * sc, 0);
                g.scale(sc, sc, 1);
                g.renderItem(Tiendas.stack(Tiendas.str(c, "i")), 0, 0);
                g.pop();
            } else {
                StringBuilder s = new StringBuilder();
                for (String p : n.split("[\\s-]+")) {
                    if (!p.isEmpty() && s.length() < 2) {
                        s.appendCodePoint(Character.toUpperCase(p.codePointAt(0)));
                    }
                }
                float sc = iw * 0.036F;
                D.fit(g, Letra.get(), ChatFormatting.BOLD + s.toString(), ix + iw / 2, iy + ih * 0.42F - 3.6F * sc, sc, sc * 0.5F, Math.round(iw * 0.8F), 0xFFFFFFFF, grande, true);
            }
        }
        if (grande) {
            float sc = w / 62F;
            D.fit(g, Letra.get(), ChatFormatting.BOLD + n, x + w / 2, y + h - pie - b * 0.4F + pie * 0.28F, sc, sc * 0.5F, Math.round(w - 2 * b - 3), 0xFF2A1A3A, false, true);
        }
    }
}
