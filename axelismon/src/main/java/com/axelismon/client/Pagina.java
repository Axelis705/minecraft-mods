package com.axelismon.client;

import com.axelismon.Config;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

/** La página de Axelis Studio: se abre al hacer clic en su nombre (el juego pregunta antes de abrir el navegador). */
final class Pagina {
    private Pagina() {
    }

    static boolean hay() {
        String p = Config.actual.pagina;
        return p != null && (p.startsWith("https://") || p.startsWith("http://"));
    }

    static void abrir(Screen desde) {
        Sonidos.tocar("clic", 1.1f, 0.6f);
        ConfirmLinkScreen.confirmLinkNow(desde, Config.actual.pagina.trim(), true);
    }
}
