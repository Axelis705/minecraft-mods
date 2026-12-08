package com.harvestcrops.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.odelin.Historia;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * (Cliente) Lo que grita Odelín: su cara en un cuadrito y el texto que se va escribiendo, abajo a la izquierda (arriba de la barra), unos
 * segundos. Se ve bien en un video: el que mira sabe quién habla y qué dice.
 */
public final class Gritos {
    private static String texto = "";
    /** Quién habla: Odelín o "???" (la de la camioneta). */
    private static boolean vendedor;
    private static long desde, hasta;

    private Gritos() {
    }

    public static void init() {
        com.axeliscore.fx.client.Hud.add(Gritos::dibujar);
    }

    /** Los que esperan su turno (uno a la vez, con tiempo para leer). */
    private static final java.util.ArrayDeque<String[]> COLA = new java.util.ArrayDeque<>();

    public static void recibir(String clave, String quien) {
        String t = Component.translatable(clave).getString();
        // el mismo texto que ya está o que ya espera: no se repite
        if (t.equals(texto) && activo() || COLA.stream().anyMatch(c -> c[0].equals(t))) {
            return;
        }
        COLA.addLast(new String[] {t, quien});
        while (COLA.size() > 3) {
            COLA.pollFirst();
        }
        if (!activo()) {
            siguiente();
        }
    }

    private static void siguiente() {
        String[] c = COLA.pollFirst();
        if (c == null) {
            return;
        }
        vendedor = "vendedor".equals(c[1]);
        texto = c[0];
        desde = System.currentTimeMillis();
        // tiempo para leer con calma: lo que tarda en escribirse y luego un rato más según lo largo
        hasta = desde + texto.length() * 35L + 2600 + texto.length() * 45L;
    }

    /** (Pruebas) ¿Hay un grito en pantalla? */
    public static boolean activo() {
        return System.currentTimeMillis() < hasta;
    }

    private static void dibujar(G g, int w, int h) {
        long now = System.currentTimeMillis();
        if (now >= hasta && !COLA.isEmpty()) {
            siguiente();
        }
        if (now >= hasta || texto.isEmpty() || com.axeliscore.fx.client.Hud.oculto() || Minecraft.getInstance().player == null) {
            return;
        }
        float entra = Math.min(1F, (now - desde) / 220F), sale = Math.min(1F, (hasta - now) / 300F);
        float a = Ui.ease(Math.min(entra, sale));
        Font f = Ui.font();
        int ancho = Math.min(220, w / 2 - 20);
        // se va escribiendo
        int letras = (int) Math.min(texto.length(), (now - desde) / 35);
        List<String> lineas = Ui.wrap(texto.substring(0, letras), ancho - 40);
        int alto = Math.max(34, 16 + lineas.size() * 10);
        int x = 8 + Math.round((1 - a) * -40), y = h - 58 - alto;
        Ui.round(g, x - 1, y - 1, ancho + 2, alto + 2, Ui.alpha(0xFF000000, 0.6F * a));
        g.fillGradient(x, y, x + ancho, y + alto, Ui.alpha(0xF03A2A18, 0.94F * a), Ui.alpha(0xF0221810, 0.94F * a));
        g.fill(x, y, x + 2, y + alto, Ui.alpha(0xFF6AC04A, a));
        // su cara (se mueve un poquito mientras habla)
        int bob = letras < texto.length() ? (int) (Math.sin(now / 70.0) * 1.2) : 0;
        g.fill(x + 5, y + 5 + bob, x + 31, y + 31 + bob, Ui.alpha(0xFF15100A, a));
        net.minecraft.resources.ResourceLocation piel = vendedor ? com.harvestcrops.tienda.Tiendas.PIEL : Historia.PIEL;
        g.blit(piel, x + 6, y + 6 + bob, 24, 24, 8, 8, 8, 8, 64, 64);
        g.blit(piel, x + 6, y + 6 + bob, 24, 24, 40, 8, 8, 8, 64, 64);
        String n = Component.translatable(HarvestCrops.MODID + (vendedor ? ".vendedor.nombre" : ".odelin.nombre")).getString();
        g.drawString(f, n, x + 36, y + 4, Ui.alpha(vendedor ? 0xFFE8C04A : 0xFF9BE08A, a), true);
        int yy = y + 15;
        for (String l : lineas) {
            g.drawString(f, l, x + 36, yy, Ui.alpha(0xFFF0E6D0, a), true);
            yy += 10;
        }
    }
}
