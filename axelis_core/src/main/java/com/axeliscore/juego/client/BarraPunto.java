package com.axeliscore.juego.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * (Cliente) Parar en la zona: una marca va y viene sobre una barra; con Espacio (o clic) se detiene. En la franja dorada es perfecto, en la
 * verde es bien y afuera es fallo. Varios intentos, cada uno con la zona en otro lugar y un poco más rápido.
 * <pre>
 * new BarraPunto().intentos(3).velocidad(1.1F).zonas(0.20F, 0.06F)
 * </pre>
 */
public class BarraPunto extends Minijuego {
    private int intentos = 3;
    private float velocidad = 1.1F;
    private float zonaBien = 0.20F, zonaPerfecta = 0.06F;
    private float subir = 0.12F;
    private final java.util.Random azar = new java.util.Random();
    private float[] centros;
    private float[] notas;
    private int i;
    private float fase;
    private float ultimoT;
    /** Dónde se paró la marca la última vez (se queda quieta un momento) y cuándo. */
    private float parada = -1;
    private float paradaT;
    private float inicioIntento;

    public BarraPunto() {
        ayuda = Component.translatable("axelis_core.juego.ayuda.barra");
    }

    public BarraPunto intentos(int n) {
        intentos = Math.max(1, n);
        return this;
    }

    /** Pasadas de lado a lado por segundo (sube un poco en cada intento). */
    public BarraPunto velocidad(float v) {
        velocidad = v;
        return this;
    }

    /** Ancho de la zona buena y de la perfecta (0..1 de la barra). Una zona más ancha es más fácil. */
    public BarraPunto zonas(float bien, float perfecta) {
        zonaBien = Math.max(0.04F, Math.min(0.6F, bien));
        zonaPerfecta = Math.max(0.015F, Math.min(zonaBien, perfecta));
        return this;
    }

    /** Cuánto más rápido va cada intento (0.12 = 12 % más). */
    public BarraPunto aumento(float f) {
        subir = f;
        return this;
    }

    public BarraPunto semilla(long s) {
        azar.setSeed(s);
        return this;
    }

    private void preparar() {
        if (centros != null) {
            return;
        }
        centros = new float[intentos];
        notas = new float[intentos];
        for (int k = 0; k < intentos; k++) {
            centros[k] = zonaBien / 2 + 0.05F + azar.nextFloat() * (0.9F - zonaBien);
            notas[k] = -1;
        }
    }

    private float marca() {
        // de 0 a 1 y de regreso, con la velocidad del intento
        return (float) (0.5 - 0.5 * Math.cos(fase * Math.PI));
    }

    @Override
    protected void avanzar(float t) {
        preparar();
        float dt = Math.max(0, Math.min(0.1F, t - ultimoT));
        ultimoT = t;
        if (i >= intentos) {
            return;
        }
        if (parada >= 0) {
            if (t - paradaT > 0.45F) {
                parada = -1;
                i++;
                inicioIntento = t;
                if (i >= intentos) {
                    float s = 0;
                    for (float n : notas) {
                        s += Math.max(0, n);
                    }
                    terminar(s / intentos);
                }
            }
            return;
        }
        fase += dt * velocidad * (1 + subir * i);
        if (demo && Math.abs(marca() - centros[i]) <= zonaPerfecta * 0.4F) {
            parar(marca(), t, ESPACIO);
            return;
        }
        // si no aprieta en 7 segundos, el intento se pierde
        if (t - inicioIntento > 7) {
            parar(marca(), t, -3);
        }
    }

    private void parar(float x, float t, int tecla) {
        float d = Math.abs(x - centros[i]);
        float nota;
        String tipo;
        if (d <= zonaPerfecta / 2) {
            nota = 1;
            tipo = "perfecto";
        } else if (d <= zonaBien / 2) {
            nota = 0.55F + 0.35F * (1 - (d - zonaPerfecta / 2) / Math.max(0.001F, zonaBien / 2 - zonaPerfecta / 2));
            tipo = "bien";
        } else {
            nota = Math.max(0, 0.25F - (d - zonaBien / 2));
            tipo = "fallo";
        }
        notas[i] = nota;
        parada = x;
        paradaT = t;
        calificar(tipo, i, nota, tecla);
    }

    @Override
    protected void accion(int tecla, boolean soltar) {
        preparar();
        if (soltar || i >= intentos || parada >= 0 || (tecla != ESPACIO && tecla != CLIC && tecla != TECLA_E)) {
            return;
        }
        sonar(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F);
        parar(marca(), t(), tecla);
    }

    @Override
    protected float avance() {
        return intentos == 0 ? 1 : (float) Math.min(i, intentos) / intentos;
    }

    @Override
    protected void dibujarJuego(G g, float t, int x, int y, int w, int h) {
        preparar();
        int k = Math.min(i, intentos - 1);
        int bx = x + 6, bw = w - 12, by = y + h / 2 - 7, bh = 14;
        if (tema != null && tema.axelis) {
            dibujarAxelis(g, t, x, y, w, h, k);
            return;
        }
        // fondo de la barra: rojo en las orillas que pasa a ámbar
        Ui.round(g, bx - 2, by - 2, bw + 4, bh + 4, 0xFF140C06);
        for (int s = 0; s < bw; s += 2) {
            float f = s / (float) bw;
            float lejos = Math.abs(f - centros[k]);
            int c = Ui.mix(0xFF7A2A1E, 0xFFB8862E, Math.max(0, 1 - lejos * 2.2F));
            g.fill(bx + s, by, bx + s + 2, by + bh, c);
        }
        // zona buena y perfecta (laten un poco)
        float lat = 0.85F + 0.15F * (float) Math.sin(t * 6);
        int zb0 = bx + (int) ((centros[k] - zonaBien / 2) * bw), zb1 = bx + (int) ((centros[k] + zonaBien / 2) * bw);
        g.fillGradient(zb0, by, zb1, by + bh, Ui.alpha(0xFF6FE06A, lat), 0xFF2F9A3A);
        int zp0 = bx + (int) ((centros[k] - zonaPerfecta / 2) * bw), zp1 = Math.max(zp0 + 2, bx + (int) ((centros[k] + zonaPerfecta / 2) * bw));
        g.fillGradient(zp0, by - 1, zp1, by + bh + 1, 0xFFFFF0A0, 0xFFE0A020);
        // brillo arriba y marcas cada 10 %
        g.fill(bx, by, bx + bw, by + 1, 0x44FFFFFF);
        for (int m = 1; m < 10; m++) {
            g.fill(bx + bw * m / 10, by + bh - 3, bx + bw * m / 10 + 1, by + bh, 0x55000000);
        }
        // la marca: un triángulo arriba, una línea y otro abajo
        float mx = parada >= 0 ? parada : marca();
        int cx = bx + (int) (mx * bw);
        int col = parada >= 0 ? (notas[Math.min(i, intentos - 1)] >= 1 ? 0xFFFFE070 : notas[Math.min(i, intentos - 1)] >= 0.5F ? 0xFF9CFF90 : 0xFFFF7060)
                : 0xFFFFFFFF;
        g.fill(cx - 1, by - 4, cx + 1, by + bh + 4, col);
        for (int a = 0; a < 4; a++) {
            g.fill(cx - a, by - 5 - a, cx + a + 1, by - 4 - a, col);
            g.fill(cx - a, by + bh + 4 + a, cx + a + 1, by + bh + 5 + a, col);
        }
        // estela de la marca
        if (parada < 0) {
            for (int e = 1; e <= 4; e++) {
                float pf = (float) (0.5 - 0.5 * Math.cos((fase - e * 0.02F * velocidad) * Math.PI));
                int ex = bx + (int) (pf * bw);
                g.fill(ex, by + 2, ex + 1, by + bh - 2, Ui.alpha(0xFFFFFFFF, 0.35F - e * 0.07F));
            }
        }
        // los intentos: puntitos abajo
        int dots = intentos;
        int dx = x + w / 2 - dots * 7 + 3;
        for (int d = 0; d < dots; d++) {
            int c = d < i || (d == i && parada >= 0) ? (notas[d] >= 1 ? 0xFFFFD35A : notas[d] >= 0.5F ? 0xFF7FE07A : 0xFFE05A4A) : d == i ? tema.accent
                    : 0xFF4A3A2A;
            Ui.round(g, dx + d * 14, y + h - 9, 8, 6, c);
        }
    }

    /** Lo mismo con el estilo Axelis: carril de cristal oscuro, zona buena en verde suave, la perfecta en dorado y la marca con diamantes. */
    private void dibujarAxelis(G g, float t, int x, int y, int w, int h, int k) {
        final int blanco = com.axeliscore.ui.Axelis.BLANCO, oro = com.axeliscore.ui.Axelis.ORO, verde = com.axeliscore.ui.Axelis.VERDE;
        int bx = x + 8, bw = w - 16, by = y + h / 2 - 5, bh = 8;
        g.fill(bx, by, bx + bw, by + bh, Ui.alpha(com.axeliscore.ui.Axelis.NEGRO, 0.55F));
        g.fill(bx, by - 1, bx + bw, by, Ui.alpha(blanco, 0.28F));
        g.fill(bx, by + bh, bx + bw, by + bh + 1, Ui.alpha(blanco, 0.28F));
        for (int m = 0; m <= 10; m++) {
            int mx = bx + (bw - 1) * m / 10;
            g.fill(mx, by + bh + 2, mx + 1, by + bh + (m % 5 == 0 ? 5 : 3), Ui.alpha(blanco, 0.35F));
        }
        float lat = 0.8F + 0.2F * (float) Math.sin(t * 6);
        int zb0 = bx + (int) ((centros[k] - zonaBien / 2) * bw), zb1 = bx + (int) ((centros[k] + zonaBien / 2) * bw);
        g.fill(zb0, by, zb1, by + bh, Ui.alpha(verde, 0.45F * lat));
        g.fill(zb0, by, zb0 + 1, by + bh, verde);
        g.fill(zb1 - 1, by, zb1, by + bh, verde);
        int zp0 = bx + (int) ((centros[k] - zonaPerfecta / 2) * bw), zp1 = Math.max(zp0 + 2, bx + (int) ((centros[k] + zonaPerfecta / 2) * bw));
        g.fill(zp0, by - 1, zp1, by + bh + 1, oro);
        float mx = parada >= 0 ? parada : marca();
        int cx = bx + (int) (mx * bw);
        float nota = notas[Math.min(i, intentos - 1)];
        int col = parada >= 0 ? (nota >= 1 ? oro : nota >= 0.5F ? verde : com.axeliscore.ui.Axelis.ROJO_CLARO) : blanco;
        if (parada < 0) {
            for (int e = 1; e <= 4; e++) {
                float pf = (float) (0.5 - 0.5 * Math.cos((fase - e * 0.02F * velocidad) * Math.PI));
                int ex = bx + (int) (pf * bw);
                g.fill(ex, by + 1, ex + 1, by + bh - 1, Ui.alpha(blanco, 0.35F - e * 0.07F));
            }
        }
        g.fill(cx, by - 5, cx + 1, by + bh + 5, col);
        com.axeliscore.ui.Axelis.diamante(g, cx, by - 8, 2, col, 1F);
        com.axeliscore.ui.Axelis.diamante(g, cx, by + bh + 8, 2, col, 1F);
        // los intentos: un diamante por cada uno (lleno con su nota; hueco el que toca y los que faltan)
        int dx = x + w / 2 - (intentos - 1) * 6;
        for (int d = 0; d < intentos; d++) {
            boolean hecho = d < i || (d == i && parada >= 0);
            if (hecho) {
                com.axeliscore.ui.Axelis.diamante(g, dx + d * 12, y + h - 6, 3,
                        notas[d] >= 1 ? oro : notas[d] >= 0.5F ? verde : com.axeliscore.ui.Axelis.ROJO_CLARO, 1F);
            } else {
                com.axeliscore.ui.Axelis.diamanteHueco(g, dx + d * 12, y + h - 6, 3, d == i ? blanco : com.axeliscore.ui.Axelis.TENUE, 1F);
            }
        }
    }
}
