package com.celular.client;

import com.celular.dibujo.Trazo;
import com.celular.plat.Ids;
import com.celular.plat.client.G;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * El lienzo de Doodle!: guarda los trazos y los pinta en una imagen con orillas suaves. Todos los celulares hacen exactamente las mismas
 * cuentas, así que el dibujo se ve igual en todos (también el bote de pintura).
 */
final class Lienzo {
    static final int W = Trazo.W, H = Trazo.H;
    static final int[] COLOR = {0xFF1D1B19, 0xFFFFFFFF, 0xFF8C857C, 0xFFD8343F, 0xFFF59A4C, 0xFFF6CF3B, 0xFF4FA46B, 0xFF8ED16A, 0xFF3565C8, 0xFF7FC4EE,
            0xFF8F6BD6, 0xFFFF9DB8, 0xFF7A4A2B, 0xFFE8B98A, 0xFF1F6B5A, 0xFF5B5F6B};
    static final float[] GRUESO = {2F, 4.5F, 9F, 19F};

    private static int serie;
    private final int num = serie++;
    private final int[] px = new int[W * H];
    final List<Trazo> historia = new ArrayList<>();
    private boolean sucio = true;
    private int vuelta;
    private long subido;
    private ResourceLocation tex;

    Lienzo() {
        Arrays.fill(px, 0xFFFFFFFF);
    }

    void vaciar() {
        historia.clear();
        Arrays.fill(px, 0xFFFFFFFF);
        sucio = true;
    }

    boolean vacio() {
        return historia.isEmpty();
    }

    void aplicar(Trazo t) {
        Trazo.aplicar(historia, t);
        if (t.tipo == Trazo.BORRAR || t.tipo == Trazo.DESHACER) {
            Arrays.fill(px, 0xFFFFFFFF);
            for (Trazo z : historia) {
                pintar(z);
            }
        } else {
            pintar(t);
        }
        sucio = true;
    }

    private void pintar(Trazo t) {
        int c = COLOR[t.color];
        if (t.tipo == Trazo.RELLENO) {
            rellenar(t.p[0], t.p[1], c);
            return;
        }
        float r = GRUESO[t.grueso];
        if (t.p.length == 2) {
            segmento(t.p[0], t.p[1], t.p[0], t.p[1], r, c);
        }
        for (int i = 2; i + 1 < t.p.length; i += 2) {
            segmento(t.p[i - 2], t.p[i - 1], t.p[i], t.p[i + 1], r, c);
        }
    }

    private void segmento(float x0, float y0, float x1, float y1, float r, int c) {
        int ax = Math.max(0, (int) (Math.min(x0, x1) - r - 1)), bx = Math.min(W - 1, (int) (Math.max(x0, x1) + r + 2));
        int ay = Math.max(0, (int) (Math.min(y0, y1) - r - 1)), by = Math.min(H - 1, (int) (Math.max(y0, y1) + r + 2));
        float dx = x1 - x0, dy = y1 - y0, l2 = dx * dx + dy * dy;
        for (int y = ay; y <= by; y++) {
            for (int x = ax; x <= bx; x++) {
                float k = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - x0) * dx + (y - y0) * dy) / l2));
                float ex = x - x0 - k * dx, ey = y - y0 - k * dy;
                float cov = r - (float) Math.sqrt(ex * ex + ey * ey) + 0.5F;
                if (cov > 0) {
                    int i = y * W + x;
                    px[i] = cov >= 1 ? c : D.mix(px[i], c, cov);
                }
            }
        }
    }

    private static int lejos(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
    }

    private static boolean parecido(int a, int b) {
        return lejos(a, b) < 90;
    }

    /** El bote de pintura: llena todo lo que toca del mismo color, y un poquito debajo de las orillas suaves para que no quede un borde claro. */
    private void rellenar(int x, int y, int c) {
        if (x < 0 || y < 0 || x >= W || y >= H) {
            return;
        }
        int base = px[y * W + x];
        if (base == c) {
            return;
        }
        boolean[] v = new boolean[W * H];
        int[] cola = new int[W * H];
        int n = 0, i = 0;
        cola[n++] = y * W + x;
        v[y * W + x] = true;
        while (i < n) {
            int q = cola[i++], qx = q % W, qy = q / W;
            for (int d = 0; d < 4; d++) {
                int nx = qx + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = qy + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (nx >= 0 && ny >= 0 && nx < W && ny < H) {
                    int k = ny * W + nx;
                    if (!v[k] && parecido(px[k], base)) {
                        v[k] = true;
                        cola[n++] = k;
                    }
                }
            }
        }
        // las orillas suaves: cada pixel de la orilla es una mezcla del fondo y de la línea; se cambia solo la parte del fondo
        int[] antes = px.clone();
        for (i = 0; i < n; i++) {
            int q = cola[i], qx = q % W, qy = q / W;
            for (int d = 0; d < 4; d++) {
                int ax = d == 0 ? 1 : d == 1 ? -1 : 0, ay = d == 2 ? 1 : d == 3 ? -1 : 0;
                int fx = qx + ax * 3, fy = qy + ay * 3;
                if (fx < 0 || fy < 0 || fx >= W || fy >= H || v[(qy + ay) * W + qx + ax]) {
                    continue;
                }
                int linea = antes[fy * W + fx], total = lejos(base, linea);
                for (int e = 1; e <= 2; e++) {
                    int k = (qy + ay * e) * W + qx + ax * e;
                    if (v[k] || total < 40) {
                        break;
                    }
                    px[k] = D.mix(linea, c, Math.min(1F, lejos(antes[k], linea) / (float) total));
                }
            }
        }
        for (i = 0; i < n; i++) {
            px[cola[i]] = c;
        }
    }

    /** Dibuja el lienzo; la textura se vuelve a subir solo si cambió (a lo mucho 25 veces por segundo). */
    void draw(G g, int x, int y, int w, int h) {
        long now = System.currentTimeMillis();
        if (tex == null || sucio && now - subido > 40) {
            sucio = false;
            subido = now;
            NativeImage n = new NativeImage(W, H, false);
            for (int j = 0; j < H; j++) {
                for (int i = 0; i < W; i++) {
                    Tex.set(n, i, j, px[j * W + i]);
                }
            }
            // dos nombres que se turnan: en las versiones nuevas la textura anterior todavía se está usando en este cuadro
            tex = Tex.upload(Ids.mod("lienzo/" + num + "_" + (vuelta++ & 1)), n);
        }
        g.blit(tex, x, y, w, h, 0, 0, W, H, W, H);
    }

    BufferedImage imagen() {
        BufferedImage bi = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        bi.setRGB(0, 0, W, H, px, 0, W);
        return bi;
    }
}
