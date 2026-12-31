package com.axelismon.client;

import com.axelismon.Aviso;
import com.axelismon.AvisoPayload;
import com.axelismon.Config;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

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
                    Sonidos.aviso(p.sonido(), 0.7f);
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
            Sonidos.aviso(p.sonido(), 1f);
        }
    }

    /** Los que se ven mejor con un objeto de Cobblemon girando que con el dibujo plano. */
    private static final java.util.Map<Aviso.Icono, String> OBJETOS = java.util.Map.of(Aviso.Icono.BROTE, "cobblemon:poke_ball", Aviso.Icono.CORAZON, "cobblemon:potion",
            Aviso.Icono.PLUMA, "cobblemon:pokedex_red");
    private static final int CUADRO = 26;

    static void dibujar(GuiGraphics g, boolean conDinero) {
        Minecraft mc = Minecraft.getInstance();
        if (LISTA.isEmpty() || mc.options.hideGui) {
            return;
        }
        long t = Util.getMillis();
        LISTA.removeIf(x -> t - x.toca > VIDA);
        // debajo del dinero (que está arriba a la derecha de fábrica)
        int y = conDinero && "arriba_derecha".equals(Config.actual.posicion) ? Config.actual.margenY + Logo.CHICA + (AxelismonClient.cambiando() ? 32 : 16) : 8;
        // los del celular salen en la misma esquina: los nuestros se acomodan debajo
        int celular = delCelular();
        if (celular > 0) {
            y = Math.max(y, 8 + celular * 40);
        }
        if (EnBatalla.si()) {
            y = Math.max(y, 52);
        }
        int pantalla = g.guiWidth();
        for (Tarjeta x : LISTA) {
            float e = Math.min(1, (t - x.nace) / 420f) - 1;
            // entra un poquito de más y regresa
            float entra = 1 + 2.3f * e * e * e + 1.3f * e * e;
            float sale = Math.max(0, (t - x.toca - (VIDA - 350)) / 350f);
            float k = entra - sale * sale * 1.2f;
            x.y = x.y < 0 ? y : x.y + (y - x.y) * 0.25f;
            int tope = Math.min(230, pantalla * 2 / 5);
            int w = Math.max(124, Math.min(tope, CUADRO + 16 + Math.max(etiqueta(x.p.titulo()), Pincel.letra().width(Pincel.fina(x.p.texto()))) + 10));
            int px = pantalla - Math.round((w + 8) * k);
            int py = Math.round(x.y);
            int color = 0xFF000000 | x.p.color();
            var lineas = Pincel.letra().split(Pincel.fina(x.p.texto()), w - CUADRO - 22);
            int n = Math.min(2, Math.max(1, lineas.size()));
            int alto = 34 + (n - 1) * 11;
            tarjeta(g, x, px, py, w, alto, color, t);
            int tx = px + CUADRO + 12;
            etiqueta(g, x.p.titulo(), tx, py + 7, color);
            for (int i = 0; i < Math.min(n, lineas.size()); i++) {
                g.drawString(Pincel.letra(), lineas.get(i), tx, py + 19 + i * 11, Pincel.BLANCO, false);
            }
            y += alto + 6;
        }
    }

    private static void tarjeta(GuiGraphics g, Tarjeta x, int px, int py, int w, int alto, int color, long t) {
        long vive = t - x.nace;
        Pincel.panel(g, px, py, w, alto, 1);
        // el color entra desde la izquierda y se va apagando
        for (int i = 0; i < 48; i++) {
            g.fill(px + 1 + i * 2, py + 1, px + 3 + i * 2, py + alto - 1, Pincel.alfa(color, 0.20f * (1 - i / 48f)));
        }
        // un destello que cruza la tarjeta al llegar
        float d = (vive - 380) / 520f;
        if (d > 0 && d < 1) {
            int cx = px + Math.round(d * (w + 24)) - 12;
            for (int j = 1; j < alto - 1; j++) {
                int a = Math.max(px + 1, cx - j / 3);
                int b = Math.min(px + w - 1, cx - j / 3 + 9);
                if (b > a) {
                    g.fill(a, py + j, b, py + j + 1, Pincel.alfa(0xFFFFFFFF, 0.22f * (1 - Math.abs(d * 2 - 1))));
                }
            }
        }
        // el cuadro del dibujo, con su orilla de color
        int qx = px + 5;
        int qy = py + (alto - CUADRO) / 2;
        g.fill(qx + 1, qy, qx + CUADRO - 1, qy + CUADRO, Pincel.alfa(color, 0.95f));
        g.fill(qx, qy + 1, qx + CUADRO, qy + CUADRO - 1, Pincel.alfa(color, 0.95f));
        g.fillGradient(qx + 1, qy + 1, qx + CUADRO - 1, qy + CUADRO - 1, mezcla(color, 0xFF0B0C12, 0.62f), mezcla(color, 0xFF0B0C12, 0.86f));
        // salta al llegar y luego respira
        float s = Math.min(1, vive / 300f);
        float salto = 1 + 0.35f * (float) Math.sin(s * Math.PI) + 0.04f * (float) Math.sin(t / 300.0);
        g.pose().pushPose();
        g.pose().translate(qx + CUADRO / 2f, qy + CUADRO / 2f, 0);
        g.pose().scale(salto, salto, 1);
        ItemStack o = objeto(x.p.icono());
        if (o.isEmpty()) {
            g.pose().scale(1.5f, 1.5f, 1);
            Pincel.icono(g, -6, -6, x.p.icono(), 1);
        } else {
            g.pose().scale(1.15f, 1.15f, 1);
            g.renderItem(o, -8, -8);
        }
        g.pose().popPose();
        // chispas que salen del cuadro
        if (vive > 120 && vive < 900) {
            float c = (vive - 120) / 780f;
            for (int i = 0; i < 9; i++) {
                double a = i * Math.PI * 2 / 9 + x.nace % 7;
                double r = 12 + (14 + i % 3 * 6) * (1 - (1 - c) * (1 - c));
                int sx = (int) Math.round(qx + CUADRO / 2.0 + Math.cos(a) * r);
                int sy = (int) Math.round(qy + CUADRO / 2.0 + Math.sin(a) * r * 0.75 + c * c * 6);
                int m = c < 0.5f ? 2 : 1;
                g.fill(sx, sy, sx + m, sy + m, Pincel.alfa(i % 3 == 0 ? 0xFFFFFFFF : color, 1 - c));
            }
        }
        float queda = 1 - Math.min(1, (t - x.toca) / (float) VIDA);
        g.fill(px + 1, py + alto - 2, px + 1 + Math.round((w - 2) * queda), py + alto, color);
    }

    private static int mezcla(int a, int b, float k) {
        int r = Math.round((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int v = Math.round((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        int z = Math.round((a & 255) * (1 - k) + (b & 255) * k);
        return 0xFF000000 | r << 16 | v << 8 | z;
    }

    private static final java.util.Map<Integer, ItemStack> COSAS = new java.util.HashMap<>();

    private static ItemStack objeto(int icono) {
        return COSAS.computeIfAbsent(icono, i -> {
            String n = i >= 0 && i < Aviso.Icono.values().length ? OBJETOS.get(Aviso.Icono.values()[i]) : null;
            return n == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(n)).map(ItemStack::new).orElse(ItemStack.EMPTY);
        });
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
