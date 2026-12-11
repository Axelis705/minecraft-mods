package com.dulcessuenos.client;

import com.dulcessuenos.Config;
import com.dulcessuenos.plat.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Contar ovejas: mientras estás acostado, una ovejita tras otra salta una cerca abajo de la pantalla y se van contando ("1 oveja",
 * "2 ovejas"...). En un servidor, mientras esperas a que los demás se duerman, puedes contar cuantas quieras.
 */
public final class Ovejas {
    private static final ResourceLocation OVEJA = Ids.rl("dulces_suenos", "textures/gui/oveja.png");
    private static final ResourceLocation CERCA = Ids.rl("dulces_suenos", "textures/gui/cerca.png");
    /** Cuánto tarda cada oveja en cruzar (ms). */
    static final long VUELTA = 2400;
    private static long desde;
    private static int contadas, ultimaVuelta = -1;
    /** Para la prueba con fotos: se ven aunque no estés acostado. */
    static boolean forzado;

    private Ovejas() {
    }

    public static int contadas() {
        return contadas;
    }

    static void render(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        boolean dormido = mc.player != null && mc.player.isSleeping();
        if (!Config.ovejas || (!dormido && !forzado)) {
            desde = 0;
            return;
        }
        long ahora = System.currentTimeMillis();
        if (desde == 0) {
            desde = ahora;
            contadas = 0;
            ultimaVuelta = -1;
        }
        long t = ahora - desde;
        float aparecer = Math.min(1F, t / 600F);
        int alfa = (int) (aparecer * 255) << 24;
        int cx = w / 2, base = h / 2 + 34;
        // la cerca en medio
        g.blitTint(CERCA, cx - 16, base - 24, 32, 24, 0, 0, 32, 24, 32, 24, alfa | 0xFFFFFF);
        // la oveja: entra por la izquierda, salta la cerca y sale por la derecha
        int vuelta = (int) (t / VUELTA);
        double fr = (t % VUELTA) / (double) VUELTA;
        double x = cx - 95 + fr * 190;
        double salto = 0;
        double ini = cx - 46, fin = cx + 14;
        if (x > ini && x < fin) {
            double s = (x - ini) / (fin - ini);
            salto = Math.sin(Math.PI * s) * 26;
        }
        if (fr > 0.5 && vuelta != ultimaVuelta) {
            ultimaVuelta = vuelta;
            contadas++;
            if (contadas % 3 == 1 && mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SHEEP_AMBIENT, 1.35F, 0.12F));
            }
        }
        boolean enElAire = salto > 1;
        int cuadro = enElAire ? 2 : (int) ((t / 140) % 2);
        float borde = (float) Math.min(1.0, Math.min(fr / 0.12, (1 - fr) / 0.12));
        int a2 = (int) (Math.min(aparecer, borde) * 255) << 24;
        g.blitTint(OVEJA, (int) x - 16, base - 22 - (int) salto, 32, 24, cuadro * 32, 0, 32, 24, 96, 24, a2 | 0xFFFFFF);
        if (contadas > 0) {
            Component txt = contadas == 1 ? Component.translatable("dulces_suenos.ovejas.una")
                    : Component.translatable("dulces_suenos.ovejas.muchas", contadas);
            g.drawCenteredString(mc.font, txt, cx, base + 6, alfa | 0xE8E8FF);
        }
        // "Zzz" que suben
        for (int i = 0; i < 3; i++) {
            long tz = (t + i * 700) % 2100;
            int zy = (int) (tz / 2100.0 * 18);
            int za = (int) ((1 - tz / 2100.0) * aparecer * 255) << 24;
            g.drawString(mc.font, "z", cx + 26 + i * 5, base - 40 - zy - i * 4, za | 0xCFD8FF, false);
        }
    }
}
