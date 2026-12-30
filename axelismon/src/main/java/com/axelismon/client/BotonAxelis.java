package com.axelismon.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Los botones de la pantalla de inicio: con relieve, icono que se mueve, brillo que los cruza y chispas al pasar el mouse. */
public final class BotonAxelis extends Button {
    public enum Tipo {
        JUGAR(0xFFFFE27A, 0xFFF09A2C, 0xFFA8511A, 0xFFFFF7D2),
        OPCIONES(0xFF9A6BE0, 0xFF6236AE, 0xFF371A6E, 0xFFD9BEFF),
        SALIR(0xFFE36A86, 0xFFA8325A, 0xFF641838, 0xFFFFC2CF);

        final int arriba;
        final int abajo;
        final int canto;
        final int luz;

        Tipo(int arriba, int abajo, int canto, int luz) {
            this.arriba = arriba;
            this.abajo = abajo;
            this.canto = canto;
            this.luz = luz;
        }
    }

    private static final String[] ENGRANE = {"...##...", ".#.##.#.", "..####..", "###..###", "###..###", "..####..", ".#.##.#.", "...##..."};
    private static final String[] PUERTA = {"#####...", "#...#...", "#...#.#.", "#...####", "#..#####", "#...####", "#...#.#.", "#####..."};
    private static ItemStack bola;

    private final Tipo tipo;
    private float encima;
    private long antes = Util.getMillis();
    private boolean estaba;
    private long clic = -10000;

    public BotonAxelis(int x, int y, int w, int h, String texto, Tipo tipo, OnPress alPresionar) {
        super(x, y, w, h, Component.literal(texto), alPresionar, DEFAULT_NARRATION);
        this.tipo = tipo;
    }

    @Override
    public void playDownSound(SoundManager s) {
        Sonidos.tocar(tipo == Tipo.JUGAR ? "jugar" : "clic", tipo == Tipo.SALIR ? 0.8f : 1f, 0.6f);
    }

    @Override
    public void onPress() {
        clic = Util.getMillis();
        super.onPress();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        long ahora = Util.getMillis();
        float dt = Math.min(0.1f, (ahora - antes) / 1000f);
        antes = ahora;
        boolean sobre = isHoveredOrFocused();
        if (isHovered() && !estaba) {
            Sonidos.tocar("encima", tipo == Tipo.JUGAR ? 1.1f : tipo == Tipo.OPCIONES ? 1f : 0.9f, 0.5f);
        }
        estaba = isHovered();
        encima += ((sobre ? 1 : 0) - encima) * (1 - (float) Math.exp(-dt * 14));
        float t = (ahora % 3_600_000L) / 1000f;
        float cx = getX() + width / 2f;
        float cy = getY() + height / 2f;
        float hundido = Mth.clamp(1 - (ahora - clic) / 160f, 0, 1);
        float esc = 1 + 0.05f * encima - 0.05f * hundido;

        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(esc, esc, 1);
        g.pose().translate(-width / 2f, -height / 2f, 0);
        int w = width;
        int h = height;
        // resplandor alrededor
        for (int i = 3; i >= 1; i--) {
            int a = (int) (34 * encima * (4 - i) / 3f * (0.8f + 0.2f * Mth.sin(t * 5)));
            pastilla(g, -i, -i, w + 2 * i, h + 2 * i, a << 24 | tipo.luz & 0xFFFFFF, a << 24 | tipo.luz & 0xFFFFFF);
        }
        // sombra, contorno, canto (da el grosor), filo claro y cara
        pastilla(g, 1, 2, w, h, 0x50000000, 0x50000000);
        pastilla(g, 0, 0, w, h, 0xFF1C0C30, 0xFF1C0C30);
        pastilla(g, 1, 1, w - 2, h - 2, tipo.canto, tipo.canto);
        int cara = h - 5;
        int arriba = FastColor.ARGB32.lerp(encima * 0.35f, tipo.arriba, 0xFFFFFFFF);
        int abajo = FastColor.ARGB32.lerp(encima * 0.25f, tipo.abajo, 0xFFFFFFFF);
        pastilla(g, 1, 1, w - 2, cara, tipo.luz, FastColor.ARGB32.lerp(0.5f, tipo.luz, tipo.abajo));
        pastilla(g, 2, 2, w - 4, cara - 2, arriba, abajo);
        g.fill(4, 3, w - 4, 3 + cara / 3, 0x30FFFFFF);
        // destello que lo cruza cada tanto (en Jugar, más seguido)
        float cada = tipo == Tipo.JUGAR ? 3.2f : 6.4f;
        float p = (t + tipo.ordinal() * 0.7f) % cada / 0.7f;
        if (p < 1) {
            int bx = (int) (-10 + p * (w + 20));
            for (int y = 2; y < cara; y++) {
                int x0 = Mth.clamp(bx - y / 2, 3, w - 3);
                int x1 = Mth.clamp(bx - y / 2 + 7, 3, w - 3);
                if (x1 > x0) {
                    g.fill(x0, y, x1, y + 1, 0x58FFFFFF);
                }
            }
        }

        Font font = Minecraft.getInstance().font;
        float te = tipo == Tipo.JUGAR ? 1.5f : 1f;
        int tw = (int) (font.width(getMessage()) * te);
        int ic = tipo == Tipo.JUGAR ? 16 : 8;
        int junto = ic + 5 + tw;
        float ix = (w - junto) / 2f;
        float medio = 1 + cara / 2f;
        icono(g, ix + ic / 2f, medio, t);
        g.pose().pushPose();
        g.pose().translate(ix + ic + 5, medio - 4 * te, 0);
        g.pose().scale(te, te, 1);
        // letras blancas con contorno oscuro: se leen sobre cualquier color
        int borde = tipo == Tipo.JUGAR ? 0xFF6B2C10 : 0xFF241040;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}}) {
            g.drawString(font, getMessage(), d[0], d[1], borde, false);
        }
        g.drawString(font, getMessage(), 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();

        // chispas que suben mientras el mouse está encima, y estallan al hacer clic
        int cuantas = tipo == Tipo.JUGAR ? 14 : 8;
        for (int i = 0; i < cuantas && encima > 0.05f; i++) {
            float vida = (t * (0.7f + azar(i) * 0.6f) + azar(i + 50)) % 1f;
            float px = azar(i + 100) * w + Mth.sin(t * 3 + i) * 2;
            int a = (int) (230 * encima * (1 - vida));
            punto(g, px, h - 4 - vida * (h + 10), i % 3 == 0 ? 2 : 1, a << 24 | (i % 2 == 0 ? 0xFFFFFF : tipo.luz & 0xFFFFFF));
        }
        float e = (ahora - clic) / 500f;
        if (e < 1) {
            for (int i = 0; i < 26; i++) {
                float ang = i / 26f * Mth.TWO_PI;
                float r = 8 + 46 * e * (0.6f + 0.4f * azar(i + 200));
                punto(g, w / 2f + Mth.cos(ang) * (w / 2f - 8 + r * 0.5f), h / 2f + Mth.sin(ang) * r * 0.8f, 2, (int) (255 * (1 - e)) << 24 | tipo.luz & 0xFFFFFF);
            }
        }
        g.pose().popPose();
    }

    private void icono(GuiGraphics g, float x, float y, float t) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        if (tipo == Tipo.JUGAR) {
            if (bola == null) {
                bola = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cobblemon", "poke_ball")));
            }
            // la Poké Ball de Cobblemon: se mece como cuando atrapas a uno
            float mece = Math.max(0, Mth.sin(t * 1.6f)) * Mth.sin(t * 13) * (8 + 14 * encima);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(mece));
            if (!bola.isEmpty()) {
                g.renderItem(bola, -8, -8);
            }
        } else {
            if (tipo == Tipo.OPCIONES) {
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(encima * ((t * 120) % 360)));
            } else {
                g.pose().translate(encima * (1 + Mth.sin(t * 8)), 0, 0);
            }
            String[] d = tipo == Tipo.OPCIONES ? ENGRANE : PUERTA;
            for (int pasada = 0; pasada < 2; pasada++) {
                int o = 1 - pasada;
                for (int j = 0; j < 8; j++) {
                    for (int i = 0; i < 8; i++) {
                        if (d[j].charAt(i) == '#') {
                            g.fill(i - 4 + o, j - 4 + o, i - 3 + o, j - 3 + o, pasada == 0 ? 0xFF241040 : 0xFFFFFFFF);
                        }
                    }
                }
            }
        }
        g.pose().popPose();
    }

    /** Rectángulo con las esquinas redondeadas en escalón, con degradado. */
    static void pastilla(GuiGraphics g, int x, int y, int w, int h, int arriba, int abajo) {
        int[] corte = {3, 1, 1};
        for (int j = 0; j < h; j++) {
            int e = Math.min(j, h - 1 - j);
            int c = e < corte.length && h > 6 ? corte[e] : 0;
            int col = arriba == abajo ? arriba : FastColor.ARGB32.lerp(h < 2 ? 0 : j / (float) (h - 1), arriba, abajo);
            if ((col >>> 24) > 3) {
                g.fill(x + c, y + j, x + w - c, y + j + 1, col);
            }
        }
    }

    private static void punto(GuiGraphics g, float x, float y, int l, int color) {
        if ((color >>> 24) < 6) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.fill(0, 0, l, l, color);
        g.pose().popPose();
    }

    private static float azar(int n) {
        int h = n * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535f;
    }
}
