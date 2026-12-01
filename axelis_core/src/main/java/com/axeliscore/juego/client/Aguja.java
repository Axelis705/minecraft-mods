package com.axeliscore.juego.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * (Cliente) Mantener la aguja en la zona: mientras se aprieta Espacio (o clic) la aguja sube, al soltar baja (con inercia); la zona se
 * mueve despacio. El puntaje es el tiempo que pasó adentro. Opcional: momentos de "¡Corta!" en los que hay que apretar E a tiempo
 * (para separar partes de algo, abrir una válvula...); cuentan en el puntaje y avisan al mod con el evento "corte".
 * <pre>
 * new Aguja().duracion(14).zona(0.24F).cortes(4.5F, 11F)
 * </pre>
 */
public class Aguja extends Minijuego {
    private float duracion = 12;
    private float anchoZona = 0.24F;
    private float rapidez = 1;
    private float[] cortes = {};
    private float vCorte = 0.6F;
    private float[] notaCorte;
    private boolean subiendo;
    private float valor = 0.25F, vel;
    private float dentro, total, ultimoT;
    private long semilla = 7;
    private String etiquetaBaja = "", etiquetaAlta = "";

    public Aguja() {
        ayuda = Component.translatable("axelis_core.juego.ayuda.aguja");
    }

    public Aguja duracion(float s) {
        duracion = Math.max(3, s);
        return this;
    }

    /** Ancho de la zona (0..1). */
    public Aguja zona(float ancho) {
        anchoZona = Math.max(0.06F, Math.min(0.6F, ancho));
        return this;
    }

    /** Qué tan rápido se mueve la zona (1 normal). */
    public Aguja rapidez(float r) {
        rapidez = r;
        return this;
    }

    /** Momentos (segundos) en que hay que cortar con E; ventana de tiempo (cada lado) para hacerlo. */
    public Aguja cortes(float... s) {
        cortes = s == null ? new float[0] : s.clone();
        return this;
    }

    public Aguja ventanaCorte(float s) {
        vCorte = s;
        return this;
    }

    public Aguja semilla(long s) {
        semilla = s;
        return this;
    }

    /** Textos en los extremos (por ejemplo "Frío" y "Hirviendo"). */
    public Aguja etiquetas(String baja, String alta) {
        etiquetaBaja = baja == null ? "" : baja;
        etiquetaAlta = alta == null ? "" : alta;
        return this;
    }

    /** Centro de la zona en el tiempo t. */
    private float centro(float t) {
        double s = (semilla % 1000) * 0.37;
        float c = 0.5F + 0.22F * (float) Math.sin(t * 0.55F * rapidez + s) + 0.1F * (float) Math.sin(t * 1.7F * rapidez + s * 2.3);
        return Math.max(anchoZona / 2 + 0.03F, Math.min(1 - anchoZona / 2 - 0.03F, c));
    }

    @Override
    protected void avanzar(float t) {
        if (notaCorte == null) {
            notaCorte = new float[cortes.length];
            java.util.Arrays.fill(notaCorte, -1);
        }
        float dt = Math.max(0, Math.min(0.1F, t - ultimoT));
        ultimoT = t;
        if (t >= duracion) {
            float base = total <= 0 ? 0 : dentro / total;
            float c = 1;
            if (cortes.length > 0) {
                float s = 0;
                for (float n : notaCorte) {
                    s += Math.max(0, n);
                }
                c = s / cortes.length;
            }
            terminar(cortes.length > 0 ? base * 0.65F + c * 0.35F : base);
            return;
        }
        if (demo) {
            subiendo = valor + vel * 0.35F < centro(t);
            for (int k = 0; k < cortes.length; k++) {
                if (notaCorte[k] < 0 && t >= cortes[k]) {
                    accion(TECLA_E, false);
                }
            }
        }
        // física de la aguja: sube mientras se aprieta, cae al soltar
        vel += (subiendo ? 1.9F : -1.6F) * dt;
        vel *= (float) Math.pow(0.25, dt);
        valor += vel * dt;
        if (valor < 0) {
            valor = 0;
            vel = Math.max(0, vel);
        } else if (valor > 1) {
            valor = 1;
            vel = Math.min(0, vel);
        }
        total += dt;
        if (Math.abs(valor - centro(t)) <= anchoZona / 2) {
            dentro += dt;
        }
        // cortes que se pasaron
        for (int k = 0; k < cortes.length; k++) {
            if (notaCorte[k] < 0 && t > cortes[k] + vCorte) {
                notaCorte[k] = 0;
                calificar("fallo", k, 0, -3);
            }
        }
    }

    @Override
    protected void accion(int tecla, boolean soltar) {
        if (tecla == ESPACIO || tecla == CLIC) {
            subiendo = !soltar;
            return;
        }
        if ((tecla == TECLA_E || tecla == CLIC_DER) && !soltar) {
            float t = t();
            if (notaCorte == null) {
                return;
            }
            int mejor = -1;
            float md = 99;
            for (int k = 0; k < cortes.length; k++) {
                if (notaCorte[k] < 0 && Math.abs(t - cortes[k]) < md) {
                    md = Math.abs(t - cortes[k]);
                    mejor = k;
                }
            }
            if (mejor < 0 || md > vCorte) {
                pop(Component.translatable("axelis_core.juego.antes").getString(), 0xFFFFA060, 0.9F);
                sonar(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.6F);
                return;
            }
            float n = 1 - md / vCorte;
            notaCorte[mejor] = n;
            evento(new Evento("corte", mejor, n, tecla));
            calificar(n > 0.7F ? "perfecto" : "bien", mejor, n, tecla);
        }
    }

    @Override
    protected float avance() {
        return Math.min(1, Math.max(0, t() / duracion));
    }

    @Override
    protected void dibujarJuego(G g, float t, int x, int y, int w, int h) {
        float tt = Math.max(0, t);
        int bx = x + 6, bw = w - 12, by = y + 8, bh = 16;
        Ui.round(g, bx - 2, by - 2, bw + 4, bh + 4, 0xFF120A06);
        // de frío (azul) a caliente (rojo)
        for (int s = 0; s < bw; s += 2) {
            float f = s / (float) bw;
            int c = f < 0.5F ? Ui.mix(0xFF2D5C9A, 0xFFC9A23A, f * 2) : Ui.mix(0xFFC9A23A, 0xFFB0301E, (f - 0.5F) * 2);
            g.fill(bx + s, by, bx + s + 2, by + bh, Ui.mix(c, 0xFF000000, 0.35F));
        }
        // la zona
        float c = centro(tt);
        boolean adentro = Math.abs(valor - c) <= anchoZona / 2;
        int z0 = bx + (int) ((c - anchoZona / 2) * bw), z1 = bx + (int) ((c + anchoZona / 2) * bw);
        float lat = 0.7F + 0.3F * (float) Math.sin(tt * 8);
        g.fillGradient(z0, by, z1, by + bh, Ui.alpha(adentro ? 0xFF9CFF8A : 0xFF6FD06A, lat), 0xFF2F8A3A);
        g.fill(z0, by, z0 + 1, by + bh, 0xFFFFFFFF);
        g.fill(z1 - 1, by, z1, by + bh, 0xFFFFFFFF);
        // la aguja
        int ax = bx + (int) (valor * bw);
        int col = adentro ? 0xFFFFFFFF : 0xFFFF8070;
        g.fill(ax - 1, by - 5, ax + 2, by + bh + 5, 0xFF000000);
        g.fill(ax, by - 4, ax + 1, by + bh + 4, col);
        if (!etiquetaBaja.isEmpty()) {
            g.drawString(Ui.font(), etiquetaBaja, bx, by + bh + 4, 0xFF9CC8FF, true);
        }
        if (!etiquetaAlta.isEmpty()) {
            g.drawString(Ui.font(), etiquetaAlta, bx + bw - Ui.font().width(etiquetaAlta), by + bh + 4, 0xFFFF9C8A, true);
        }
        // ¿toca cortar ahora? (entonces el aviso va en lugar del porcentaje, para que no se encimen)
        boolean cortando = false;
        for (int k = 0; k < cortes.length; k++) {
            if ((notaCorte == null || notaCorte[k] < 0) && Math.abs(tt - cortes[k]) < vCorte) {
                cortando = true;
            }
        }
        // porcentaje adentro
        if (!cortando) {
            String p = Component.translatable("axelis_core.juego.en_zona", Math.round(total <= 0 ? 0 : dentro / total * 100)).getString();
            g.drawString(Ui.font(), p, x + w / 2 - Ui.font().width(p) / 2, by + bh + 4, adentro ? 0xFFB8FFB0 : 0xFFDDDDDD, true);
        }
        // los cortes: una línea de tiempo abajo
        int ly = y + h - 12, lx0 = x + 6, lx1 = x + w - 6;
        g.fill(lx0, ly, lx1, ly + 2, 0x55FFFFFF);
        int now = lx0 + (int) ((lx1 - lx0) * Math.min(1, tt / duracion));
        g.fill(now - 1, ly - 3, now + 1, ly + 5, 0xFFFFFFFF);
        for (int k = 0; k < cortes.length; k++) {
            int cx = lx0 + (int) ((lx1 - lx0) * (cortes[k] / duracion));
            float n = notaCorte == null ? -1 : notaCorte[k];
            int cc = n < 0 ? tema.accent : n > 0.7F ? 0xFFFFD35A : n > 0 ? 0xFF8EF08A : 0xFFE05A4A;
            Ui.round(g, cx - 3, ly - 3, 7, 8, cc);
            if (n < 0 && Math.abs(tt - cortes[k]) < vCorte) {
                float f = 1 - Math.abs(tt - cortes[k]) / vCorte;
                String ct = Component.translatable("axelis_core.juego.corta").getString();
                int cy = (by + bh + ly) / 2;
                grande(g, ct, x + w / 2 - 10, cy, 0xFFFFE070, 1.1F + f * 0.3F, 0.5F + f * 0.5F);
                teclaDibujo(g, TECLA_E, x + w / 2 + Ui.font().width(ct) / 2 + 14, cy, 0xFFFFE070, 1F);
            }
        }
    }
}
