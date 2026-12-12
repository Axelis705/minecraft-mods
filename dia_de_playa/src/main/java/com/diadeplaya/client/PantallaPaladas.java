package com.diadeplaya.client;

import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.Red;
import com.diadeplaya.Registro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Llenar la cubeta a paladas: la pala va y viene por la barra y hay que hacer clic (o espacio) cuando pasa por lo verde. Cinco paladas
 * buenas y la cubeta queda llena. Cada palada buena le avisa al servidor (la arena salta para todos).
 */
public class PantallaPaladas extends BaseScreen {
    static final int W = 236, H = 150, META = 5;
    private static final int PISTA = 120;
    private final BlockPos pos;
    private int buenas, fallas;
    private float zona;
    /** Fase de la pala (avanza con el tiempo, cada vez un poco más rápido). */
    private double fase;
    private long antes, aviso, fin;
    private boolean bien;
    /** La última que se abrió (para la prueba con fotos). */
    static PantallaPaladas ultima;

    public PantallaPaladas(BlockPos pos) {
        super(Component.translatable(DiaDePlaya.MODID + ".paladas.titulo"));
        this.pos = pos;
        this.zona = nuevaZona();
        this.antes = System.currentTimeMillis();
        ultima = this;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Lo verde: dónde está su centro (0 a 1) y qué tan ancho es (se angosta con cada palada). */
    private float nuevaZona() {
        return 0.18F + (float) Math.random() * 0.64F;
    }

    private float ancho() {
        return (34 - buenas * 3) / (float) PISTA;
    }

    /** Dónde va la pala (0 a 1). */
    float pala() {
        return (float) (0.5 - 0.5 * Math.cos(fase));
    }

    boolean enLoVerde() {
        return Math.abs(pala() - zona) <= ancho() / 2 + 0.01F;
    }

    int buenas() {
        return buenas;
    }

    private int x0() {
        return (width - W) / 2;
    }

    private int y0() {
        return (height - H) / 2;
    }

    /** Un clic: ¿la pala estaba en lo verde? */
    void golpe() {
        long ahora = System.currentTimeMillis();
        if (fin != 0) {
            return;
        }
        bien = enLoVerde();
        aviso = ahora;
        if (!bien) {
            fallas++;
            return;
        }
        buenas++;
        Red.NET.toServer(new Red.Palada(pos, buenas >= META));
        if (buenas >= META) {
            fin = ahora;
        } else {
            zona = nuevaZona();
        }
    }

    /** Para la prueba con fotos: espera a que la pala esté en lo verde y da la palada. */
    boolean golpeSiToca() {
        if (enLoVerde()) {
            golpe();
            return true;
        }
        return false;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        golpe();
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 32 || key == 257) { // espacio o enter
            golpe();
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        long ahora = System.currentTimeMillis();
        fase += (ahora - antes) / 1000.0 * (3.2 + buenas * 0.45);
        antes = ahora;
        var p = Minecraft.getInstance().player;
        if (fin != 0 && ahora - fin > 800 || p == null || fin == 0 && !p.getMainHandItem().is(Registro.CUBETA.get())
                && !p.getOffhandItem().is(Registro.CUBETA.get())) {
            onClose();
            return;
        }
        Font font = Minecraft.getInstance().font;
        int x0 = x0(), y0 = y0();
        g.fill(x0 + 4, y0 + 4, x0 + W + 4, y0 + H + 4, 0x55000000);
        g.fill(x0 - 1, y0 - 1, x0 + W + 1, y0 + H + 1, 0xFF7A5A32);
        g.fillGradient(x0, y0, x0 + W, y0 + H, 0xFFBFE6F5, 0xFFF1E2B8);
        // la arena de abajo
        g.fill(x0, y0 + H - 24, x0 + W, y0 + H, 0xFFE4CF98);
        for (int i = 0; i < 40; i++) {
            int gx = x0 + 3 + (i * 37) % (W - 6), gy = y0 + H - 22 + (i * 13) % 20;
            g.fill(gx, gy, gx + 1, gy + 1, i % 2 == 0 ? 0xFFC9B074 : 0xFFF3E6BF);
        }
        String t = I18n.get(DiaDePlaya.MODID + ".paladas.titulo");
        g.drawString(font, t, x0 + W / 2 - font.width(t) / 2, y0 + 8, 0xFF7A3E12, false);
        cubeta(g, x0 + 20, y0 + 34, buenas / (float) META);
        // la barra con lo verde y la pala
        int px0 = x0 + 98, py = y0 + 62;
        g.fill(px0 - 2, py - 2, px0 + PISTA + 2, py + 18, 0xFF8C6A3C);
        g.fill(px0, py, px0 + PISTA, py + 16, 0xFFD8BE82);
        int zc = px0 + Math.round(zona * PISTA), zw = Math.round(ancho() * PISTA);
        g.fill(zc - zw / 2, py, zc + zw / 2, py + 16, 0xFF6CC24A);
        g.fill(zc - zw / 2, py, zc + zw / 2, py + 2, 0xFF96DE74);
        int sx = px0 + Math.round(pala() * PISTA);
        pala(g, sx, py - 8);
        // las paladas (puntitos) y el aviso
        for (int i = 0; i < META; i++) {
            int cx = px0 + 22 + i * 19, cy = py + 32;
            g.fill(cx - 5, cy - 5, cx + 5, cy + 5, 0xFF7A5A32);
            g.fill(cx - 4, cy - 4, cx + 4, cy + 4, i < buenas ? 0xFFE9C46A : 0xFFF7EEDC);
        }
        String ayuda = I18n.get(DiaDePlaya.MODID + (fin != 0 ? ".paladas.llena" : ".paladas.ayuda"));
        g.push();
        g.translate(px0 + PISTA / 2.0, py + 46, 0);
        g.scale(0.8F, 0.8F, 1F);
        g.drawString(font, ayuda, -font.width(ayuda) / 2, 0, fin != 0 ? 0xFF2E8B3A : 0xFF5A4630, false);
        g.pop();
        if (aviso != 0 && ahora - aviso < 650) {
            String a = I18n.get(DiaDePlaya.MODID + (bien ? ".paladas.bien" : ".paladas.casi"));
            float sube = (ahora - aviso) / 650F * 8;
            int sacude = bien ? 0 : (int) (Mth.sin((ahora - aviso) / 25F) * 2);
            g.drawString(font, a, px0 + PISTA / 2 - font.width(a) / 2 + sacude, py - 22 - Math.round(sube), bien ? 0xFF2E8B3A : 0xFFD9480F, false);
        }
    }

    /** La cubeta roja con la arena que lleva (de 0 a 1). */
    static void cubeta(G g, int x, int y, float lleno) {
        int w = 60, h = 70;
        // el asa
        for (int i = 0; i <= 20; i++) {
            double a = Math.PI + Math.PI * i / 20.0;
            int ax = x + w / 2 + (int) Math.round(Math.cos(a) * (w / 2 - 4)), ay = y + 14 + (int) Math.round(Math.sin(a) * 14);
            g.fill(ax - 1, ay - 1, ax + 1, ay + 1, 0xFFF6C744);
        }
        for (int r = 0; r < h - 14; r++) {
            float f = r / (float) (h - 14);
            int m = Math.round(f * 7);
            int yy = y + 14 + r;
            g.fill(x + m, yy, x + w - m, yy + 1, r % 18 == 9 ? 0xFFF07A64 : 0xFFDC3A30);
            g.fill(x + m, yy, x + m + 2, yy + 1, 0xFFA82A22);
            g.fill(x + w - m - 2, yy, x + w - m, yy + 1, 0xFFA82A22);
        }
        g.fill(x - 2, y + 12, x + w + 2, y + 16, 0xFFFF8C78);
        // la arena adentro (sube desde abajo) y, llena, un montoncito
        int alto = h - 18, nivel = Math.round(alto * Math.min(1F, lleno));
        for (int r = 0; r < nivel; r++) {
            int yy = y + h - 2 - r;
            float f = (yy - (y + 14)) / (float) (h - 14);
            int m = Math.round(f * 7) + 3;
            g.fill(x + m, yy, x + w - m, yy + 1, (r / 3) % 2 == 0 ? 0xFFD9C08A : 0xFFCDB37C);
        }
        if (lleno >= 1F) {
            for (int r = 0; r < 8; r++) {
                int m = 6 + r * 3;
                g.fill(x + m, y + 15 - r, x + w - m, y + 16 - r, 0xFFD9C08A);
            }
        }
    }

    /** La pala: el palo café y la hoja gris. */
    static void pala(G g, int x, int y) {
        g.fill(x - 1, y, x + 1, y + 16, 0xFF8B5A2B);
        g.fill(x - 3, y, x + 3, y + 2, 0xFF6B4220);
        g.fill(x - 4, y + 16, x + 4, y + 25, 0xFF9AA4AE);
        g.fill(x - 3, y + 25, x + 3, y + 27, 0xFF9AA4AE);
        g.fill(x - 4, y + 16, x - 2, y + 25, 0xFFC7D0D8);
    }
}
