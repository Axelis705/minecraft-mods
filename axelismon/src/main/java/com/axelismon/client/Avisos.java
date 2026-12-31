package com.axelismon.client;

import com.axelismon.Aviso;
import com.axelismon.AvisoPayload;
import com.axelismon.Config;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Los avisos: tarjetas que entran por la derecha, debajo del dinero, una bajo la otra, y se van solas. */
public final class Avisos {
    private Avisos() {
    }

    private static final class Tarjeta {
        AvisoPayload p;
        long nace;
        long toca;
        float y = -1;
    }

    private static final List<Tarjeta> LISTA = new ArrayList<>();
    private static final long VIDA = 4200;
    private static final int ALTO = 30;

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(AvisoPayload.TYPE, (p, c) -> poner(p));
    }

    static void poner(Aviso.Icono icono, int color, String titulo, String texto, String sonido) {
        poner(new AvisoPayload("", icono.ordinal(), color, titulo, texto, sonido));
    }

    private static void poner(AvisoPayload p) {
        long t = Util.getMillis();
        for (Tarjeta x : LISTA) {
            // el mismo aviso otra vez: se queda donde está, sin sonar de nuevo
            if (!p.clave().isEmpty() && p.clave().equals(x.p.clave()) && t - x.toca < VIDA - 400) {
                boolean cambia = !p.texto().equals(x.p.texto());
                x.p = p;
                x.toca = t;
                if (cambia && !p.sonido().isEmpty()) {
                    Sonidos.tocar(p.sonido(), 1f, 0.45f);
                }
                return;
            }
        }
        Tarjeta x = new Tarjeta();
        x.p = p;
        x.nace = x.toca = t;
        LISTA.add(x);
        while (LISTA.size() > 4) {
            LISTA.remove(0);
        }
        if (!p.sonido().isEmpty()) {
            Sonidos.tocar(p.sonido(), 1f, 0.6f);
        }
    }

    static void dibujar(GuiGraphics g, boolean conDinero) {
        Minecraft mc = Minecraft.getInstance();
        if (LISTA.isEmpty() || mc.options.hideGui) {
            return;
        }
        long t = Util.getMillis();
        LISTA.removeIf(x -> t - x.toca > VIDA);
        // debajo del dinero (que está arriba a la derecha de fábrica)
        int y = conDinero && "arriba_derecha".equals(Config.actual.posicion) ? Config.actual.margenY + Logo.CHICA + 16 : 8;
        // los del celular salen en la misma esquina: los nuestros se acomodan debajo
        int celular = delCelular();
        if (celular > 0) {
            y = Math.max(y, 8 + celular * 40);
        }
        int pantalla = g.guiWidth();
        for (Tarjeta x : LISTA) {
            float entra = Math.min(1, (t - x.nace) / 280f);
            entra = 1 - (1 - entra) * (1 - entra) * (1 - entra);
            float sale = Math.max(0, (t - x.toca - (VIDA - 350)) / 350f);
            float k = entra - sale * sale;
            x.y = x.y < 0 ? y : x.y + (y - x.y) * 0.25f;
            int tope = Math.min(220, pantalla * 2 / 5);
            int w = Math.max(110, Math.min(tope, 24 + Math.max(etiqueta(x.p.titulo()), Pincel.letra().width(Pincel.fina(x.p.texto()))) + 10));
            int px = pantalla - Math.round((w + 8) * k);
            int py = Math.round(x.y);
            int color = 0xFF000000 | x.p.color();
            var lineas = Pincel.letra().split(Pincel.fina(x.p.texto()), w - 32);
            int n = Math.min(2, Math.max(1, lineas.size()));
            int alto = ALTO + (n - 1) * 11;
            Pincel.panel(g, px, py, w, alto, 1);
            Pincel.icono(g, px + 7, py + 9, x.p.icono(), 1);
            etiqueta(g, x.p.titulo(), px + 24, py + 6, color);
            for (int i = 0; i < Math.min(n, lineas.size()); i++) {
                g.drawString(Pincel.letra(), lineas.get(i), px + 24, py + 17 + i * 11, Pincel.BLANCO, false);
            }
            float queda = 1 - Math.min(1, (t - x.toca) / (float) VIDA);
            g.fill(px + 1, py + alto - 1, px + 1 + Math.round((w - 2) * queda), py + alto, color);
            y += alto + 6;
        }
    }

    /** Mayúsculas finas y separadas, como "STUDIO" en el logo. */
    private static void etiqueta(GuiGraphics g, String s, int x, int y, int c) {
        for (char l : s.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            var q = Pincel.fina(String.valueOf(l));
            g.drawString(Pincel.letra(), q, x, y, c, false);
            x += Pincel.letra().width(q) + 1;
        }
    }

    private static int etiqueta(String s) {
        return Pincel.letra().width(Pincel.fina(s.toUpperCase(java.util.Locale.ROOT))) + s.length() - 1;
    }

    private static List<?> celular;
    private static boolean sinCelular;

    /** Cuántas notificaciones de Axelis Phone hay en pantalla (0 si no está instalado). */
    private static int delCelular() {
        if (celular == null && !sinCelular) {
            sinCelular = true;
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("celular")) {
                try {
                    var f = Class.forName("com.celular.client.PhoneHud").getDeclaredField("TOASTS");
                    f.setAccessible(true);
                    celular = (List<?>) f.get(null);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    com.axelismon.Axelismon.LOG.warn("[Axelismon] No se encontraron las notificaciones del celular: {}", e.toString());
                }
            }
        }
        return celular == null ? 0 : celular.size();
    }

    static void limpiar() {
        LISTA.clear();
    }
}
