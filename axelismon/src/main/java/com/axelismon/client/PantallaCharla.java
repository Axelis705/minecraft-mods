package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.CharlaPayload;
import com.axelismon.RespuestaPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Un personaje habla: la cámara lo mira y se acerca un poco, y abajo salen sus palabras letra por letra. Clic, Enter o Espacio para seguir. */
public final class PantallaCharla extends Screen {
    private static final int ALTO = 70;
    private static final int MARGEN = 14;
    private static final long POR_LETRA = 26;
    /** Cuánto se acerca la cámara (1 = nada). */
    private static final float CERCA = 0.7f;

    private final CharlaPayload de;
    private final long nace = Util.getMillis();
    private long linea = nace + 260;
    private int cual;
    private int elegido;
    private int sonadas;
    private boolean eligio;
    private final List<int[]> zonas = new ArrayList<>();

    private static CharlaPayload espera;
    private static long hasta;
    private static float zoom;
    private static long zoomAntes;

    private PantallaCharla(CharlaPayload de) {
        super(Component.literal(de.nombre()));
        this.de = de;
    }

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(CharlaPayload.TYPE, (p, c) -> {
            espera = p;
            hasta = Util.getMillis() + 15000;
        });
        // si todavía hay otra pantalla (la de la batalla), espera a que se cierre
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (espera == null) {
                return;
            }
            if (mc.player == null || Util.getMillis() > hasta) {
                espera = null;
            } else if (mc.screen == null || mc.screen instanceof PantallaCharla) {
                mc.setScreen(new PantallaCharla(espera));
                Sonidos.tocar("abre", 1.1f, 0.4f);
                espera = null;
            }
        });
    }

    // ------------------------------------------------------------------ la cámara

    /** El campo de visión con el acercamiento, que entra y sale suave. */
    public static double vista(double fov) {
        long t = Util.getMillis();
        float dt = Math.min(0.1f, (t - zoomAntes) / 1000f);
        zoomAntes = t;
        float meta = Minecraft.getInstance().screen instanceof PantallaCharla ? 1 : 0;
        zoom += (meta - zoom) * (1 - (float) Math.exp(-dt * 7));
        if (zoom < 0.002f) {
            zoom = 0;
            return fov;
        }
        return fov * Mth.lerp(zoom, 1, CERCA);
    }

    public static boolean abierta() {
        return Minecraft.getInstance().screen instanceof PantallaCharla;
    }

    private long girado = nace;

    private void mirar(float pt) {
        long t = Util.getMillis();
        float dt = Math.min(0.1f, (t - girado) / 1000f);
        girado = t;
        Entity e = minecraft.level == null ? null : minecraft.level.getEntity(de.entidad());
        if (e == null || minecraft.player == null) {
            return;
        }
        // un poco abajo de los ojos, para que su cara quede arriba del recuadro
        Vec3 d = e.getEyePosition(pt).subtract(0, 0.55, 0).subtract(minecraft.player.getEyePosition(pt));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        float k = 1 - (float) Math.exp(-dt * 8);
        var p = minecraft.player;
        p.setYRot(p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()) * k);
        p.setXRot(p.getXRot() + (pitch - p.getXRot()) * k);
        p.yRotO = p.getYRot();
        p.xRotO = p.getXRot();
        p.yHeadRot = p.yHeadRotO = p.getYRot();
    }

    // ------------------------------------------------------------------ el texto

    private String texto() {
        return de.lineas().isEmpty() ? "" : de.lineas().get(cual);
    }

    private boolean ultima() {
        return cual >= de.lineas().size() - 1;
    }

    private int letras() {
        return (int) Mth.clamp((Util.getMillis() - linea) / POR_LETRA, 0, texto().length());
    }

    private void seguir() {
        if (letras() < texto().length()) {
            linea = Util.getMillis() - texto().length() * POR_LETRA;
            sonadas = texto().length();
        } else if (!ultima()) {
            cual++;
            linea = Util.getMillis();
            sonadas = 0;
            voz = false;
            Sonidos.tocar("clic", 1f, 0.35f);
        } else {
            elegir(elegido);
        }
    }

    private void elegir(int n) {
        if (eligio) {
            return;
        }
        eligio = true;
        String[] b = n < de.botones().size() ? de.botones().get(n).split("\\|", 2) : new String[]{"no"};
        Sonidos.tocar(b[0].equals("no") ? "cierra" : "jugar", 1f, 0.5f);
        onClose();
        if (!b[0].equals("no")) {
            ClientPlayNetworking.send(new RespuestaPayload(de.id(), b[0]));
        }
    }

    private boolean voz;
    private boolean conVoz;

    /** La voz grabada si existe; si no, un sonidito por letra con el tono de cada quien. */
    private void hablar(int n) {
        if (!voz && Util.getMillis() >= linea) {
            voz = true;
            String clave = "voz." + de.voz() + "." + (cual + 1);
            conVoz = !de.voz().isEmpty() && minecraft.getSoundManager().getSoundEvent(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, clave)) != null;
            if (conVoz) {
                Sonidos.tocar(clave, 1f, 1f);
            }
        }
        if (n > sonadas) {
            char c = texto().charAt(n - 1);
            if (!conVoz && Character.isLetterOrDigit(c) && n >= sonadas + 2) {
                Sonidos.tocar("habla", de.tono() * (0.94f + 0.12f * minecraft.level.random.nextFloat()), 0.4f);
                sonadas = n;
            } else if (!Character.isLetterOrDigit(c)) {
                sonadas = n;
            }
        }
    }

    // ------------------------------------------------------------------ el dibujo

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        // sin fondo: se sigue viendo el mundo
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        mirar(dt);
        long t = Util.getMillis();
        float a = Mth.clamp((t - nace) / 260f, 0, 1);
        a = 1 - (1 - a) * (1 - a) * (1 - a);
        int n = letras();
        hablar(n);
        g.fillGradient(0, height - 130, width, height, 0, Pincel.alfa(0xFF000000, 0.55f * a));
        Avisos.dibujar(g, false);

        int color = 0xFF000000 | de.color();
        int w = Math.min(380, width - 2 * MARGEN);
        int x = (width - w) / 2;
        int y = height - ALTO - MARGEN + Math.round((1 - a) * 18);
        Pincel.panel(g, x, y, w, ALTO, a);
        // su nombre, montado en la orilla de arriba
        Component nom = Pincel.negra(de.nombre());
        Component ran = Pincel.fina(de.rango());
        int an = font.width(nom);
        int wn = an + 8 + font.width(ran) + 18;
        Pincel.panel(g, x + 10, y - 11, wn, 20, a);
        g.fill(x + 11, y + 8, x + 9 + wn, y + 9, Pincel.alfa(color, a));
        g.drawString(font, nom, x + 18, y - 6, Pincel.alfa(color, a), false);
        g.drawString(font, ran, x + 26 + an, y - 5, Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);

        // se acomodan los renglones con la frase completa, para que las palabras no brinquen al escribirse
        int quedan = n;
        int fila = 0;
        for (FormattedCharSequence l : font.split(Pincel.fina(texto()), w - 32)) {
            StringBuilder s = new StringBuilder();
            l.accept((i, e, c) -> {
                s.appendCodePoint(c);
                return true;
            });
            if (quedan <= 0) {
                break;
            }
            String parte = s.substring(0, Math.min(quedan, s.length()));
            g.drawString(font, Pincel.fina(parte), x + 16, y + 17 + fila * 13, Pincel.alfa(Pincel.BLANCO, a), false);
            quedan -= s.length() + 1;
            fila++;
        }
        zonas.clear();
        boolean listo = n >= texto().length();
        if (listo && !ultima()) {
            int by = y + ALTO - 12 + (int) (t / 280 % 2);
            for (int i = 0; i < 4; i++) {
                g.fill(x + w - 20 + i, by + i, x + w - 12 - i, by + i + 1, color);
            }
        } else if (listo) {
            botones(g, x + w - 10, y + ALTO - 24, mx, my, color, t);
        }
        if (ultima()) {
            premios(g, y - 20, t);
        }
    }

    private void botones(GuiGraphics g, int der, int y, int mx, int my, int color, long t) {
        List<int[]> l = new ArrayList<>();
        int total = 0;
        for (String b : de.botones()) {
            int w = font.width(Pincel.fina(b.substring(b.indexOf('|') + 1))) + 22;
            l.add(new int[]{0, y, w, 17});
            total += w + 6;
        }
        int x = der - total + 6;
        for (int i = 0; i < l.size(); i++) {
            int[] r = l.get(i);
            r[0] = x;
            x += r[2] + 6;
            if (mx >= r[0] && mx < r[0] + r[2] && my >= y && my < y + r[3] && elegido != i) {
                elegido = i;
                Sonidos.tocar("encima", 1f, 0.25f);
            }
            boolean si = elegido == i;
            Pincel.panel(g, r[0], y, r[2], r[3], 1);
            if (si) {
                g.fill(r[0] + 1, y + 1, r[0] + r[2] - 1, y + r[3] - 1, Pincel.alfa(color, 0.85f + 0.1f * Mth.sin(t / 200f)));
            }
            g.drawString(font, Pincel.fina(de.botones().get(i).substring(de.botones().get(i).indexOf('|') + 1)), r[0] + 11, y + 4, si ? Pincel.TINTA : Pincel.BLANCO, false);
        }
        zonas.addAll(l);
    }

    private long premiosDesde;

    /** Lo que ganó: una tarjeta por cosa, que van cayendo arriba del recuadro. */
    private void premios(GuiGraphics g, int abajo, long t) {
        if (de.premios().isEmpty()) {
            return;
        }
        if (premiosDesde == 0) {
            premiosDesde = t;
            Sonidos.tocar("mision", 1f, 0.5f);
        }
        List<Component> nombres = new ArrayList<>();
        List<ItemStack> cosas = new ArrayList<>();
        int total = -6;
        for (String s : de.premios()) {
            String[] q = s.split("\\|", 3);
            ItemStack i = q[0].equals("moneda") ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(q[0])));
            Component c = Pincel.fina(i.isEmpty() ? q[2] : i.getHoverName().getString() + (q[1].equals("1") ? "" : "  ×" + q[1]));
            cosas.add(i);
            nombres.add(c);
            total += 28 + font.width(c) + 6;
        }
        // si no caben en un renglón, se reparten en dos
        int filas = total > width - 20 ? 2 : 1;
        int por = (cosas.size() + filas - 1) / filas;
        for (int f = 0; f < filas; f++) {
            int ini = f * por;
            int fin = Math.min(cosas.size(), ini + por);
            int w = -6;
            for (int i = ini; i < fin; i++) {
                w += 34 + font.width(nombres.get(i));
            }
            int x = (width - w) / 2;
            int y = abajo - 24 * (filas - f);
            for (int i = ini; i < fin; i++) {
                float k = Mth.clamp((t - premiosDesde - i * 130) / 260f, 0, 1);
                int an = 28 + font.width(nombres.get(i));
                if (k > 0) {
                    int py = y - Math.round((1 - k) * (1 - k) * 16);
                    Pincel.panel(g, x, py, an, 20, k);
                    if (cosas.get(i).isEmpty()) {
                        Logo.chica(g, x + 6, py + 10 - Logo.CHICA / 2);
                    } else {
                        g.renderItem(cosas.get(i), x + 3, py + 2);
                    }
                    g.drawString(font, nombres.get(i), x + 22, py + 6, Pincel.alfa(Pincel.BLANCO, k), false);
                }
                x += an + 6;
            }
        }
    }

    // ------------------------------------------------------------------ teclas y mouse

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        for (int i = 0; i < zonas.size(); i++) {
            int[] r = zonas.get(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                elegir(i);
                return true;
            }
        }
        // en la última línea hay que elegir un botón: un clic perdido no debe empezar una batalla
        if (zonas.isEmpty()) {
            seguir();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int k, int s, int m) {
        if (k == 257 || k == 335 || k == 32) {
            seguir();
            return true;
        }
        if ((k == 262 || k == 263 || k == 258) && !zonas.isEmpty()) {
            elegido = Math.floorMod(elegido + (k == 263 ? -1 : 1), zonas.size());
            Sonidos.tocar("encima", 1f, 0.25f);
            return true;
        }
        return super.keyPressed(k, s, m);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
