package com.axeliscore.rendimiento.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;

/** (Cliente) Los cuadros por segundo, siempre a la vista en la esquina de abajo a la izquierda (se prende en F8). */
public final class MostrarFps {
    private static Boolean prendido;

    private MostrarFps() {
    }

    public static boolean prendido() {
        if (prendido == null) {
            prendido = Config.of(AxelisCore.MODID).bool("mostrar_fps", false, "Mostrar siempre los cuadros por segundo, abajo a la izquierda");
        }
        return prendido;
    }

    public static void prender(boolean v) {
        prendido = v;
        Config.of(AxelisCore.MODID).set("mostrar_fps", v);
    }

    /** (Core) En la capa de la interfaz. El chat queda más arriba: no se enciman. */
    public static void dibujar(G g, int w, int h) {
        if (!prendido()) {
            return;
        }
        int fps = RendimientoCliente.fps();
        String s = fps + " FPS";
        int x = 4, y = h - 13;
        g.fill(x - 2, y - 2, x + Ui.font().width(s) + 3, y + 10, 0x70000000);
        g.drawString(Ui.font(), s, x, y, fps >= 60 ? 0xFF7CE38B : fps >= 30 ? 0xFFFFD866 : 0xFFFF6B6B, true);
    }
}
