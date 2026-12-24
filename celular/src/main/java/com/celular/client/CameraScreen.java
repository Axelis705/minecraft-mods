package com.celular.client;

import com.celular.CelularReg;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import com.mojang.blaze3d.platform.NativeImage;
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

    /** ¿Me estoy tomando una selfie ahora? */
    static boolean selfie() {
        return ClientHooks.screen() instanceof CameraScreen c && c.selfie;
    }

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

    /**
     * Filtros y marcos: clave, color de arriba, color de abajo (se mezclan sobre la imagen según su opacidad) y marco. Lo que se ve en el
     * visor es lo mismo que queda en la foto. {@code lastFilter}: se recuerda mientras el juego está abierto.
     */
    private record Filtro(String clave, int arriba, int abajo, String marco) {
    }

    private static final Filtro[] FILTROS = {new Filtro("normal", 0, 0, null), new Filtro("warm", 0x2CFF9A4A, 0x2CFF8A5A, null),
            new Filtro("gold", 0x4CFFC45E, 0x44FF7A4E, null), new Filtro("cool", 0x385AA8FF, 0x304A86E8, null), new Filtro("pink", 0x3CFFA0CF, 0x40FF86B0, null),
            new Filtro("night", 0x5A10225E, 0x4A1C1250, null), new Filtro("xmas", 0x1CFFB35C, 0x1CFF8A4A, "navidad"),
            new Filtro("snow", 0x2CD6EAFF, 0x24B8D6FF, "nevada"), new Filtro("lights", 0x18FF9A3C, 0x2CFF7A2E, "luces")};
    private static int filtro;
    private long filtroAt, focoAt;
    private double focoX, focoY;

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
        Mano.soltar();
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
     * La pantalla entera es el celular de lado: el visor cuadrado al centro, los filtros a la izquierda y los botones a la derecha.
     * Arriba va el modo (foto / selfie) y abajo la ayuda.
     */
    private static final int TOP = 22, BOTTOM = 16;

    private int side() {
        return Math.max(60, Math.min(width - 124, height - TOP - BOTTOM));
    }

    private int vx() {
        return width / 2 - side() / 2;
    }

    private int vy() {
        return TOP + Math.max(0, (height - TOP - BOTTOM - side()) / 2);
    }

    /** Centro de la columna de botones. */
    private int shutterX() {
        int r = vx() + side();
        return r + Math.min(52, (width - 6 - r) / 2);
    }

    private int shutterY() {
        return vy() + side() / 2;
    }

    private int lado() {
        return Math.min(56, side() * 3 / 10);
    }

    private int filtroX() {
        return vx() - Math.min(52, (vx() - 6) / 2);
    }

    private float filtroPaso() {
        return Math.min(24F, side() / (float) FILTROS.length);
    }

    private float filtroY(int i) {
        return vy() + side() / 2F + (i - (FILTROS.length - 1) / 2F) * filtroPaso();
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
                Path p = Photos.save(hornear(bi, FILTROS[filtro]));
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

    /** Deja el filtro y el marco en la foto, con la misma mezcla que se ve en el visor. */
    private static BufferedImage hornear(BufferedImage src, Filtro f) {
        if (f.arriba == 0 && f.marco == null) {
            return src;
        }
        int w = src.getWidth(), h = src.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            int c = D.mix(f.arriba, f.abajo, (y + 0.5F) / h);
            float a = (c >>> 24) / 255F;
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, D.mix(src.getRGB(x, y) | 0xFF000000, c | 0xFF000000, a) & 0xFFFFFF);
            }
        }
        if (f.marco != null) {
            try (java.io.InputStream in = Minecraft.getInstance().getResourceManager().getResource(marco(f)).orElseThrow().open()) {
                java.awt.Graphics2D d = out.createGraphics();
                d.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                d.drawImage(javax.imageio.ImageIO.read(in), 0, 0, w, h, null);
                d.dispose();
            } catch (Exception ex) {
                com.celular.Celular.LOGGER.warn("No se pudo poner el marco en la foto", ex);
            }
        }
        return out;
    }

    private static ResourceLocation marco(Filtro f) {
        return com.celular.plat.Ids.mod("textures/gui/marco_foto_" + f.marco + ".png");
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
        Font font = Letra.get();
        long now = System.currentTimeMillis();
        int side = side(), vx = vx(), vy = vy();
        Filtro fi = FILTROS[filtro];
        if (fi.arriba != 0) {
            g.fillGradient(vx, vy, vx + side, vy + side, fi.arriba, fi.abajo);
        }
        if (fi.marco != null) {
            Nitido.imagen(g, marco(fi), 0, 0, 576, 576, vx, vy, side, side, 0, 0xFFFFFFFF);
        }
        // el celular de lado: todo lo de afuera del visor, con el aro de su funda en la orilla
        int fondo = 0xFF171311;
        g.fill(0, 0, width, vy, fondo);
        g.fill(0, vy + side, width, height, fondo);
        g.fill(0, vy, vx, vy + side, fondo);
        g.fill(vx + side, vy, width, vy + side, fondo);
        D.round(g, vx, vy, vx + side, vy + side, 12, fondo);
        int[] fu = FundasApp.actual();
        int aro = fu[0] == 0 ? PhoneScreen.CASE[color][1] : FundasApp.borde(fu[0], fu[1]);
        D.rrLine(g, 0, 0, width, height, 20, 2.6F, aro);
        D.rrLine(g, 2.2F, 2.2F, width - 2.2F, height - 2.2F, 18, 1.2F, 0xFF050505);
        D.round(g, 0, 0, width, height, 20, 0xFF000000);
        // cuadrícula de tercios
        Prefs.load();
        if (Prefs.grid) {
            for (int i = 1; i < 3; i++) {
                float q = side * i / 3F;
                D.hair(g, vx, vy + q, vx + side, 0x48FFFFFF);
                D.rr(g, vx + q, vy, vx + q + 0.3F, vy + side, 0, 0x48FFFFFF);
            }
        }
        // modo: foto / selfie
        String[] modos = {Component.translatable("celular.camera.photo").getString(), Component.translatable("celular.camera.selfie").getString()};
        int mw = 38, mx0 = width / 2 - mw;
        float ms = Anim.ease("camara:modo", selfie ? 1F : 0F, 14F);
        D.rr(g, mx0, vy - 16, mx0 + 2 * mw, vy - 4, 6, 0xFF2B2522);
        D.rr(g, mx0 + ms * mw + 1, vy - 15, mx0 + ms * mw + mw - 1, vy - 5, 5, 0xFF4A403B);
        for (int i = 0; i < 2; i++) {
            D.fit(g, font, modos[i], mx0 + mw * (i + 0.5F), vy - 12.6F, 0.7F, 0.5F, mw - 6, (i == 1) == selfie ? 0xFFFFD25E : 0xFFB9AFA6, false, true);
        }
        // Mobdex: a qué criatura apunta la cámara
        if (!selfie) {
            net.minecraft.world.entity.Entity mob = MobdexDex.target(zoomActual);
            if (mob != null) {
                String type = MobdexDex.typeId(mob);
                boolean nuevo = MobdexDex.data != null && !MobdexDex.caught(type);
                Component name = Component.literal(String.format("#%03d ", com.celular.mobdex.Mobdex.number(type))).append(mob.getType().getDescription());
                Component tag = Component.translatable(nuevo ? "celular.mobdex.cam_new" : "celular.mobdex.cam_have");
                int tw = font.width(name) + font.width(tag) + 18;
                int ty = vy + 8;
                D.rr(g, width / 2F - tw / 2F, ty, width / 2F + tw / 2F, ty + 14, 7, nuevo ? 0xE6E5484D : 0xB0201A17);
                g.drawString(font, name, width / 2 - tw / 2 + 7, ty + 4, 0xFFFFFFFF, false);
                g.drawString(font, tag, width / 2 - tw / 2 + 11 + font.width(name), ty + 4, nuevo ? 0xFFFFF0A0 : 0xFF9FE7B5, false);
            }
        }
        // zoom: va suave hacia el elegido
        zoomActual = Anim.ease("camara:zoom", selfie ? ZOOM_SELFIE : zoom, 10F);
        if (!selfie) {
            drawLentes(g, font, mx, my, vy + side - 17);
        }
        // el nombre del filtro al cambiarlo
        long fd = now - filtroAt;
        if (fd < 1500) {
            float al = Math.min(1F, (1500 - fd) / 350F);
            String n = Component.translatable("celular.camera.f." + fi.clave).getString();
            float nw = font.width(n) + 18;
            float ny = vy + side - (selfie ? 24 : 44);
            D.rr(g, width / 2F - nw / 2, ny, width / 2F + nw / 2, ny + 14, 7, D.alpha(0xC8201A17, al));
            if (al > 0.08F) {
                D.fit(g, font, n, width / 2F, ny + 4, 1F, 1F, 200, D.alpha(0xFFFFFFFF, al), false, true);
            }
        }
        // cuadrito de enfoque donde se tocó
        float ft = (now - focoAt) / 700F;
        if (ft < 1) {
            float q = 13 + 7 * (1 - D.easeOut(ft * 2.2F));
            D.rrLine(g, (float) focoX - q, (float) focoY - q, (float) focoX + q, (float) focoY + q, 4, 0.8F, D.alpha(0xFFFFD25E, Math.min(1, (1 - ft) * 3)));
        }
        // filtros
        int lx = filtroX();
        float fr = Math.min(8.5F, filtroPaso() / 2 - 1.6F);
        for (int i = 0; i < FILTROS.length; i++) {
            Filtro q = FILTROS[i];
            float cy = filtroY(i);
            boolean on = i == filtro, h = Math.hypot(mx - lx, my - cy) < fr + 1.5F;
            float r = on || h ? fr + 0.6F : fr;
            if (on) {
                D.circle(g, lx, cy, r + 1.7F, 0xFFFFD25E);
                D.circle(g, lx, cy, r + 0.8F, fondo);
            }
            // muestra: un cielo y pasto chiquitos con el filtro encima
            int cielo = 0xFF8FC1F2, pasto = 0xFF6FAE55, a1 = q.arriba | 0xFF000000, a2 = q.abajo | 0xFF000000;
            float k1 = Math.min(1, (q.arriba >>> 24) / 255F * 1.7F), k2 = Math.min(1, (q.abajo >>> 24) / 255F * 1.7F);
            D.circle(g, lx, cy, r, D.mix(cielo, a1, k1));
            g.scissor((int) (lx - r - 1), Math.round(cy + 1), (int) (lx + r + 2), (int) (cy + r + 2));
            D.circle(g, lx, cy, r, D.mix(pasto, a2, k2));
            g.noScissor();
            if (q.marco != null) {
                int[] m = i == 6 ? new int[]{5, 30, 150, 244} : i == 7 ? new int[]{3, 22, 170, 260} : new int[]{6, 12, 190, 280};   // funda y recorte
                Nitido.imagen(g, FundasApp.tex(m[0]), m[1], m[2], m[3], m[3], lx - r, cy - r, 2 * r, 2 * r, r, 0xFFFFFFFF);
            }
        }
        // botón de disparo
        int sx = shutterX(), sy = shutterY();
        boolean hov = Math.hypot(mx - sx, my - sy) < 17;
        D.circle(g, sx, sy, 17, 0xFFFFFFFF);
        D.circle(g, sx, sy, 15.4F, fondo);
        D.circle(g, sx, sy, Anim.ease("camara:disparo", pressingShutter ? 11.5F : hov ? 14.4F : 13.8F, 26F), 0xFFFFFFFF);
        // girar cámara
        int ry = sy - lado();
        boolean hovR = Math.hypot(mx - sx, my - ry) < 12;
        D.circle(g, sx, ry, 12, hovR ? 0xFF4A403B : 0xFF2B2522);
        D.icon(g, D.REFRESH, sx - 7, ry - 7, 14, 0xFFFFFFFF);
        // última foto (abre la galería)
        int gy = sy + lado();
        ResourceLocation t = last != null ? Photos.local(last) : null;
        if (t != null) {
            g.blit(t, sx - 12, gy - 12, 24, 24, 0, 0, Photos.SIZE, Photos.SIZE, Photos.SIZE, Photos.SIZE);
            D.round(g, sx - 12, gy - 12, sx + 12, gy + 12, 6, fondo);
        } else {
            D.rr(g, sx - 12, gy - 12, sx + 12, gy + 12, 6, 0xFF2B2522);
            D.icon(g, D.GALLERY, sx - 7, gy - 7, 14, 0xFF9A8F86);
        }
        // ayuda
        Component help = Component.translatable("celular.camera.help");
        D.fit(g, font, help.getString(), width / 2F, vy + side + 4.5F, 0.72F, 0.45F, width - 60, 0xFF9A8F86, false, true);
        // destello
        long fa = now - flashAt;
        if (fa < 350) {
            float a = 1 - fa / 350F;
            g.fill(vx, vy, vx + side, vy + side, D.alpha(0xFFFFFFFF, a * 0.9F));
        }
    }

    /** Los botones de zoom dentro del visor, abajo: 1x, 2x y 5x (el elegido muestra el zoom exacto, como en el iPhone). */
    private void drawLentes(G g, Font font, int mx, int my, int cy) {
        int n = LENTES.length, gap = 22, x0 = width / 2 - (n - 1) * gap / 2;
        D.rr(g, x0 - 13, cy - 11, x0 + (n - 1) * gap + 13, cy + 11, 11, 0x60201A17);
        int sel = lente();
        for (int i = 0; i < n; i++) {
            int cx = x0 + i * gap;
            boolean on = i == sel;
            boolean h = Math.hypot(mx - cx, my - cy) < 9;
            D.circle(g, cx, cy, on ? 9 : 7, on ? 0xE0201A17 : h ? 0xC04A403B : 0xA0302926);
            String t = on ? zoomTexto(zoom) : zoomTexto(LENTES[i]);
            D.fit(g, font, t, cx, cy - 2.6F * (on ? 1.05F : 0.9F), on ? 0.74F : 0.64F, 0.5F, 18, on ? 0xFFFFD25E : 0xFFFFFFFF, false, true);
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
        if (b == 0 && Math.hypot(x - sx, y - sy) < 18) {
            pressingShutter = true;
            return true;
        }
        if (b == 0 && Math.hypot(x - sx, y - (sy - lado())) < 13) {
            toggle();
            return true;
        }
        int vx = vx(), vy = vy(), side = side();
        if (b == 0 && y >= vy - 18 && y < vy - 2 && Math.abs(x - width / 2.0) < 38) {
            if (x > width / 2.0 != selfie) {
                toggle();
            }
            return true;
        }
        if (b == 0 && Math.abs(x - filtroX()) < 13) {
            for (int i = 0; i < FILTROS.length; i++) {
                if (Math.abs(y - filtroY(i)) <= filtroPaso() / 2) {
                    filtrar(i);
                    return true;
                }
            }
        }
        if (b == 0 && !selfie) {
            int gap = 22, x0 = width / 2 - (LENTES.length - 1) * gap / 2, cy = vy + side - 17;
            for (int i = 0; i < LENTES.length; i++) {
                if (Math.hypot(x - (x0 + i * gap), y - cy) < 10) {
                    zoom = LENTES[i];
                    ClientHooks.tap();
                    return true;
                }
            }
        }
        if (b == 0 && Math.abs(x - sx) <= 13 && Math.abs(y - (sy + lado())) <= 13) {
            ClientHooks.tap();
            ClientHooks.open(new PhoneScreen(color, "gallery"));
            return true;
        }
        if (b == 1) {
            shoot();
            return true;
        }
        if (b == 0 && x > vx && x < vx + side && y > vy && y < vy + side) {
            focoX = x;
            focoY = y;
            focoAt = System.currentTimeMillis();
        }
        return true;
    }

    static void reiniciarFiltro() {
        filtro = 0;
    }

    /** Elige un filtro o marco (también con las flechas del teclado). */
    void filtrar(int i) {
        filtro = Math.floorMod(i, FILTROS.length);
        filtroAt = System.currentTimeMillis();
        ClientHooks.tap();
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        if (pressingShutter) {
            pressingShutter = false;
            if (Math.hypot(x - shutterX(), y - shutterY()) < 20) {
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
        if (key >= 262 && key <= 265) { // flechas: filtros
            filtrar(filtro + (key == 262 || key == 264 ? 1 : -1));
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
