package com.campanero.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Su barra: un reloj de bronce (retratado en Blender) con dos brazos. Los brazos son la vida de ESTA fase, y se vacían de las puntas hacia el
 * centro; al cambiar de fase se vuelven a llenar. El reloj del centro marca la hora de la pelea: a las doce, cuidado.
 */
final class Barra {
    private static final ResourceLocation MARCO = new ResourceLocation(CampaneroMod.MODID, "textures/gui/marco.png"), ESFERA = new ResourceLocation(CampaneroMod.MODID, "textures/gui/esfera.png"),
            AGUJA = new ResourceLocation(CampaneroMod.MODID, "textures/gui/aguja.png");
    /** Colores de la vida por fase: {claro, medio, oscuro}. */
    private static final int[][] VIDA = {{0xFFFFF0BE, 0xFFF2B23C, 0xFF8A4A10}, {0xFFFFE2A6, 0xFFF08A2C, 0xFF7E2C0C}, {0xFFFFC9A0, 0xFFE8442A, 0xFF6A0E12}};
    private static int de = -1, fase;
    private static float vista, atras, espera, edad, hora, golpe, llena;
    private static long antes;
    /** (Grabaciones) La barra sola, sin jefe: cuánta vida, qué fase y qué hora. Ocupa {@code ancho} pixeles y va al centro de la pantalla. */
    static final class Ficha {
        float vida = 1;
        int fase, hora = 5, ancho;
    }

    static Ficha ficha;

    private Barra() {
    }

    static void dibujar(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || Cinta.activa() && ficha == null) {
            return;
        }
        Campanero j = null;
        if (ficha == null) for (Campanero c : mc.level.getEntitiesOfClass(Campanero.class, mc.player.getBoundingBox().inflate(72))) {
            if (!c.dormido() && c.deathTime < 30 && (j == null || c.distanceToSqr(mc.player) < j.distanceToSqr(mc.player))) {
                j = c;
            }
        }
        long ahora = com.axeliscore.plat.Reloj.nanos();
        float dt = Mth.clamp((ahora - antes) / 1.0E9F, 0, 0.1F);
        antes = ahora;
        if (j == null && ficha == null) {
            de = -1;
            return;
        }
        float v = ficha != null ? ficha.vida : j.deathTime > 0 ? 0 : j.vidaDeFase();
        int id = ficha != null ? -2 : j.getId(), fa = ficha != null ? ficha.fase : j.fase(), ho = ficha != null ? ficha.hora : j.hora(), muere = ficha != null ? 0 : j.deathTime;
        boolean entra = ficha == null && j.entrando();
        if (de != id) {
            de = id;
            fase = fa;
            vista = atras = 0;
            edad = 0;
            llena = 1;
            hora = ho;
            if (ficha != null) {
                // ya estaba ahí, llena
                vista = atras = v;
                edad = 9;
                llena = 0;
            }
        }
        edad += dt;
        if (fase != fa) {
            fase = fa;
            llena = 1;
            vista = atras = 0;
        }
        if (llena > 0) {
            // entra a una fase: se llena desde el centro
            llena -= dt / (entra ? 2.2F : ficha != null ? 0.85F : 1.1F);
            vista = atras = v * Ui.ease(Mth.clamp(1 - llena, 0, 1));
        } else {
            if (v < vista - 0.0008F) {
                espera = ficha != null ? 0 : 0.5F;
                golpe = Math.min(1, golpe + 0.35F);
            }
            vista += (v - vista) * Math.min(1, dt * 16);
            if (atras < vista) {
                atras = vista;
            }
            espera -= dt;
            if (espera < 0) {
                atras += (vista - atras) * Math.min(1, dt * (ficha != null ? 11 : 3.4F));
            }
        }
        golpe = Math.max(0, golpe - dt * 3.5F);
        hora += (ho - hora) * Math.min(1, dt * (ho < hora ? 5 : 9));
        float a = Ui.ease(Mth.clamp(edad / 0.5F, 0, 1)) * (muere > 0 ? Mth.clamp(1 - muere / 24F, 0, 1) : 1);
        if (a < 0.02F) {
            return;
        }

        if (ficha != null) {
            // la misma barra, del ancho que se pida y justo en medio
            float gs = (float) mc.getWindow().getGuiScale(), k = ficha.ancho / (300F * gs);
            g.push();
            g.translate(w / 2F, h / 2F, 0);
            g.scale(k, k, 1);
            g.translate(-150, -27, 0);
            w = 300;
        }
        int an = ficha != null ? 300 : Math.min(330, Math.max(210, w * 46 / 100)), al = Math.round(an / 6F), x0 = (w - an) / 2, y0 = 2 + Math.round((1 - a) * -14);
        float u = an / 300F, cx = w / 2F, cy = y0 + al / 2F;                                       // u: una unidad del marco
        g.push();
        g.translate(cx, cy, 0);
        // los canales: fondo, lo recién perdido, la vida
        float in = 15.5F * u, fin = 117.5F * u, m = 3.9F * u;
        int[] c = VIDA[Mth.clamp(fase, 0, 2)];
        float late = entra ? 0.5F + 0.5F * Mth.sin(edad * 11) : golpe;
        for (int s = -1; s <= 1; s += 2) {
            tramo(g, s, in, fin, -m, m, Ui.alpha(0xFF07060C, 0.88F * a));
            float q = in + (fin - in) * atras, p = in + (fin - in) * vista;
            tramo(g, s, in, q, -m, m, Ui.alpha(0xFFFFF6DC, 0.85F * a));
            if (p > in + 0.2F) {
                tramo(g, s, in, p, -m, -m * 0.35F, Ui.alpha(Ui.mix(c[0], 0xFFFFFFFF, late * 0.7F), a));
                tramo(g, s, in, p, -m * 0.35F, m * 0.35F, Ui.alpha(Ui.mix(c[1], 0xFFFFFFFF, late * 0.6F), a));
                tramo(g, s, in, p, m * 0.35F, m, Ui.alpha(Ui.mix(c[2], c[1], late * 0.6F), a));
                // un brillo que corre hacia la punta
                float b = in + ((edad * 46 * u) % (fin - in)), bw = 5 * u;
                if (b < p) {
                    tramo(g, s, b, Math.min(p, b + bw), -m, m, Ui.alpha(0xFFFFFFFF, 0.20F * a));
                }
                tramo(g, s, Math.max(in, p - 1.1F * u), p, -m, m, Ui.alpha(0xFFFFFFFF, 0.9F * a));
            }
        }
        g.pop();
        // el reloj del centro
        float r = 13.2F * u;
        boolean doce = ho >= 11;
        pintar(g, ESFERA, cx - r, cy - r, r * 2, r * 2, 192, 192, Ui.alpha(doce ? Ui.mix(0xFFFFFFFF, 0xFFFF7A5A, 0.5F + 0.5F * Mth.sin(edad * 9)) : 0xFFFFFFFF, a));
        g.push();
        g.translate(cx, cy, 0);
        g.rotate((float) Math.toRadians(hora * 30));
        pintar(g, AGUJA, -1.5F * u, -10.5F * u, 3F * u, 12F * u, 24, 96, Ui.alpha(0xFFFFFFFF, a));
        g.pop();
        pintar(g, MARCO, x0, y0, an, al, 1200, 200, Ui.alpha(0xFFFFFFFF, a));
        // en las doce: las campanas de cristal que faltan
        int q = ficha != null ? 0 : j.quedan();
        if (q > 0) {
            String tx = Component.translatable("campanero.ultima.quedan", q).getString();
            int an2 = Minecraft.getInstance().font.width(tx) / 2 + 6, ty = Math.round(cy + 31F * u);
            g.fill(w / 2 - an2, ty - 3, w / 2 + an2, ty + 11, Ui.alpha(0xFF05060E, 0.62F * a));
            Axelis.textoCentro(g, tx, w / 2, Math.round(cy + 31F * u), Ui.alpha(Ui.mix(0xFFBFE8FF, 0xFFFFFFFF, 0.5F + 0.5F * Mth.sin(edad * 8)), a));
        }
        // las fases: una gema cada una
        int gy = Math.round(cy + 24.5F * u);
        for (int i = 0; i < 3; i++) {
            int gx = Math.round(cx + (i - 1) * 9);
            if (i < fase) {
                Axelis.diamanteHueco(g, gx, gy, 1, Axelis.TENUE, a);
            } else {
                Axelis.diamante(g, gx, gy, i == fase ? 2 : 1, i == fase ? VIDA[i][1] : Axelis.ORO, a);
            }
        }
        if (ficha != null) {
            g.pop();
        }
    }

    private static void tramo(G g, int s, float a, float b, float y0, float y1, int col) {
        // en medios pixeles: la barra se mueve suave
        g.push();
        g.scale(0.25F, 0.25F, 1);
        int x0 = Math.round((s > 0 ? a : -b) * 4), x1 = Math.round((s > 0 ? b : -a) * 4);
        if (x1 > x0) {
            g.fill(x0, Math.round(y0 * 4), x1, Math.round(y1 * 4), col);
        }
        g.pop();
    }

    private static void pintar(G g, ResourceLocation t, float x, float y, float w, float h, int tw, int th, int argb) {
        g.push();
        g.translate(x, y, 0);
        g.scale(w / tw, h / th, 1);
        Minecraft.getInstance().getTextureManager().getTexture(t).setFilter(true, false);
        g.blitTint(t, 0, 0, tw, th, 0, 0, tw, th, tw, th, argb);
        g.pop();
    }
}
