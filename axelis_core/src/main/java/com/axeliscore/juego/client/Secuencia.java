package com.axeliscore.juego.client;

import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) Teclas que llegan: cada paso es una tecla con su momento; un anillo se cierra sobre la tecla y hay que apretarla justo cuando
 * el anillo la toca. Tecla equivocada o tarde = fallo. Sirve para trucos (lanzar, girar, atrapar): cada paso avisa al mod en el momento
 * con su nombre para que haga la animación.
 * <pre>
 * new Secuencia().paso(TECLA_W, 1.0F, "lanzar").paso(ESPACIO, 1.8F, "atrapar")
 * </pre>
 */
public class Secuencia extends Minijuego {
    /** Una tecla que hay que apretar en {@code momento} segundos; {@code etiqueta} se muestra y se le pasa al mod. */
    public record Paso(int tecla, float momento, String etiqueta) {
    }

    private final List<Paso> pasos = new ArrayList<>();
    private int[] estado;
    private float vPerfecta = 0.08F, vBien = 0.2F;
    /** Cuánto antes se ve venir cada tecla. */
    private float aviso = 1.1F;
    private float ultimoT;

    public Secuencia() {
        ayuda = Component.translatable("axelis_core.juego.ayuda.secuencia");
    }

    public Secuencia paso(int tecla, float momento, String etiqueta) {
        pasos.add(new Paso(tecla, momento, etiqueta == null ? "" : etiqueta));
        return this;
    }

    public Secuencia ventanas(float perfecta, float bien) {
        vPerfecta = perfecta;
        vBien = Math.max(perfecta, bien);
        return this;
    }

    public Secuencia aviso(float s) {
        aviso = Math.max(0.4F, s);
        return this;
    }

    public List<Paso> pasos() {
        return pasos;
    }

    /** El nombre del paso que viene (o "" si ya no hay). */
    public String siguiente() {
        prep();
        for (int k = 0; k < pasos.size(); k++) {
            if (estado[k] == 0) {
                return pasos.get(k).etiqueta();
            }
        }
        return "";
    }

    private void prep() {
        if (estado == null) {
            pasos.sort((a, b) -> Float.compare(a.momento(), b.momento()));
            estado = new int[pasos.size()];
        }
    }

    @Override
    protected void avanzar(float t) {
        prep();
        ultimoT = t;
        if (demo) {
            for (int k = 0; k < pasos.size(); k++) {
                if (estado[k] == 0 && t >= pasos.get(k).momento()) {
                    accion(pasos.get(k).tecla(), false);
                    break;
                }
            }
        }
        boolean quedan = false;
        for (int k = 0; k < pasos.size(); k++) {
            if (estado[k] == 0 && t > pasos.get(k).momento() + vBien) {
                estado[k] = 3;
                calificar("fallo", k, 0, -3);
            }
            quedan |= estado[k] == 0;
        }
        if (!quedan && !pasos.isEmpty()) {
            float s = 0;
            for (int e : estado) {
                s += e == 1 ? 1 : e == 2 ? 0.65F : 0;
            }
            // la racha más larga sube un poco el puntaje
            terminar(Math.min(1, s / pasos.size() + mejorRacha * 0.01F));
        }
    }

    @Override
    protected void accion(int tecla, boolean soltar) {
        prep();
        if (soltar) {
            return;
        }
        float t = t();
        // el paso pendiente más cercano en el tiempo
        int k = -1;
        float md = 99;
        for (int i = 0; i < pasos.size(); i++) {
            if (estado[i] == 0) {
                float d = Math.abs(t - pasos.get(i).momento());
                if (d < md) {
                    md = d;
                    k = i;
                }
            }
        }
        if (k < 0 || md > vBien * 1.6F) {
            // nada cerca: no cuenta (se evita castigar por apretar de más)
            sonar(SoundEvents.NOTE_BLOCK_HAT.value(), 0.6F, 0.3F);
            return;
        }
        Paso p = pasos.get(k);
        if (tecla != p.tecla() || md > vBien) {
            estado[k] = 3;
            calificar("fallo", k, 0, tecla);
            return;
        }
        if (md <= vPerfecta) {
            estado[k] = 1;
            calificar("perfecto", k, 1, tecla);
        } else {
            estado[k] = 2;
            calificar("bien", k, 1 - (md - vPerfecta) / Math.max(0.001F, vBien - vPerfecta) * 0.5F, tecla);
        }
    }

    @Override
    protected float avance() {
        if (estado == null || pasos.isEmpty()) {
            return 0;
        }
        int n = 0;
        for (int e : estado) {
            n += e != 0 ? 1 : 0;
        }
        return n / (float) pasos.size();
    }

    @Override
    protected void dibujarJuego(G g, float t, int x, int y, int w, int h) {
        prep();
        int cy = y + h / 2 - 4;
        int hitX = x + w / 2;
        float pxPorSeg = 90;
        // carril con la marca del centro
        Ui.round(g, x + 2, cy - 15, w - 4, 30, 0x99140C06);
        g.fill(hitX - 1, cy - 15, hitX + 1, cy + 15, 0x55FFFFFF);
        for (int k = pasos.size() - 1; k >= 0; k--) {
            Paso p = pasos.get(k);
            float dt = p.momento() - t;
            int px = hitX + (int) (dt * pxPorSeg);
            if (estado[k] == 0) {
                if (dt > aviso * 2.2F || px < x || px > x + w) {
                    continue;
                }
                float cerca = 1 - Math.max(0, Math.min(1, dt / aviso));
                int col = Ui.mix(0xFFB8A070, 0xFFFFE070, cerca);
                teclaDibujo(g, p.tecla(), px, cy, col, 1 + cerca * 0.25F);
                // el anillo que se cierra
                if (dt > -vBien && dt < aviso) {
                    int r = 10 + (int) (Math.max(0, dt) / aviso * 22);
                    anillo(g, px, cy, r, Ui.alpha(cerca > 0.9F ? 0xFFFFFFFF : 0xFFFFD35A, 0.4F + cerca * 0.6F));
                }

            } else {
                float e = (t - p.momento()) / 0.4F;
                if (e < 1 && e > -1) {
                    int c = estado[k] == 1 ? 0xFFFFE070 : estado[k] == 2 ? 0xFF8EF08A : 0xFFE05A4A;
                    anillo(g, hitX, cy, 10 + (int) (Math.abs(e) * 14), Ui.alpha(c, 1 - Math.abs(e)));
                }
            }
        }
        // nombres de los pasos que vienen (del más cercano al más lejano, sin encimarse)
        int libreDesde = Integer.MIN_VALUE;
        for (int k = 0; k < pasos.size(); k++) {
            Paso p = pasos.get(k);
            float dt = p.momento() - t;
            if (estado[k] != 0 || p.etiqueta().isEmpty() || dt >= aviso || dt < -vBien) {
                continue;
            }
            int px = hitX + (int) (dt * pxPorSeg);
            String s = p.etiqueta();
            int lw = Ui.font().width(s), l0 = px - lw / 2;
            if (l0 < libreDesde + 4 || l0 < x || l0 + lw > x + w) {
                continue;
            }
            float cerca = 1 - Math.max(0, Math.min(1, dt / aviso));
            g.drawString(Ui.font(), s, l0, cy + 13, Ui.alpha(0xFFFFFFFF, 0.5F + cerca * 0.5F), true);
            libreDesde = l0 + lw;
        }
        if (!compacto) {
            String s = perfectos + " ★  " + buenos + " ✓  " + fallos + " ✗";
            g.drawString(Ui.font(), s, x + w - Ui.font().width(s) - 4, y + h - 9, 0xCCFFFFFF, true);
        }
    }

    private static void anillo(G g, int cx, int cy, int r, int c) {
        int n = Math.max(24, r * 3);
        for (int a = 0; a < n; a++) {
            double an = a / (double) n * Math.PI * 2;
            int px = cx + (int) Math.round(Math.cos(an) * r), py = cy + (int) Math.round(Math.sin(an) * r);
            g.fill(px, py, px + 1, py + 1, c);
        }
    }
}
