package com.axelismon.client;

import com.axelismon.Axelismon;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** El estilo de Axelis Core (cristal ahumado, puntas en las esquinas, diamante y las dos letras propias), traído a Axelismon. */
final class Pincel {
    private Pincel() {
    }

    static final int TINTA = 0xFF0B0C12;
    static final int NEGRO = 0xFF07070B;
    static final int BLANCO = 0xFFF4F0E8;
    private static final Style FINA = Style.EMPTY.withFont(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "fina"));
    private static final Style NEGRA = Style.EMPTY.withFont(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "negra"));
    private static final ResourceLocation ICONOS = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/iconos.png");

    static MutableComponent fina(String s) {
        return Component.literal(s).withStyle(FINA);
    }

    static MutableComponent negra(String s) {
        return Component.literal(s.toUpperCase(Locale.ROOT)).withStyle(NEGRA);
    }

    static Font letra() {
        return Minecraft.getInstance().font;
    }

    static int alfa(int c, float a) {
        return Math.round((c >>> 24) * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF;
    }

    static void marco(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 1, y, x + w - 1, y + 1, c);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h, float a) {
        marco(g, x - 1, y - 1, w + 2, h + 2, alfa(NEGRO, 0.35f * a));
        int f = alfa(TINTA, 0.76f * a);
        g.fill(x + 1, y, x + w - 1, y + h, f);
        g.fill(x, y + 1, x + 1, y + h - 1, f);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, f);
        marco(g, x, y, w, h, alfa(BLANCO, 0.26f * a));
        int m = alfa(BLANCO, 0.75f * a);
        int r = x + w - 1;
        int b = y + h - 1;
        g.fill(x + 1, y, x + 5, y + 1, m);
        g.fill(x, y + 1, x + 1, y + 5, m);
        g.fill(r - 4, y, r, y + 1, m);
        g.fill(r, y + 1, r + 1, y + 5, m);
        g.fill(x + 1, b, x + 5, b + 1, m);
        g.fill(x, b - 4, x + 1, b, m);
        g.fill(r - 4, b, r, b + 1, m);
        g.fill(r, b - 4, r + 1, b, m);
    }

    static void icono(GuiGraphics g, int x, int y, int n, float a) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, a);
        g.blit(ICONOS, x, y, 12, 12, n % 8 * 16, n / 8 * 16, 12, 12, 128, 64);
        g.setColor(1, 1, 1, 1);
    }

    /** El renglón más largo que quepa, con puntos suspensivos si sobra. */
    static String cabe(String s, int w) {
        if (letra().width(fina(s)) <= w) {
            return s;
        }
        while (s.length() > 1 && letra().width(fina(s + "…")) > w) {
            s = s.substring(0, s.length() - 1);
        }
        return s.stripTrailing() + "…";
    }
}
