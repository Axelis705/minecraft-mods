package com.celular.client;

import com.celular.CelularReg;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

/**
 * La cámara: se ve el mundo con un visor cuadrado. Arrastrando con el mouse se mira alrededor; el botón grande (o Espacio) toma la foto
 * y la guarda en la galería. Con el botón de girar (o Tab) se cambia a selfie: la cámara se pone delante del jugador.
 */
public class CameraScreen extends BaseScreen {
    private final int color;
    private boolean selfie;
    private CameraType before;
    //#if MC < 26.1
    private boolean hideBefore;
    //#elif MC >= 26.3
    //$$ private boolean hudBefore;
    //#endif
    /**
     * Se pidió una foto. 1: se toma al empezar el siguiente cuadro (ya sin el HUD). 2 (en 26.x): primero un cuadro sin el visor, porque
     * ahí la imagen puede venir del cuadro anterior.
     */
    private int pending;
    private long flashAt;
    private Path last;
    private double dragged;
    private boolean pressingShutter;
    private long openedAt;
    /** Zoom elegido en modo foto (1 = normal; rueda del mouse o los botones 1x / 2x / 5x). */
    private float zoom = 1F;
    /** El zoom que se ve ahora (va suave hacia el elegido); lo usa {@link ClientGameEvents} para achicar el campo de visión. */
    static float zoomActual = 1F;
    private static final float[] LENTES = {1F, 2F, 5F};
    private static final float ZOOM_MAX = 8F;
    /** En selfie la cámara queda a 4 bloques (la de Minecraft): con zoom se ve como una selfie de cerca. */
    private static final float ZOOM_SELFIE = 2.4F;

    public CameraScreen(int color) {
        super(Component.translatable("celular.app.camera"));
        this.color = color;
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (MobdexDex.data == null) {
            MobdexDex.ask();
        }
        if (before == null) {
            before = mc.options.getCameraType();
            //#if MC < 26.1
            hideBefore = mc.options.hideGui;
            //#elif MC >= 26.3
            //$$ hudBefore = mc.gui.hud.isHidden();
            //#endif
            openedAt = System.currentTimeMillis();
            List<Path> g = Photos.gallery();
            last = g.isEmpty() ? null : g.get(0);
        }
        //#if MC < 26.1
        mc.options.hideGui = true;
        //#elif MC >= 26.3
        //$$ hud(true);
        //#endif
        applyMode();
    }

    private void applyMode() {
        Minecraft.getInstance().options.setCameraType(selfie ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
    }

    @Override
    public void removed() {
        Minecraft mc = Minecraft.getInstance();
        if (before != null) {
            mc.options.setCameraType(before);
        }
        //#if MC < 26.1
        mc.options.hideGui = hideBefore;
        //#elif MC >= 26.3
        //$$ hud(hudBefore);
        //#endif
        zoomActual = 1F;
        Anim.forget("camara:zoom");
        super.removed();
    }

    //#if MC >= 26.3
    //$$ /** En 26.3 el HUD (barra de objetos, mira) se oculta en Hud.isHidden, que no tiene "set": se cambia por reflexión. */
    //$$ static void hud(boolean hidden) {
    //$$     try {
    //$$         net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.gui.Hud.class,
    //$$                 Minecraft.getInstance().gui.hud, hidden, "isHidden");
    //$$     } catch (Exception ex) {
    //$$         com.celular.Celular.LOGGER.debug("No se pudo ocultar el HUD", ex);
    //$$     }
    //$$ }
    //#endif

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ geometría

    /*
     * Arriba hace falta lugar para la etiqueta del modo (24) y abajo para los botones y la ayuda (50). En pantallas chicas el visor
     * se achica: antes, con 240 de alto, la etiqueta quedaba cortada arriba y la ayuda encima del botón de disparo.
     */
    private static final int TOP = 24, BOTTOM = 50;

    private int side() {
        return Math.max(60, Math.min((int) (Math.min(width, height) * 0.8), height - TOP - BOTTOM));
    }

    private int vx() {
        return width / 2 - side() / 2;
    }

    private int vy() {
        return TOP + Math.max(0, (height - TOP - BOTTOM - side()) / 2);
    }

    private int shutterX() {
        return width / 2;
    }

    private int shutterY() {
        return vy() + side() + 20;
    }

    // ------------------------------------------------------------------ foto

    private void shoot() {
        if (pending > 0 || System.currentTimeMillis() - openedAt < 300) {
            return;
        }
        //#if MC >= 26.1
        //$$ pending = 2;
        //#else
        pending = 1;
        //#endif
    }

    private void capture() {
        int side = side(), vx = vx(), vy = vy(), w = width, h = height;
        // ¿sale una criatura? (para la Mobdex)
        net.minecraft.world.entity.Entity mob = selfie ? null : MobdexDex.target(zoomActual);
        Tex.screenshot(img -> {
            try (NativeImage n = img) {
                double k = n.getHeight() / (double) h;
                int ps = (int) (side * k), px = (int) (vx * (n.getWidth() / (double) w)), py = (int) (vy * k);
                BufferedImage bi = Tex.cropSquare(n, px, py, ps, Photos.SIZE);
                Path p = Photos.save(bi);
                if (p != null) {
                    last = p;
                }
                MobdexDex.shot(mob, bi);
            } catch (Exception ex) {
                com.celular.Celular.LOGGER.warn("No se pudo tomar la foto", ex);
            }
        });
        flashAt = System.currentTimeMillis();
        Prefs.load();
        if (Prefs.shutterSound) {
            ClientHooks.play(CelularReg.SHUTTER.get(), 1.0F, 0.8F);
        }
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        if (pending == 2) {
            pending = 1;
            return; // un cuadro limpio, sin el visor
        }
        if (pending == 1) {
            pending = 0;
            capture(); // antes de dibujar nada encima
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        long now = System.currentTimeMillis();
        int side = side(), vx = vx(), vy = vy();
        int shade = 0x99000000;
        // fuera del visor más oscuro
        g.fill(0, 0, width, vy, shade);
        g.fill(0, vy + side, width, height, shade);
        g.fill(0, vy, vx, vy + side, shade);
        g.fill(vx + side, vy, width, vy + side, shade);
        // cuadrícula de tercios
        Prefs.load();
        if (Prefs.grid) {
            for (int i = 1; i < 3; i++) {
                g.fill(vx + side * i / 3, vy, vx + side * i / 3 + 1, vy + side, 0x40FFFFFF);
                g.fill(vx, vy + side * i / 3, vx + side, vy + side * i / 3 + 1, 0x40FFFFFF);
            }
        }
        // esquinas
        int c = 0xFFFFFFFF, L = 14;
        g.fill(vx - 1, vy - 1, vx + L, vy + 1, c);
        g.fill(vx - 1, vy - 1, vx + 1, vy + L, c);
        g.fill(vx + side - L, vy - 1, vx + side + 1, vy + 1, c);
        g.fill(vx + side - 1, vy - 1, vx + side + 1, vy + L, c);
        g.fill(vx - 1, vy + side - 1, vx + L, vy + side + 1, c);
        g.fill(vx - 1, vy + side - L, vx + 1, vy + side + 1, c);
        g.fill(vx + side - L, vy + side - 1, vx + side + 1, vy + side + 1, c);
        g.fill(vx + side - 1, vy + side - L, vx + side + 1, vy + side + 1, c);
        // punto de grabación y modo arriba
        Component mode = Component.translatable(selfie ? "celular.camera.selfie" : "celular.camera.photo").withStyle(ChatFormatting.BOLD);
        int mw = font.width(mode) + 20;
        D.rr(g, width / 2 - mw / 2, vy - 22, width / 2 + mw / 2, vy - 8, 7, 0xB0000000);
        D.circle(g, width / 2 - mw / 2 + 8, vy - 15, 3, (now / 500) % 2 == 0 ? 0xFFFF3B30 : 0xFF7A1A16);
        g.drawString(font, mode, width / 2 - mw / 2 + 15, vy - 19, 0xFFFFD60A, false);
        // Mobdex: a qué criatura apunta la cámara
        if (!selfie) {
            net.minecraft.world.entity.Entity mob = MobdexDex.target(zoomActual);
            if (mob != null) {
                String type = MobdexDex.typeId(mob);
                boolean nuevo = MobdexDex.data != null && !MobdexDex.caught(type);
                Component name = Component.literal(String.format("#%03d ", com.celular.mobdex.Mobdex.number(type))).append(mob.getType().getDescription());
                Component tag = Component.translatable(nuevo ? "celular.mobdex.cam_new" : "celular.mobdex.cam_have");
                int tw = font.width(name) + font.width(tag) + 18;
                int ty = vy + 6;
                D.rr(g, width / 2 - tw / 2, ty, width / 2 + tw / 2, ty + 14, 7, nuevo ? 0xD0E5484D : 0xB0000000);
                g.drawString(font, name, width / 2 - tw / 2 + 7, ty + 3, 0xFFFFFFFF, false);
                g.drawString(font, tag, width / 2 - tw / 2 + 11 + font.width(name), ty + 3, nuevo ? 0xFFFFF0A0 : 0xFF9FE7B5, false);
            }
        }
        // zoom: va suave hacia el elegido
        zoomActual = Anim.ease("camara:zoom", selfie ? ZOOM_SELFIE : zoom, 10F);
        if (!selfie) {
            drawLentes(g, font, mx, my, vy + side - 16);
        }
        // botón de disparo
        int sx = shutterX(), sy = shutterY();
        boolean hov = Math.hypot(mx - sx, my - sy) < 15;
        D.circle(g, sx, sy, 15, 0xFFFFFFFF);
        D.circle(g, sx, sy, 13, 0xFF202020);
        D.circle(g, sx, sy, pressingShutter ? 10 : hov ? 12 : 11, 0xFFFFFFFF);
        // girar cámara
        int rx = sx + 48;
        boolean hovR = Math.hypot(mx - rx, my - sy) < 12;
        D.circle(g, rx, sy, 12, hovR ? 0xC0505050 : 0xA0303030);
        D.icon(g, D.SWITCH, rx - 8, sy - 8, 16, 0xFFFFFFFF);
        // última foto (abre la galería)
        int gx = sx - 60;
        D.rr(g, gx - 1, sy - 13, gx + 25, sy + 13, 5, 0xFFFFFFFF);
        ResourceLocation t = last != null ? Photos.local(last) : null;
        if (t != null) {
            g.blit(t, gx, sy - 12, 24, 24, 0, 0, Photos.SIZE, Photos.SIZE, Photos.SIZE, Photos.SIZE);
        } else {
            D.rr(g, gx, sy - 12, gx + 24, sy + 12, 4, 0xFF303030);
            D.icon(g, D.GALLERY, gx + 4, sy - 8, 16, 0xFF909090);
        }
        // ayuda
        Component help = Component.translatable("celular.camera.help");
        D.fit(g, font, help.getString(), width / 2F, Math.min(height - 9, sy + 19), 1F, 0.6F, width - 8, 0xC0FFFFFF, false, true);
        // destello
        long fa = now - flashAt;
        if (fa < 350) {
            float a = 1 - fa / 350F;
            g.fill(0, 0, width, height, D.alpha(0xFFFFFFFF, a * 0.85F));
        }
    }

    /** Los botones de zoom dentro del visor, abajo: 1x, 2x y 5x (el elegido muestra el zoom exacto, como en el iPhone). */
    private void drawLentes(G g, Font font, int mx, int my, int cy) {
        int n = LENTES.length, gap = 22, x0 = width / 2 - (n - 1) * gap / 2;
        D.rr(g, x0 - 14, cy - 10, x0 + (n - 1) * gap + 14, cy + 10, 10, 0x70000000);
        int sel = lente();
        for (int i = 0; i < n; i++) {
            int cx = x0 + i * gap;
            boolean on = i == sel;
            boolean h = Math.hypot(mx - cx, my - cy) < 9;
            D.circle(g, cx, cy, on ? 9 : 7, on ? 0xE0202020 : h ? 0xC0404040 : 0xA0303030);
            String t = on ? zoomTexto(zoom) : zoomTexto(LENTES[i]);
            float sc = on ? 0.6F : 0.5F;
            int tw = (int) (font.width(t) * sc);
            g.push();
            g.translate(cx - tw / 2F, cy - 2.5F, 0);
            g.scale(sc, sc, 1F);
            g.drawString(font, t, 0, 0, on ? 0xFFFFD60A : 0xFFFFFFFF, false);
            g.pop();
        }
    }

    /** Qué botón de zoom corresponde al zoom de ahora (el más grande que no lo pasa). */
    private int lente() {
        int sel = 0;
        for (int i = 0; i < LENTES.length; i++) {
            if (zoom >= LENTES[i] - 0.01F) {
                sel = i;
            }
        }
        return sel;
    }

    static String zoomTexto(float z) {
        float r = Math.round(z * 10) / 10F;
        return (r == (int) r ? String.valueOf((int) r) : String.format(java.util.Locale.ROOT, "%.1f", r)) + "x";
    }

    // ------------------------------------------------------------------ entrada

    @Override
    protected boolean onClick(double x, double y, int b) {
        dragged = 0;
        int sx = shutterX(), sy = shutterY();
        if (b == 0 && Math.hypot(x - sx, y - sy) < 16) {
            pressingShutter = true;
            return true;
        }
        if (b == 0 && Math.hypot(x - (sx + 48), y - sy) < 13) {
            toggle();
            return true;
        }
        if (b == 0 && !selfie) {
            int gap = 22, x0 = width / 2 - (LENTES.length - 1) * gap / 2, cy = vy() + side() - 16;
            for (int i = 0; i < LENTES.length; i++) {
                if (Math.hypot(x - (x0 + i * gap), y - cy) < 10) {
                    zoom = LENTES[i];
                    ClientHooks.tap();
                    return true;
                }
            }
        }
        if (b == 0 && x >= sx - 61 && x <= sx - 35 && Math.abs(y - sy) <= 13) {
            ClientHooks.tap();
            ClientHooks.open(new PhoneScreen(color, "gallery"));
            return true;
        }
        if (b == 1) {
            shoot();
            return true;
        }
        return true;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        if (pressingShutter) {
            pressingShutter = false;
            if (Math.hypot(x - shutterX(), y - shutterY()) < 18) {
                shoot();
            }
        }
        return true;
    }

    @Override
    protected boolean onDrag(double x, double y, int b, double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !pressingShutter) {
            dragged += Math.abs(dx) + Math.abs(dy);
            double k = selfie ? -1 : 1;
            double z = Math.max(1F, zoomActual);       // con zoom se mueve más despacio (si no, salta mucho)
            mc.player.turn(dx * 4 * k / z, dy * 4 / z);
        }
        return true;
    }

    @Override
    protected boolean onScroll(double x, double y, double delta) {
        if (!selfie && delta != 0) {
            // cada muesca de la rueda acerca un 15 % (algunos mouse mandan varias muescas juntas)
            zoom = (float) Math.max(1F, Math.min(ZOOM_MAX, zoom * Math.pow(1.15, Math.max(-6, Math.min(6, delta)))));
            if (zoom < 1.04F) {
                zoom = 1F;
            }
        }
        return true;
    }

    /** Para la prueba automática: selfie o foto, y el zoom. */
    /** Para la prueba automática: toma la foto como si se pulsara el botón. */
    void pruebaFoto() {
        shoot();
    }

    void prueba(boolean self, float z) {
        if (self != selfie) {
            toggle();
        }
        zoom = z;
    }

    private void toggle() {
        selfie = !selfie;
        applyMode();
        ClientHooks.tap();
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 32 || key == 257 || key == 335) { // espacio, enter
            shoot();
            return true;
        }
        if (key == 258) { // tab
            toggle();
            return true;
        }
        if (key == 256) { // escape: de vuelta al inicio del celular (sin volver a bloquearlo)
            ClientHooks.open(new PhoneScreen(color, "home"));
            return true;
        }
        return super.onKey(key, scan, mods);
    }
}
