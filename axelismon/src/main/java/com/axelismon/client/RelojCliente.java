package com.axelismon.client;

import com.axelismon.Aviso;
import com.axelismon.TiempoPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Cuánto tiempo de juego queda hoy, abajo del inventario. */
public final class RelojCliente {
    private RelojCliente() {
    }

    private static final int VERDE = 0xFF7BD66A;
    private static final int ORO = 0xFFF2C14E;
    private static final int ROJO = 0xFFF0574F;
    private static final int AZUL = 0xFF59B8FF;
    private static TiempoPayload dato;
    private static long llego;

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(TiempoPayload.TYPE, (p, c) -> {
            dato = p;
            llego = Util.getMillis();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> dato = null);
    }

    static String texto(long s) {
        long h = s / 3600;
        long m = s % 3600 / 60;
        return h > 0 ? h + " h " + m + " min" : m > 0 ? m + " min" : s + " s";
    }

    public static void dibujar(GuiGraphics g, Screen s, int x, int y, int w, int h) {
        boolean creativo = s instanceof CreativeModeInventoryScreen;
        if (dato == null || dato.limite() == 0 || !creativo && !(s instanceof InventoryScreen)) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        long usado = dato.usado() + (Minecraft.getInstance().isPaused() ? 0 : Math.min(6, (Util.getMillis() - llego) / 1000));
        long queda = Math.max(0, dato.limite() - usado);
        float parte = Math.min(1, queda / (float) dato.limite());
        int color = dato.exento() ? AZUL : queda > 3600 ? VERDE : queda > 900 ? ORO : ROJO;
        Component a = Pincel.fina(dato.exento() ? "Hoy llevas " + texto(usado) : "Te quedan " + texto(queda));
        Component b = Pincel.fina(dato.exento() ? "Sin límite: eres administrador" : "Se renueva " + dato.renueva());
        // debajo de la ventana y de sus pestañas; si no cabe todo, queda el renglón importante
        int arriba = y + h + (creativo ? 30 : 18);
        int alto = s.height - arriba >= 35 ? 33 : 21;
        if (s.height - arriba < 21) {
            arriba = Math.max(0, s.height - 21);
        }
        int ancho = Math.max(font.width(a), alto == 33 ? font.width(b) : 0) + 32;
        ancho = Math.max(ancho, 120);
        int px = x + (w - ancho) / 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 50);
        Pincel.panel(g, px, arriba, ancho, alto, 1);
        Pincel.icono(g, px + 7, arriba + (alto == 33 ? 8 : 3), Aviso.Icono.RELOJ.ordinal(), 1);
        g.drawString(font, a, px + 24, arriba + 5, color, false);
        if (alto == 33) {
            g.drawString(font, b, px + 24, arriba + 16, Pincel.alfa(Pincel.BLANCO, 0.75f), false);
        }
        int by = arriba + alto - 5;
        g.fill(px + 7, by, px + ancho - 7, by + 2, 0x44FFFFFF);
        g.fill(px + 7, by, px + 7 + Math.round((ancho - 14) * (dato.exento() ? 1 : parte)), by + 2, color);
        g.pose().popPose();
    }
}
