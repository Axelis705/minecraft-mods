package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.Color;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.event.TickEvent;

/**
 * (Cliente) Los avisos del Renacer ("Misión", "Eres un alma", "Has renacido"…): en lugar del título de Minecraft, que tapa media pantalla,
 * un título más chico arriba del centro, con una franja oscura detrás y dos líneas del color del aviso a los lados; aparece y se desvanece.
 */
public final class Avisos {
    private Avisos() {
    }

    /** Ticks: aparece, se queda y se desvanece (como el título de antes). */
    private static final int ENTRA = 8, QUEDA = 60, SALE = 20;
    /** Qué tan grande va el título (el de Minecraft va a 4). */
    private static final float GRANDE = 1.6F;

    private static ITextComponent arriba, abajo;
    private static int reloj, desde;

    public static void mostrar(ITextComponent a, ITextComponent b) {
        arriba = a;
        abajo = b;
        desde = reloj;
    }

    /** ¿Hay un aviso en pantalla? (para las pruebas). */
    public static String actual() {
        return arriba == null ? "" : arriba.getString();
    }

    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        reloj++;
        if (arriba != null && reloj - desde > ENTRA + QUEDA + SALE) {
            arriba = null;
            abajo = null;
        }
        if (Minecraft.getInstance().level == null) {
            arriba = null;
            abajo = null;
        }
    }

    public static void dibujar(MatrixStack ms, int ancho, int alto, float parcial) {
        Minecraft mc = Minecraft.getInstance();
        if (arriba == null || mc.options.hideGui) {
            return;
        }
        float t = reloj - desde + parcial;
        float a = t < ENTRA ? t / ENTRA : t > ENTRA + QUEDA ? 1 - (t - ENTRA - QUEDA) / SALE : 1;
        a = MathHelper.clamp(a, 0, 1);
        if (a < 0.02F) {
            return;
        }
        FontRenderer f = mc.font;
        boolean conAbajo = abajo != null && !abajo.getString().isEmpty();
        int cx = ancho / 2;
        int y = (int) (alto * 0.25F);
        int altoTitulo = (int) (9 * GRANDE);
        int y1 = y + altoTitulo + (conAbajo ? 14 : 2);
        // franja oscura detrás, que se desvanece arriba y abajo
        int sombra = (int) (a * 0x60);
        AbstractGui.fill(ms, 0, y - 4, ancho, y1 + 2, sombra << 24);
        int borde = (int) (a * 0x60) << 24;
        fillVertical(ms, 0, y - 14, ancho, y - 4, 0, borde);
        fillVertical(ms, 0, y1 + 2, ancho, y1 + 12, borde, 0);
        // el título, sube un poquito al aparecer
        int alfa = Math.max(4, (int) (a * 255)) << 24;
        float sube = (1 - Math.min(1, t / ENTRA)) * 4;
        int wa = f.width(arriba);
        ms.pushPose();
        ms.translate(cx, y + sube, 0);
        ms.scale(GRANDE, GRANDE, 1);
        f.drawShadow(ms, arriba, -wa / 2F, 0, 0xFFFFFF | alfa);
        ms.popPose();
        // dos líneas a los lados, del color del título
        Color c = arriba.getStyle().getColor();
        int col = c == null ? 0xFFFFFF : c.getValue();
        int mitad = (int) (wa * GRANDE / 2) + 8;
        int largo = (int) (36 * a);
        int ly = y + altoTitulo / 2;
        AbstractGui.fill(ms, cx - mitad - largo, ly, cx - mitad, ly + 1, ((int) (a * 0xB0) << 24) | col);
        AbstractGui.fill(ms, cx + mitad, ly, cx + mitad + largo, ly + 1, ((int) (a * 0xB0) << 24) | col);
        if (conAbajo) {
            int wb = f.width(abajo);
            f.drawShadow(ms, abajo, cx - wb / 2F, y + altoTitulo + 4, 0xD8D8D8 | alfa);
        }
    }

    /** Un degradado de arriba (c0) a abajo (c1). */
    private static void fillVertical(MatrixStack ms, int x0, int y0, int x1, int y1, int c0, int c1) {
        new AbstractGui() {
            void dibujar() {
                fillGradient(ms, x0, y0, x1, y1, c0, c1);
            }
        }.dibujar();
    }
}
