package com.diadeplaya.client;

import com.diadeplaya.Boceto;
import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.Red;
import com.diadeplaya.Registro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * La libreta de dibujos: a la izquierda los dibujos que se pueden hacer (como en una libreta), a la derecha el que elegiste, con sus
 * líneas suavecitas para repasarlas con el mouse. Cuando ya repasaste casi todo, sale esa pieza de arena donde hiciste clic.
 */
public class PantallaLibreta extends BaseScreen {
    static final int W = 320, H = 204, LIENZO = 132;
    /** Qué tan cerca de la línea cuenta (en la escala de 0 a 1) y cuánto hay que repasar. */
    static final float TOLERANCIA = 0.07F, LEJOS = 0.15F, META = 0.8F;
    private final BlockPos pos;
    private final Direction cara, frente;
    private Boceto elegido;
    private List<float[]> guia = new ArrayList<>();
    private boolean[] cubierto = new boolean[0];
    private int nCubiertos, tinta, perdida;
    private final List<List<float[]>> trazos = new ArrayList<>();
    private List<float[]> actual;
    private long listo;
    static PantallaLibreta ultima;

    public PantallaLibreta(BlockPos pos, Direction cara, Direction frente) {
        super(Component.translatable(DiaDePlaya.MODID + ".libreta.titulo"));
        this.pos = pos;
        this.cara = cara;
        this.frente = frente;
        ultima = this;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int x0() {
        return (width - W) / 2;
    }

    private int y0() {
        return (height - H) / 2;
    }

    private int lx() {
        return x0() + 174;
    }

    private int ly() {
        return y0() + 26;
    }

    /** Elige un dibujo (y empieza de cero). */
    void elegir(Boceto b) {
        elegido = b;
        guia = b.puntos(0.025F);
        cubierto = new boolean[guia.size()];
        borrar();
    }

    void borrar() {
        trazos.clear();
        actual = null;
        nCubiertos = 0;
        tinta = 0;
        perdida = 0;
        java.util.Arrays.fill(cubierto, false);
    }

    float avance() {
        return guia.isEmpty() ? 0 : nCubiertos / (float) guia.size();
    }

    /** ¿Rayó mucho fuera de las líneas? */
    boolean garabato() {
        return tinta > 40 && perdida > tinta / 2;
    }

    /** Un punto del trazo (de 0 a 1 en el lienzo): se marcan las partes de la guía que quedan cerca. */
    void punto(float x, float y) {
        if (actual == null || listo != 0) {
            return;
        }
        if (!actual.isEmpty()) {
            float[] u = actual.get(actual.size() - 1);
            float d = (float) Math.hypot(x - u[0], y - u[1]);
            if (d < 0.004F) {
                return;
            }
            // se rellena el tramo (si mueves rápido el mouse, no quedan huecos)
            int n = (int) (d / 0.012F);
            for (int k = 1; k < n; k++) {
                marcar(u[0] + (x - u[0]) * k / n, u[1] + (y - u[1]) * k / n);
            }
        }
        actual.add(new float[]{x, y});
        marcar(x, y);
        if (avance() >= META && !garabato() && listo == 0) {
            listo = System.currentTimeMillis();
            Red.NET.toServer(new Red.Crear(pos, cara.get3DDataValue(), frente.get3DDataValue(), elegido.ordinal()));
        }
    }

    private void marcar(float x, float y) {
        tinta++;
        float cerca = Float.MAX_VALUE;
        for (int i = 0; i < guia.size(); i++) {
            float[] g = guia.get(i);
            float d = (float) Math.hypot(g[0] - x, g[1] - y);
            cerca = Math.min(cerca, d);
            if (d <= TOLERANCIA && !cubierto[i]) {
                cubierto[i] = true;
                nCubiertos++;
            }
        }
        if (cerca > LEJOS) {
            perdida++;
        }
    }

    /** Para la prueba con fotos: repasa la guía hasta esa parte (0 a 1), con un poquito de temblor de mano. */
    void repasar(float hasta) {
        if (elegido == null) {
            return;
        }
        for (float[] t : elegido.trazos()) {
            actual = new ArrayList<>();
            trazos.add(actual);
            int n = t.length / 2;
            int ultimo = Math.max(1, Math.round((n - 1) * hasta));
            for (int k = 0; k <= ultimo && k < n; k++) {
                float tiembla = (float) Math.sin(k * 1.7) * 0.012F;
                punto(t[k * 2] + tiembla, t[k * 2 + 1] - tiembla);
            }
        }
        actual = null;
    }

    boolean listo() {
        return listo != 0;
    }

    private boolean enLienzo(double x, double y) {
        return x >= lx() && y >= ly() && x < lx() + LIENZO && y < ly() + LIENZO;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        int x0 = x0(), y0 = y0();
        // los dibujos de la izquierda
        for (Boceto bo : Boceto.values()) {
            int[] c = celda(bo.ordinal());
            if (dentro(x, y, c[0], c[1], 44, 44)) {
                elegir(bo);
                return true;
            }
        }
        if (elegido != null) {
            if (dentro(x, y, lx(), y0 + 182, 62, 16)) {
                borrar();
                return true;
            }
            if (dentro(x, y, lx() + 70, y0 + 182, 62, 16)) {
                elegido = null;
                return true;
            }
            if (enLienzo(x, y)) {
                actual = new ArrayList<>();
                trazos.add(actual);
                punto((float) (x - lx()) / LIENZO, (float) (y - ly()) / LIENZO);
                return true;
            }
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected boolean onDrag(double x, double y, int b, double dx, double dy) {
        if (actual != null) {
            float fx = (float) Math.max(0, Math.min(1, (x - lx()) / LIENZO)), fy = (float) Math.max(0, Math.min(1, (y - ly()) / LIENZO));
            punto(fx, fy);
            return true;
        }
        return super.onDrag(x, y, b, dx, dy);
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        actual = null;
        return super.onRelease(x, y, b);
    }

    /** Dónde va cada dibujo en la página de la izquierda (3 x 3). */
    private int[] celda(int i) {
        return new int[]{x0() + 12 + (i % 3) * 48, y0() + 26 + (i / 3) * 58};
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        long ahora = System.currentTimeMillis();
        var p = Minecraft.getInstance().player;
        if (listo != 0 && ahora - listo > 900 || p == null || listo == 0 && !p.getMainHandItem().is(Registro.CUBETA_ARENA.get())
                && !p.getOffhandItem().is(Registro.CUBETA_ARENA.get())) {
            onClose();
            return;
        }
        Font font = Minecraft.getInstance().font;
        int x0 = x0(), y0 = y0();
        // la libreta: tapa, dos hojas con renglones y el espiral
        g.fill(x0 + 4, y0 + 5, x0 + W + 4, y0 + H + 5, 0x55000000);
        g.fill(x0 - 4, y0 - 4, x0 + W + 4, y0 + H + 4, 0xFF2F6F8F);
        for (int h = 0; h < 2; h++) {
            int hx = x0 + h * 164;
            g.fill(hx, y0, hx + 156, y0 + H, 0xFFFBF6E6);
            for (int ry = y0 + 22; ry < y0 + H - 4; ry += 10) {
                g.fill(hx + 4, ry, hx + 152, ry + 1, 0xFFD6E4F0);
            }
            g.fill(hx + (h == 0 ? 8 : 6), y0, hx + (h == 0 ? 9 : 7), y0 + H, 0x55E07A7A);
        }
        for (int ry = y0 + 8; ry < y0 + H - 4; ry += 14) {
            g.fill(x0 + 153, ry, x0 + 167, ry + 4, 0xFF9AA4AE);
            g.fill(x0 + 154, ry, x0 + 166, ry + 1, 0xFFE2E8EE);
        }
        String t = I18n.get(DiaDePlaya.MODID + ".libreta.titulo");
        g.drawString(font, t, x0 + 78 - font.width(t) / 2, y0 + 8, 0xFF2F4F6F, false);
        // los dibujos
        for (Boceto bo : Boceto.values()) {
            int[] c = celda(bo.ordinal());
            boolean sel = bo == elegido, encima = dentro(mx, my, c[0], c[1], 44, 44);
            g.fill(c[0] - 1, c[1] - 1, c[0] + 45, c[1] + 45, sel ? 0xFFE9A23B : encima ? 0xFF8FB8D8 : 0xFFCBD5DF);
            g.fill(c[0], c[1], c[0] + 44, c[1] + 44, 0xFFFFFFFF);
            for (float[] tr : bo.trazos()) {
                for (int k = 0; k + 3 < tr.length; k += 2) {
                    linea(g, c[0] + 4 + tr[k] * 36, c[1] + 4 + tr[k + 1] * 36, c[0] + 4 + tr[k + 2] * 36, c[1] + 4 + tr[k + 3] * 36, 1, 0xFF56606A, 1);
                }
            }
            String n = I18n.get(DiaDePlaya.MODID + ".boceto." + bo.name().toLowerCase(Locale.ROOT));
            g.push();
            g.translate(c[0] + 22, c[1] + 47, 0);
            g.scale(0.62F, 0.62F, 1F);
            g.drawString(font, n, -font.width(n) / 2, 0, sel ? 0xFFB86A10 : 0xFF46505A, false);
            g.pop();
        }
        // la hoja de la derecha
        int lx = lx(), ly = ly();
        if (elegido == null) {
            String[] l = I18n.get(DiaDePlaya.MODID + ".libreta.elige").split("\\\\n|\n");
            for (int i = 0; i < l.length; i++) {
                g.drawString(font, l[i], lx + LIENZO / 2 - font.width(l[i]) / 2, y0 + 80 + i * 12, 0xFF5A6A7A, false);
            }
            return;
        }
        String n = I18n.get(DiaDePlaya.MODID + ".boceto." + elegido.name().toLowerCase(Locale.ROOT));
        g.drawString(font, n, lx + LIENZO / 2 - font.width(n) / 2, y0 + 10, 0xFFB86A10, false);
        g.fill(lx - 1, ly - 1, lx + LIENZO + 1, ly + LIENZO + 1, 0xFFB9C6D2);
        g.fill(lx, ly, lx + LIENZO, ly + LIENZO, 0xFFFFFDF5);
        // la guía: puntitos suaves; lo ya repasado, un poco más fuerte
        for (int i = 0; i < guia.size(); i++) {
            float[] q = guia.get(i);
            int gx = lx + Math.round(q[0] * LIENZO), gy = ly + Math.round(q[1] * LIENZO);
            g.fill(gx - 1, gy - 1, gx + 1, gy + 1, cubierto[i] ? 0xFF9CC7E8 : 0xFFC9D6E2);
        }
        // lo que dibujaste, a lápiz
        for (List<float[]> tr : trazos) {
            for (int k = 0; k + 1 < tr.size(); k++) {
                float[] a = tr.get(k), b = tr.get(k + 1);
                linea(g, lx + a[0] * LIENZO, ly + a[1] * LIENZO, lx + b[0] * LIENZO, ly + b[1] * LIENZO, 2, 0xFF3C4048, 1);
            }
            if (tr.size() == 1) {
                float[] a = tr.get(0);
                linea(g, lx + a[0] * LIENZO, ly + a[1] * LIENZO, lx + a[0] * LIENZO, ly + a[1] * LIENZO, 2, 0xFF3C4048, 1);
            }
        }
        // cuánto llevas
        int by = y0 + 163;
        float av = Math.min(1F, avance() / META);
        g.fill(lx, by, lx + LIENZO, by + 6, 0xFFD6DEE6);
        g.fill(lx, by, lx + Math.round(LIENZO * av), by + 6, listo != 0 ? 0xFF4CAF50 : 0xFF6FA8DC);
        String msg = I18n.get(DiaDePlaya.MODID + (listo != 0 ? ".libreta.listo" : garabato() ? ".libreta.garabato"
                : av > 0.6F ? ".libreta.casi" : ".libreta.sigue"));
        g.push();
        g.translate(lx + LIENZO / 2.0, by + 9, 0);
        g.scale(0.75F, 0.75F, 1F);
        g.drawString(font, msg, -font.width(msg) / 2, 0, listo != 0 ? 0xFF2E8B3A : garabato() ? 0xFFD9480F : 0xFF5A6A7A, false);
        g.pop();
        boton(g, font, lx, y0 + 182, I18n.get(DiaDePlaya.MODID + ".libreta.borrar"), mx, my);
        boton(g, font, lx + 70, y0 + 182, I18n.get(DiaDePlaya.MODID + ".libreta.otro"), mx, my);
        if (listo != 0) {
            String l = I18n.get(DiaDePlaya.MODID + ".libreta.listo");
            g.push();
            g.translate(lx + LIENZO / 2.0, ly + LIENZO / 2.0 - 8, 0);
            float s = 1.6F + Math.min(0.4F, (ahora - listo) / 900F);
            g.scale(s, s, 1F);
            g.drawString(font, l, -font.width(l) / 2, 0, 0xFF2E8B3A, true);
            g.pop();
        }
    }

    private static void boton(G g, Font font, int x, int y, String s, int mx, int my) {
        boolean encima = dentro(mx, my, x, y, 62, 16);
        g.fill(x, y, x + 62, y + 16, encima ? 0xFF8FB8D8 : 0xFFB9C6D2);
        g.fill(x + 1, y + 1, x + 61, y + 15, encima ? 0xFFE8F2FA : 0xFFF4F7FA);
        g.drawString(font, s, x + 31 - font.width(s) / 2, y + 4, 0xFF2F4F6F, false);
    }

    /** Una línea de pixeles (de {@code grosor} de ancho); con {@code cada} mayor que 1, punteada. */
    static void linea(G g, float x0, float y0, float x1, float y1, int grosor, int color, int cada) {
        int n = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int i = 0; i <= n; i += cada) {
            int x = Math.round(x0 + (x1 - x0) * i / n), y = Math.round(y0 + (y1 - y0) * i / n);
            g.fill(x - grosor / 2, y - grosor / 2, x - grosor / 2 + grosor, y - grosor / 2 + grosor, color);
        }
    }
}
