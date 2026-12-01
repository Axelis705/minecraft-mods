package com.axeliscore.juego.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * (Cliente) Al compás: llegan golpes por un carril hacia un círculo; hay que apretar Espacio (o clic) justo cuando lo tocan. Lleva un
 * metrónomo suave. Apretar fuera de tiempo también cuenta en contra. Cada golpe avisa al mod ("perfecto", "bien" o "fallo") para que se
 * vea en el mundo (pisar uvas, agitar la coctelera...).
 * <pre>
 * new Ritmo().bpm(104).golpes(12).ventanas(0.06F, 0.14F)
 * </pre>
 */
public class Ritmo extends Minijuego {
    private float bpm = 100;
    private int golpes = 12;
    private float vPerfecta = 0.06F, vBien = 0.14F;
    /** Patrón de golpes en tiempos (1 = cada tiempo, 0.5 = cada medio tiempo); se repite. */
    private float[] patron = {1};
    private float[] tiempos;
    private int[] estado;
    private int fuera;
    private int siguienteMetro;
    private float ultimoGolpeT = -9;

    public Ritmo() {
        ayuda = Component.translatable("axelis_core.juego.ayuda.ritmo");
    }

    public Ritmo bpm(float b) {
        bpm = Math.max(40, Math.min(220, b));
        return this;
    }

    public Ritmo golpes(int n) {
        golpes = Math.max(2, n);
        return this;
    }

    /** Ventanas de tiempo (segundos, para cada lado) del golpe perfecto y del bueno. */
    public Ritmo ventanas(float perfecta, float bien) {
        vPerfecta = perfecta;
        vBien = Math.max(perfecta, bien);
        return this;
    }

    /** Patrón de separación entre golpes en tiempos del compás (por ejemplo {1, 1, 0.5, 0.5, 1}). */
    public Ritmo patron(float... p) {
        if (p != null && p.length > 0) {
            patron = p.clone();
        }
        return this;
    }

    private float pulso() {
        return 60F / bpm;
    }

    private void preparar() {
        if (tiempos != null) {
            return;
        }
        tiempos = new float[golpes];
        estado = new int[golpes];
        float tt = pulso() * 2;
        for (int k = 0; k < golpes; k++) {
            tiempos[k] = tt;
            tt += patron[k % patron.length] * pulso();
        }
    }

    @Override
    protected void avanzar(float t) {
        preparar();
        // metrónomo
        int b = (int) (t / pulso());
        if (b >= siguienteMetro && t < tiempos[golpes - 1] + 0.3F) {
            siguienteMetro = b + 1;
            sonar(SoundEvents.NOTE_BLOCK_HAT.value(), b % 4 == 0 ? 1.4F : 1.0F, 0.35F);
        }
        if (demo) {
            for (int k = 0; k < golpes; k++) {
                if (estado[k] == 0 && t >= tiempos[k]) {
                    accion(ESPACIO, false);
                    break;
                }
            }
        }
        boolean quedan = false;
        for (int k = 0; k < golpes; k++) {
            if (estado[k] == 0 && t > tiempos[k] + vBien) {
                estado[k] = 3;
                calificar("fallo", k, 0, -3);
            }
            if (estado[k] == 0) {
                quedan = true;
            }
        }
        if (!quedan) {
            float s = 0;
            for (int k = 0; k < golpes; k++) {
                s += estado[k] == 1 ? 1 : estado[k] == 2 ? 0.6F : 0;
            }
            terminar(Math.max(0, s / golpes - fuera * 0.04F));
        }
    }

    @Override
    protected void accion(int tecla, boolean soltar) {
        preparar();
        if (soltar || (tecla != ESPACIO && tecla != CLIC)) {
            return;
        }
        float t = t();
        ultimoGolpeT = t;
        int mejor = -1;
        float md = 99;
        for (int k = 0; k < golpes; k++) {
            if (estado[k] == 0) {
                float d = Math.abs(t - tiempos[k]);
                if (d < md) {
                    md = d;
                    mejor = k;
                }
            }
        }
        if (mejor < 0 || md > vBien) {
            fuera++;
            pop(Component.translatable("axelis_core.juego.fuera").getString(), 0xFFFFA060, 0.9F);
            sonar(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.7F, 0.5F);
            evento(new Evento("fuera", -1, 0, tecla));
            return;
        }
        if (md <= vPerfecta) {
            estado[mejor] = 1;
            calificar("perfecto", mejor, 1, tecla);
        } else {
            estado[mejor] = 2;
            calificar("bien", mejor, 1 - (md - vPerfecta) / Math.max(0.001F, vBien - vPerfecta) * 0.5F, tecla);
        }
    }

    @Override
    protected float avance() {
        if (tiempos == null) {
            return 0;
        }
        int n = 0;
        for (int e : estado) {
            n += e != 0 ? 1 : 0;
        }
        return n / (float) golpes;
    }

    @Override
    protected void dibujarJuego(G g, float t, int x, int y, int w, int h) {
        preparar();
        int cy = y + h / 2 - 3;
        int hitX = x + 34;
        float pxPorSeg = 90;
        // carril
        Ui.round(g, x + 2, cy - 12, w - 4, 24, 0xAA140C06);
        g.fill(x + 4, cy - 1, x + w - 4, cy + 1, 0x33FFFFFF);
        // líneas de cada tiempo
        float p = pulso();
        int b0 = (int) Math.floor(t / p) - 1;
        for (int b = b0; b < b0 + 12; b++) {
            float bt = b * p;
            int lx = hitX + (int) ((bt - t) * pxPorSeg);
            if (lx > x + 4 && lx < x + w - 4) {
                g.fill(lx, cy - 10, lx + 1, cy + 10, b % 4 == 0 ? 0x44FFFFFF : 0x22FFFFFF);
            }
        }
        // el círculo donde se golpea (late con el compás)
        float lat = 1 - ((t % p + p) % p) / p;
        int r = 9 + (int) (lat * 2);
        anillo(g, hitX, cy, r, Ui.mix(tema.accent, 0xFFFFFFFF, lat * 0.6F));
        if (t - ultimoGolpeT < 0.15F) {
            anillo(g, hitX, cy, r + 4, Ui.alpha(0xFFFFFFFF, 1 - (t - ultimoGolpeT) / 0.15F));
        }
        // los golpes que vienen
        for (int k = golpes - 1; k >= 0; k--) {
            float dt = tiempos[k] - t;
            int gx = hitX + (int) (dt * pxPorSeg);
            if (gx > x + w + 10) {
                continue;
            }
            if (estado[k] == 0) {
                if (gx < x - 10) {
                    continue;
                }
                int c = 0xFFFFC34D;
                Ui.round(g, gx - 6, cy - 6, 12, 12, 0xFF2A1406);
                Ui.round(g, gx - 5, cy - 5, 10, 10, c);
                g.fill(gx - 3, cy - 4, gx + 2, cy - 3, 0x88FFFFFF);
            } else {
                // golpe ya calificado: se infla y se desvanece en el círculo
                float e = Math.min(1, (t - tiempos[k]) / 0.35F + 0.3F);
                if (e < 1 && estado[k] != 3) {
                    int c = estado[k] == 1 ? 0xFFFFE070 : 0xFF8EF08A;
                    anillo(g, hitX, cy, 6 + (int) (e * 12), Ui.alpha(c, 1 - e));
                }
            }
        }
        // marcador abajo
        String s = perfectos + " ★  " + buenos + " ✓  " + fallos + " ✗";
        g.drawString(Ui.font(), s, x + w - Ui.font().width(s) - 4, y + h - 9, 0xCCFFFFFF, true);
    }

    private static void anillo(G g, int cx, int cy, int r, int c) {
        for (int a = 0; a < 32; a++) {
            double an = a / 32.0 * Math.PI * 2;
            int px = cx + (int) Math.round(Math.cos(an) * r), py = cy + (int) Math.round(Math.sin(an) * r);
            g.fill(px, py, px + 2, py + 2, c);
        }
    }
}
