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
        if ((fase() == 1 || fase() == 4) && (antes == 0 || antes == 3) && ClientHooks.screen() instanceof PhoneScreen) {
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
    static final int IW = 256, IH = 320;

    private static ResourceLocation imagen(String tema, String id) {
        String k = tema + "/" + id;
        Object v = IMAGENES.get(k);
        if (v == null) {
            v = "";
            try {
                BufferedImage bi = leer(k);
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

    // ------------------------------------------------------------------ una carta

    static int alto(float w) {
        return Math.round(w * 1.38F);
    }

    private static int tono(String id, boolean abajo) {
        int h = Math.floorMod(id.hashCode() * 31, 360);
        return D.hsv(abajo ? (h + 38) % 360 : h, 0.58F, abajo ? 0.52F : 0.86F);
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
        ResourceLocation rl = imagen(tema, id);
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
