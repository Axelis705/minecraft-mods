package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.SaldoPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;

/** El estilo de Axelis Studio en las ventanas: entrada suave, brillo bajo el mouse, logo abajo y pestaña del dinero. */
public final class Estilo {
    private Estilo() {
    }

    private static final ResourceLocation MONEDA = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/moneda.png");
    private static final long DURA_ENTRADA = 220;
    private static boolean avisado;

    public static long ahora() {
        return Util.getMillis();
    }

    private static boolean propia(Screen s) {
        // el inventario de creativo tiene pestañas arriba y abajo: ahí no se pone nada
        return !(s instanceof CreativeModeInventoryScreen);
    }

    /** Mueve la ventana mientras entra (sube un poco y crece de 96 % a 100 %). Devuelve true si empujó la pila (hay que sacarla). */
    public static boolean empezarEntrada(GuiGraphics g, Screen s, long abierta, int x, int y, int w, int h) {
        if (!avisado) {
            avisado = true;
            Axelismon.LOG.info("[Axelismon] Estilo de ventanas activo");
        }
        if (!Config.actual.animaciones || abierta < 0 || !propia(s)) {
            return false;
        }
        long t = ahora() - abierta;
        if (t >= DURA_ENTRADA) {
            return false;
        }
        float p = Math.max(0f, t / (float) DURA_ENTRADA);
        float e = 1f - (1f - p) * (1f - p) * (1f - p);
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        float esc = 0.96f + 0.04f * e;
        g.pose().pushPose();
        g.pose().translate(cx, cy + (1f - e) * 8f, 0);
        g.pose().scale(esc, esc, 1f);
        g.pose().translate(-cx, -cy, 0);
        return true;
    }

    public static void extras(GuiGraphics g, Screen s, int x, int y, int w, int h, Slot bajoMouse) {
        if (!propia(s)) {
            return;
        }
        Config c = Config.actual;
        Font font = Minecraft.getInstance().font;
        long t = ahora();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (c.animaciones && bajoMouse != null && bajoMouse.isActive()) {
            // aro de luz alrededor de la casilla (late despacio)
            float pulso = 0.5f + 0.5f * (float) Math.sin(t / 260.0);
            int a = (int) (70 + 60 * pulso);
            int col = (a << 24) | 0xFFE7A0;
            int sx = x + bajoMouse.x - 2;
            int sy = y + bajoMouse.y - 2;
            g.fill(sx, sy, sx + 20, sy + 1, col);
            g.fill(sx, sy + 19, sx + 20, sy + 20, col);
            g.fill(sx, sy + 1, sx + 1, sy + 19, col);
            g.fill(sx + 19, sy + 1, sx + 20, sy + 19, col);
        }
        // en ventanas muy altas (cofre grande con interfaz grande) no cabe: mejor nada que letras cortadas
        if (c.logoEnVentanas && y + h + 15 <= s.height) {
            String texto = "AXELIS STUDIO";
            int tw = font.width(texto);
            int ancho = 10 + 4 + tw;
            int lx = x + (w - ancho) / 2;
            int ly = y + h + 4;
            g.blit(MONEDA, lx, ly, 10, 10, 0, 0, 20, 20, 20, 20);
            g.drawString(font, texto, lx + 14, ly + 1, 0xD8F0E8FF, true);
        }
        if (c.pestanaDinero && s instanceof InventoryScreen) {
            pestana(g, font, x, y, w);
        }
        g.pose().popPose();
    }

    /** La pestaña con el dinero, pegada arriba a la derecha de la ventana del inventario (como las pestañas de creativo). */
    private static void pestana(GuiGraphics g, Font font, int x, int y, int w) {
        SaldoPayload p = AxelismonClient.saldo();
        if (p == null) {
            return;
        }
        String texto = Config.formatear(p.saldo(), p.nombre(), p.simbolo(), p.formato(), p.miles());
        int ancho = 6 + 10 + 4 + font.width(texto) + 7;
        int alto = 20;
        int px = x + w - ancho - 4;
        int py = y - alto + 3;
        int borde = 0xFF1C1921;
        int fondo = 0xFFD2CFCB;
        int luz = 0xFFFCFAF6;
        int sombra = 0xFF5C5660;
        // contorno con esquinas redondeadas arriba
        g.fill(px + 2, py, px + ancho - 2, py + 1, borde);
        g.fill(px + 1, py + 1, px + 2, py + 2, borde);
        g.fill(px + ancho - 2, py + 1, px + ancho - 1, py + 2, borde);
        g.fill(px, py + 2, px + 1, py + alto, borde);
        g.fill(px + ancho - 1, py + 2, px + ancho, py + alto, borde);
        // cuerpo (se funde con la ventana: tapa su borde de arriba)
        g.fill(px + 1, py + 2, px + ancho - 1, py + alto + 1, fondo);
        g.fill(px + 2, py + 1, px + ancho - 2, py + 2, fondo);
        g.fill(px + 2, py + 1, px + ancho - 2, py + 3, luz);
        g.fill(px + 1, py + 2, px + 3, py + alto + 1, luz);
        g.fill(px + ancho - 3, py + 3, px + ancho - 1, py + alto - 1, sombra);
        g.blit(MONEDA, px + 6, py + 6, 10, 10, 0, 0, 20, 20, 20, 20);
        g.drawString(font, texto, px + 20, py + 7, 0xFF3F3A46, false);
    }
}
