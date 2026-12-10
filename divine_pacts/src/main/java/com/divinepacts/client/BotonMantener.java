package com.divinepacts.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Button;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;

/**
 * Un botón que hay que mantener presionado un rato para que haga efecto (así no se aprieta sin querer): mientras se mantiene se va
 * llenando; si se suelta o el cursor se sale, se cancela. Cuando se llena queda {@link #completo} y la pantalla lo ejecuta en su
 * siguiente tick (no mientras se dibuja).
 */
public class BotonMantener extends Button {
    private final int ms;
    private final int color;
    /** Cuándo empezó a mantenerse (0 = no se está manteniendo). */
    private long desde;
    /** Se llenó: la pantalla tiene que ejecutar {@link #onClick} y apagarlo. */
    public boolean completo;

    public BotonMantener(int x, int y, int w, int h, String label, int ms, int color, Runnable alCompletar) {
        super(x, y, w, h, label, alCompletar);
        this.ms = ms;
        this.color = color;
    }

    /** Cuánto lleva lleno, de 0 a 1. */
    public float avance() {
        return desde == 0 ? 0F : Math.min(1F, (System.currentTimeMillis() - desde) / (float) ms);
    }

    @Override
    protected void draw(G g, int mx, int my, Theme t) {
        boolean manteniendo = desde != 0;
        if (manteniendo && !inside(mx, my)) {
            desde = 0;
            manteniendo = false;
        }
        Ui.button(g, x, y, w, h, label, hover, manteniendo, enabled, t, principal);
        if (manteniendo) {
            float a = avance();
            int hasta = x + Math.round(w * a);
            g.fill(x, y, hasta, y + h, Ui.alpha(0xFFFFFFFF, 0.28F));
            g.fill(x, y + h - 2, hasta, y + h, color);
            if (a >= 1F) {
                desde = 0;
                completo = true;
            }
        }
    }

    @Override
    public boolean click(double mx, double my, int button) {
        if (button == 0 && enabled && inside(mx, my)) {
            desde = System.currentTimeMillis();
            PactoScreen.suena("divine_pacts:ui.azar", 0.8F, 0.8F);
            return true;
        }
        return false;
    }

    @Override
    public boolean release(double mx, double my, int button) {
        boolean era = desde != 0;
        desde = 0;
        return era;
    }
}
