package com.axeliscore.ui;

import com.axeliscore.plat.client.G;

import java.util.ArrayList;
import java.util.List;

/**
 * Lista con desplazamiento (rueda del mouse o arrastrando la barra). Cada fila se dibuja con {@link Row}; al hacer clic se elige.
 */
public class ListView<T> extends Widget {
    public interface Row<T> {
        void draw(G g, T item, int x, int y, int w, int h, boolean selected, boolean hovered, Theme t);
    }

    public final List<T> items = new ArrayList<>();
    /** Cuadro de información de cada fila al pasar el mouse (opcional). */
    public java.util.function.Function<T, InfoCard> cards;
    public final int rowH;
    public int selected = -1;
    private final Row<T> row;
    private final java.util.function.Consumer<T> onPick;
    private float scroll, scrollTarget;
    private boolean dragging;
    private float nacio = -1;

    public ListView(int x, int y, int w, int h, int rowH, Row<T> row, java.util.function.Consumer<T> onPick) {
        super(x, y, w, h);
        this.rowH = rowH;
        this.row = row;
        this.onPick = onPick;
    }

    private float maxScroll() {
        return Math.max(0, items.size() * rowH - h);
    }

    @Override
    protected void draw(G g, int mx, int my, Theme t) {
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
        scroll += (scrollTarget - scroll) * 0.35F;
        if (t.axelis) {
            drawAxelis(g, mx, my, t);
            return;
        }
        Ui.inset(g, x, y, w, h, t);
        boolean bar = maxScroll() > 0;
        int iw = w - (bar ? 6 : 0);
        g.enableScissor(x + 1, y + 1, x + iw - 1, y + h - 1);
        int first = (int) (scroll / rowH);
        if (nacio < 0) {
            nacio = Ui.tiempo();
        }
        float edad = Ui.tiempo() - nacio;
        for (int i = first; i < items.size(); i++) {
            int ry = y + i * rowH - (int) scroll;
            // al aparecer, cada renglón entra deslizándose un poco después del anterior
            float k = Ui.ease(Math.min(1, Math.max(0, (edad - (i - first) * 0.03F) / 0.18F)));
            int ox = Math.round((1 - k) * 10);
            if (ry > y + h) {
                break;
            }
            boolean hov = inside(mx, my) && mx < x + iw && my >= ry && my < ry + rowH;
            if (i % 2 == 1) {
                g.fill(x + 1, ry, x + iw - 1, ry + rowH, Ui.alpha(0xFFFFFFFF, 0.03F));
            }
            if (i == selected) {
                g.fill(x + 1, ry, x + iw - 1, ry + rowH, Ui.alpha(t.accent, 0.22F));
                g.fill(x + 1, ry, x + 3, ry + rowH, t.accent);
            } else if (hov) {
                g.fill(x + 1, ry, x + iw - 1, ry + rowH, Ui.alpha(0xFFFFFFFF, 0.07F));
            }
            row.draw(g, items.get(i), x + 4 + ox, ry, iw - 8 - ox, rowH, i == selected, hov, t);
        }
        g.disableScissor();
        if (bar) {
            float frac = h / (float) (items.size() * rowH);
            int bh = Math.max(12, (int) (h * frac));
            int by = y + (int) ((h - bh) * (scroll / maxScroll()));
            g.fill(x + w - 6, y + 1, x + w - 1, y + h - 1, Ui.alpha(0xFF000000, 0.35F));
            Ui.boton(g, x + w - 6, by, 6, bh, dragging ? 1F : 0F, false, true, t);
        }
    }

    /** Dónde va el diamante que marca la fila elegida (se desliza de una fila a otra). */
    private float cursorY = -1;

    /** Estilo Axelis: sin caja; la fila elegida se aclara y un diamante en la orilla izquierda la señala. */
    private void drawAxelis(G g, int mx, int my, Theme t) {
        boolean bar = maxScroll() > 0;
        int iw = w - (bar ? 6 : 0);
        g.enableScissor(x, y, x + iw, y + h);
        int first = (int) (scroll / rowH);
        if (nacio < 0) {
            nacio = Ui.tiempo();
        }
        float edad = Ui.tiempo() - nacio;
        for (int i = first; i < items.size(); i++) {
            int ry = y + i * rowH - (int) scroll;
            if (ry > y + h) {
                break;
            }
            float k = Ui.ease(Math.min(1, Math.max(0, (edad - (i - first) * 0.03F) / 0.18F)));
            int ox = Math.round((1 - k) * 10);
            boolean hov = inside(mx, my) && mx < x + iw && my >= ry && my < ry + rowH;
            if (i == selected) {
                g.fill(x + 1, ry, x + iw, ry + rowH, Ui.alpha(Axelis.BLANCO, 0.10F));
                g.fill(x + 1, ry, x + iw, ry + 1, Ui.alpha(Axelis.BLANCO, 0.14F));
                g.fill(x + 1, ry + rowH - 1, x + iw, ry + rowH, Ui.alpha(Axelis.BLANCO, 0.14F));
            } else if (hov) {
                g.fill(x + 1, ry, x + iw, ry + rowH, Ui.alpha(Axelis.BLANCO, 0.05F));
            }
            row.draw(g, items.get(i), x + 8 + ox, ry, iw - 12 - ox, rowH, i == selected, hov, t);
        }
        g.disableScissor();
        if (selected >= 0) {
            float target = y + selected * rowH - scroll + rowH / 2F;
            cursorY = cursorY < 0 ? target : cursorY + (target - cursorY) * 0.35F;
            if (cursorY > y + 3 && cursorY < y + h - 3) {
                Axelis.diamante(g, x, Math.round(cursorY), 3, t.accent, 1F);
            }
        }
        if (bar) {
            float frac = h / (float) (items.size() * rowH);
            int bh = Math.max(12, (int) (h * frac));
            int by = y + (int) ((h - bh) * (scroll / maxScroll()));
            g.fill(x + w - 3, y, x + w - 1, y + h, Ui.alpha(Axelis.BLANCO, 0.10F));
            g.fill(x + w - 3, by, x + w - 1, by + bh, Ui.alpha(Axelis.BLANCO, dragging ? 0.9F : 0.55F));
        }
    }

    @Override
    public boolean scroll(double mx, double my, double delta) {
        if (!inside(mx, my)) {
            return false;
        }
        scrollTarget -= (float) delta * rowH * 1.5F;
        return true;
    }

    @Override
    public boolean click(double mx, double my, int button) {
        if (button != 0 || !inside(mx, my)) {
            return false;
        }
        if (maxScroll() > 0 && mx >= x + w - 6) {
            dragging = true;
            drag(mx, my, button);
            return true;
        }
        int i = (int) ((my - y + scroll) / rowH);
        if (i >= 0 && i < items.size()) {
            selected = i;
            Ui.click(1.4F);
            if (onPick != null) {
                onPick.accept(items.get(i));
            }
        }
        return true;
    }

    @Override
    public boolean drag(double mx, double my, int button) {
        if (!dragging) {
            return false;
        }
        float f = (float) ((my - y) / h);
        scrollTarget = scroll = Math.max(0, Math.min(maxScroll(), f * maxScroll()));
        return true;
    }

    @Override
    public boolean release(double mx, double my, int button) {
        boolean d = dragging;
        dragging = false;
        return d;
    }

    private int rowAt(double mx, double my) {
        if (!inside(mx, my)) {
            return -1;
        }
        int i = (int) Math.floor((my - y + scroll) / rowH);
        return i >= 0 && i < items.size() ? i : -1;
    }

    @Override
    public InfoCard card(double mx, double my) {
        int i = rowAt(mx, my);
        return i >= 0 && cards != null ? cards.apply(items.get(i)) : null;
    }

    @Override
    public Object hoverKey(double mx, double my) {
        int i = rowAt(mx, my);
        return i >= 0 ? items.get(i) : this;
    }
}
