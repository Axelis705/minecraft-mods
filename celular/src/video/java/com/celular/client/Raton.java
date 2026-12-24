package com.celular.client;

import com.axeliscore.plat.Reloj;
import com.axeliscore.video.client.Grabadora;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/**
 * El ratón de quien "juega" en los videos: una lista de cosas por hacer (ir a un botón, hacer clic, arrastrar, escribir, esperar) que
 * corre con el reloj de la grabadora, y el cursor dibujado encima. Los clics son de verdad: le llegan a la pantalla como los de un jugador.
 */
@Mod.EventBusSubscriber(modid = "celular", value = Dist.CLIENT)
final class Raton {
    static double x = 240, y = 260;
    private static boolean abajo;
    private static long clicAt = -1_000_000;
    static boolean mapa;

    /** Un paso: recibe los segundos desde que empezó y dice si ya terminó. */
    private interface Paso {
        boolean en(double seg);
    }

    private static final Deque<Paso> COLA = new ArrayDeque<>();
    private static long pasoAt = -1;
    /** Movimientos que corren aparte (la cabeza, la cámara): reciben los segundos de la toma. */
    static final List<DoubleConsumer> SIEMPRE = new ArrayList<>();

    private Raton() {
    }

    static void limpiar() {
        COLA.clear();
        SIEMPRE.clear();
        pasoAt = -1;
        abajo = false;
        apretado(false);
        var mc = Minecraft.getInstance();
        mc.options.keyUp.setDown(false);
        mc.options.keySprint.setDown(false);
    }

    static boolean ocupado() {
        return !COLA.isEmpty();
    }

    // ------------------------------------------------------------------ pasos

    static void espera(double seg) {
        COLA.add(s -> s >= seg);
    }

    static void haz(Runnable r) {
        COLA.add(s -> {
            r.run();
            return true;
        });
    }

    static void hasta(BooleanSupplier c, double max) {
        COLA.add(s -> s >= max || c.getAsBoolean());
    }

    /** Va a un lugar (se pregunta al empezar) en una curva suave, como una mano. */
    static void ve(Supplier<double[]> a, double seg) {
        double[] de = new double[2];
        double[][] fin = new double[1][];
        COLA.add(s -> {
            if (fin[0] == null) {
                de[0] = x;
                de[1] = y;
                fin[0] = a.get();
                if (fin[0] == null) {
                    return true;
                }
            }
            double k = Math.min(1, s / seg), e = k * k * k * (k * (k * 6 - 15) + 10), dx = fin[0][0] - de[0], dy = fin[0][1] - de[1], arco = Math.sin(e * Math.PI) * 0.06;
            pon(de[0] + dx * e - dy * arco, de[1] + dy * e + dx * arco);
            return k >= 1;
        });
    }

    /** Va derecho y parejo (para dibujar una raya). */
    static void recto(Supplier<double[]> a, double seg) {
        double[] de = new double[2];
        double[][] fin = new double[1][];
        COLA.add(s -> {
            if (fin[0] == null) {
                de[0] = x;
                de[1] = y;
                fin[0] = a.get();
            }
            double k = Math.min(1, s / seg), tiembla = Math.sin(k * 9) * 0.5 * Math.sin(k * Math.PI);
            pon(de[0] + (fin[0][0] - de[0]) * k + tiembla, de[1] + (fin[0][1] - de[1]) * k + tiembla);
            return k >= 1;
        });
    }

    static void clic() {
        haz(Raton::aprieta);
        espera(0.09);
        haz(Raton::suelta);
    }

    static void toca(Supplier<double[]> a, double seg) {
        ve(a, seg);
        espera(0.12);
        clic();
    }

    static void escribe(String t, double porLetra) {
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            espera(porLetra * (0.7 + 0.6 * Math.abs(Math.sin(i * 7.3))) + (c == ' ' ? 0.05 : 0));
            haz(() -> {
                Screen p = Minecraft.getInstance().screen;
                if (p != null) {
                    p.charTyped(c, 0);
                }
            });
        }
    }

    static void tecla(int k) {
        haz(() -> {
            Screen p = Minecraft.getInstance().screen;
            if (p != null) {
                p.keyPressed(k, 0, 0);
            }
        });
    }

    static void rueda(double d) {
        haz(() -> {
            Screen p = Minecraft.getInstance().screen;
            if (p != null) {
                p.mouseScrolled(x, y, d);
            }
        });
    }

    static void aprieta() {
        Screen p = Minecraft.getInstance().screen;
        abajo = true;
        clicAt = Reloj.ms();
        apretado(true);
        if (p != null) {
            p.mouseClicked(x, y, 0);
        }
    }

    static void suelta() {
        Screen p = Minecraft.getInstance().screen;
        abajo = false;
        apretado(false);
        if (p != null) {
            p.mouseReleased(x, y, 0);
        }
    }

    static void pon(double nx, double ny) {
        double dx = nx - x, dy = ny - y;
        x = nx;
        y = ny;
        Minecraft mc = Minecraft.getInstance();
        double k = mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth();
        campo("xpos", nx * k);
        campo("ypos", ny * k);
        if (abajo && mc.screen != null) {
            mc.screen.mouseDragged(x, y, 0, dx, dy);
        }
    }

    private static void apretado(boolean si) {
        campo("isLeftPressed", si);
    }

    private static void campo(String n, Object v) {
        try {
            Field f = MouseHandler.class.getDeclaredField(n);
            f.setAccessible(true);
            f.set(Minecraft.getInstance().mouseHandler, v);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ dónde están los botones

    record Zona(int x0, int y0, int x1, int y1) {
        double[] centro() {
            return new double[]{(x0 + x1) / 2.0, (y0 + y1) / 2.0};
        }
    }

    private static Object saca(Object o, String campo) {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(campo);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                // en la clase de arriba
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return null;
    }

    static int num(Object o, String campo) {
        Object v = saca(o, campo);
        return v instanceof Number n ? n.intValue() : 0;
    }

    /** Las zonas de clic de lo que está abierto (la app del celular o la pantalla del juego). */
    static List<Zona> zonas() {
        List<Zona> l = new ArrayList<>();
        Screen p = Minecraft.getInstance().screen;
        Object de = p instanceof PhoneScreen c ? c.app : p;
        if (de != null && saca(de, "hits") instanceof List<?> hs) {
            for (Object h : hs) {
                l.add(new Zona(num(h, "x0"), num(h, "y0"), num(h, "x1"), num(h, "y1")));
            }
        }
        return l;
    }

    /** La zona número i (negativo: contando desde la última). */
    static Supplier<double[]> zona(int i) {
        return () -> {
            List<Zona> l = zonas();
            int k = i < 0 ? l.size() + i : i;
            return k < 0 || k >= l.size() ? null : l.get(k).centro();
        };
    }

    /** Un lugar del celular: u = 0..1 de su ancho; gy = de arriba hacia abajo (negativo: desde abajo). Si ahí hay un botón, su centro. */
    static Supplier<double[]> cel(double u, double gy) {
        return () -> {
            if (!(Minecraft.getInstance().screen instanceof PhoneScreen c)) {
                return null;
            }
            double qx = c.px + u * c.pw, qy = gy < 0 ? c.py + c.ph + gy : c.py + gy;
            Zona m = null;
            for (Zona z : zonas()) {
                if (qx >= z.x0 && qx < z.x1 && qy >= z.y0 && qy < z.y1 && (m == null || (z.x1 - z.x0) * (z.y1 - z.y0) <= (m.x1 - m.x0) * (m.y1 - m.y0))) {
                    m = z;
                }
            }
            return m == null ? new double[]{qx, qy} : m.centro();
        };
    }

    static Supplier<double[]> icono(int app) {
        return () -> {
            int[] c = ((PhoneScreen) Minecraft.getInstance().screen).centro(app);
            return new double[]{c[0], c[1]};
        };
    }

    static Supplier<double[]> en(double px, double py) {
        return () -> new double[]{px, py};
    }

    // ------------------------------------------------------------------ correr y dibujar

    @SubscribeEvent
    public static void cuadro(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || !Grabadora.grabando()) {
            return;
        }
        double seg = Grabadora.segundo();
        // al abrir una pantalla Minecraft pone el ratón al centro: aquí se regresa a donde va
        double k = Minecraft.getInstance().getWindow().getScreenWidth() / (double) Minecraft.getInstance().getWindow().getGuiScaledWidth();
        campo("xpos", x * k);
        campo("ypos", y * k);
        for (DoubleConsumer c : new ArrayList<>(SIEMPRE)) {
            c.accept(seg);
        }
        for (int i = 0; i < 40 && !COLA.isEmpty(); i++) {
            if (pasoAt < 0) {
                pasoAt = Reloj.nanos();
            }
            boolean ya;
            try {
                ya = COLA.peek().en((Reloj.nanos() - pasoAt) / 1e9);
            } catch (Throwable ex) {
                com.celular.Celular.LOGGER.warn("TOMAS paso", ex);
                ya = true;
            }
            if (!ya) {
                break;
            }
            COLA.poll();
            pasoAt = Reloj.nanos();
        }
    }

    @SubscribeEvent
    public static void dibuja(ScreenEvent.Render.Post e) {
        GuiGraphics g = e.getGuiGraphics();
        if (mapa) {
            var f = Minecraft.getInstance().font;
            g.pose().pushPose();
            g.pose().translate(0, 0, 900);
            int i = 0;
            for (Zona z : zonas()) {
                g.renderOutline(z.x0, z.y0, z.x1 - z.x0, z.y1 - z.y0, 0xFFFF00FF);
                g.pose().pushPose();
                g.pose().translate(z.x0 + 1, z.y0 + 1, 0);
                g.pose().scale(0.5F, 0.5F, 1);
                g.drawString(f, "" + i++, 0, 0, 0xFFFFFF00, true);
                g.pose().popPose();
            }
            g.pose().popPose();
            return;
        }
        if (!Grabadora.grabando()) {
            return;
        }
        // el cursor: una flechita blanca con sombra que se encoge al hacer clic, y una onda donde tocó
        long d = Reloj.ms() - clicAt;
        g.pose().pushPose();
        g.pose().translate(x, y, 900);
        RenderSystem.enableBlend();
        G2 q = new G2(g);
        if (d < 420) {
            float k = d / 420F;
            q.aro(3 + 11 * k, 1.4F * (1 - k) + 0.3F, (int) (200 * (1 - k)) << 24 | 0xFFFFFF);
        }
        float s = abajo ? 0.86F : 1F;
        g.pose().scale(s, s, 1);
        q.flecha();
        g.pose().popPose();
    }

    /** El dibujo del cursor (con la imagen que se pinta una sola vez). */
    private record G2(GuiGraphics g) {
        private static net.minecraft.resources.ResourceLocation flecha, aro;

        void flecha() {
            if (flecha == null) {
                flecha = pinta("cursor", 64, d -> {
                    var p = new java.awt.Polygon(new int[]{8, 8, 20, 28, 36, 28, 44}, new int[]{4, 50, 39, 58, 54, 36, 36}, 7);
                    d.setColor(new java.awt.Color(0, 0, 0, 70));
                    d.translate(2, 3);
                    d.setStroke(new java.awt.BasicStroke(8, 1, 1));
                    d.draw(p);
                    d.translate(-2, -3);
                    d.setColor(new java.awt.Color(20, 18, 26));
                    d.setStroke(new java.awt.BasicStroke(6, 1, 1));
                    d.draw(p);
                    d.setColor(java.awt.Color.WHITE);
                    d.fill(p);
                });
            }
            g.blit(flecha, -2, -1, 14, 14, 0, 0, 64, 64, 64, 64);
        }

        void aro(float r, float grueso, int c) {
            if (aro == null) {
                aro = pinta("cursor_aro", 128, d -> {
                    d.setColor(java.awt.Color.WHITE);
                    d.setStroke(new java.awt.BasicStroke(9));
                    d.drawOval(8, 8, 112, 112);
                });
            }
            RenderSystem.setShaderColor(1, 1, 1, (c >>> 24) / 255F);
            int t = Math.round(r * 2);
            g.blit(aro, -t / 2, -t / 2, t, t, 0, 0, 128, 128, 128, 128);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }

        private static net.minecraft.resources.ResourceLocation pinta(String n, int l, Consumer<java.awt.Graphics2D> c) {
            var bi = new java.awt.image.BufferedImage(l, l, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var d = bi.createGraphics();
            d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            c.accept(d);
            d.dispose();
            var ni = new com.mojang.blaze3d.platform.NativeImage(l, l, false);
            for (int y = 0; y < l; y++) {
                for (int x = 0; x < l; x++) {
                    Tex.set(ni, x, y, bi.getRGB(x, y));
                }
            }
            return Tex.upload(com.celular.plat.Ids.mod("video/" + n), ni);
        }
    }
}
