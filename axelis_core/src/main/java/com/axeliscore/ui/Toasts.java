package com.axeliscore.ui;

import com.axeliscore.plat.client.G;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Avisos que entran por la derecha, uno debajo de otro, y se van solos a los 4.5 segundos. */
public final class Toasts {
    private static final class T {
        final ItemStack icon;
        final Component title, text;
        final int color;
        /** Con el estilo Axelis (cristal, etiqueta espaciada y letra propia). */
        final boolean axelis;
        final long born = com.axeliscore.plat.Reloj.ms();

        T(Item icon, Component title, Component text, int color) {
            this.icon = icon == null || icon == Items.AIR ? ItemStack.EMPTY : new ItemStack(icon);
            this.title = title;
            this.text = text;
            this.axelis = (color >>> 24) == AXELIS;
            this.color = color | 0xFF000000;
        }
    }

    private static final List<T> LIST = new ArrayList<>();
    static final long LIFE = 4500;
    /** Marca en el byte de arriba del color: el aviso sale con el estilo Axelis (así viaja en el mismo mensaje de siempre). */
    public static final int AXELIS = 1;

    /** Aviso con el estilo Axelis. {@code rgb}: color de la etiqueta (0 = dorado). */
    public static void addAxelis(Item icon, Component title, Component text, int rgb) {
        add(icon, title, text, ((rgb & 0xFFFFFF) == 0 ? Axelis.ORO & 0xFFFFFF : rgb & 0xFFFFFF) | AXELIS << 24);
    }

    private Toasts() {
    }

    /** Quita los avisos que se ven ahora (la grabadora de videos lo usa para tomas limpias). */
    public static void limpiar() {
        LIST.clear();
    }

    public static void add(Item icon, Component title, Component text, int color) {
        synchronized (LIST) {
            LIST.add(new T(icon, title, text, color));
            while (LIST.size() > 4) {
                LIST.remove(0);
            }
        }
        Ui.click(1.8F);
    }

    public static void render(G g, int sw, int sh) {
        long now = com.axeliscore.plat.Reloj.ms();
        synchronized (LIST) {
            LIST.removeIf(t -> now - t.born > LIFE);
            int y = 8;
            for (T t : LIST) {
                float age = (now - t.born) / 1000F;
                // entra con un pequeño rebote y sale deslizándose
                float in = Ui.pop(Math.min(1, age / 0.4F));
                float out = Ui.ease(Math.min(1, Math.max(0, (now - t.born - (LIFE - 400)) / 400F)));
                if (t.axelis) {
                    y = axelis(g, t, sw, y, Ui.ease(Math.min(1, age / 0.3F)) - out, 1 - Math.min(1, (now - t.born) / (float) LIFE));
                    continue;
                }
                int w = 170, h = 34;
                int x = sw - (int) ((w + 8) * (in - out));
                Theme th = Theme.NOCHE;
                int col = t.color | 0xFF000000;
                Ui.round(g, x + 2, y + 3, w, h, 0x66000000);
                Ui.round(g, x - 1, y - 1, w + 2, h + 2, th.border);
                Ui.fondo(g, th, x, y, w, h, 1F);
                g.fillGradient(x, y, x + w, y + h, Ui.alpha(th.bgTop, 0.55F), Ui.alpha(th.bgBottom, 0.8F));
                Ui.relieve(g, x, y, w, h, 1F);
                g.fill(x, y, x + 3, y + h, col);
                g.fill(x + 3, y, x + 4, y + h, Ui.alpha(col, 0.4F));
                // brillo que cruza al aparecer
                if (age < 0.9F) {
                    int bx = x + (int) (age / 0.9F * (w + 40)) - 20;
                    g.enableScissor(x, y, x + w, y + h);
                    for (int i = 0; i < 12; i++) {
                        g.fill(bx + i - h / 2, y + i * h / 12, bx + i + 6 - h / 2, y + (i + 1) * h / 12, Ui.alpha(0xFFFFFFFF, 0.12F));
                    }
                    g.disableScissor();
                }
                // lo que le queda (línea fina abajo)
                float queda = 1 - Math.min(1, (now - t.born) / (float) LIFE);
                g.fill(x + 4, y + h - 1, x + 4 + (int) ((w - 4) * queda), y + h, Ui.alpha(col, 0.6F));
                int tx = x + 8;
                if (!t.icon.isEmpty()) {
                    Ui.ranura(g, x + 7, y + 8, th, false);
                    g.renderItem(t.icon, x + 8, y + 9);
                    tx = x + 30;
                }
                g.drawString(Ui.font(), t.title.getString(), tx, y + 6, t.color, true);
                String body = t.text.getString();
                var lines = Ui.wrap(body, w - (tx - x) - 6);
                g.drawString(Ui.font(), lines.isEmpty() ? "" : lines.get(0), tx, y + 19, th.text, false);
                y += h + 6;
            }
        }
    }

    /** Un aviso con el estilo Axelis; devuelve la y del siguiente. {@code k}: cuánto ha entrado (0..1); {@code queda}: vida (1..0). */
    private static int axelis(G g, T t, int sw, int y, float k, float queda) {
        Axelis.entrar();
        try {
            String titulo = t.title.getString();
            int tx0 = t.icon.isEmpty() ? 20 : 28;
            int sep = 2;
            int tope = Math.max(120, Math.min(210, sw * 2 / 5));
            int w = Math.max(Math.min(150, tope), Math.min(tope, tx0 + Math.max(Axelis.anchoEtiqueta(titulo, sep), Axelis.ancho(t.text.getString())) + 10));
            if (Axelis.anchoEtiqueta(titulo, sep) > w - tx0 - 8) {
                sep = Axelis.anchoEtiqueta(titulo, 1) > w - tx0 - 8 ? 0 : 1;
            }
            int h = 30;
            int x = sw - Math.round((w + 12) * k);
            Axelis.panel(g, x, y, w, h, 0, 1F, 0.67F);
            if (t.icon.isEmpty()) {
                Axelis.diamante(g, x + 10, y + h / 2, 3, t.color, 1F);
            } else {
                g.renderItem(t.icon, x + 6, y + 7);
            }
            Axelis.etiqueta(g, titulo, x + tx0, y + 6, t.color, sep);
            Axelis.texto(g, Ui.fit(t.text.getString(), w - tx0 - 8), x + tx0, y + 17, Axelis.BLANCO);
            // lo que le queda: una raya dorada abajo que se acorta
            g.fill(x + 1, y + h - 1, x + 1 + Math.round((w - 2) * queda), y + h, t.color);
            return y + h + 10;
        } finally {
            Axelis.salir();
        }
    }
}
