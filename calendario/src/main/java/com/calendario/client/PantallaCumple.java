package com.calendario.client;

import com.calendario.Calendario;
import com.calendario.Fechas;
import com.calendario.Red;
import com.calendario.Registro;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;

import java.time.YearMonth;

import static com.calendario.client.PantallaCalendario.BORDE;
import static com.calendario.client.PantallaCalendario.GRIS;
import static com.calendario.client.PantallaCalendario.PAPEL;
import static com.calendario.client.PantallaCalendario.ROSA;
import static com.calendario.client.PantallaCalendario.TINTA;
import static com.calendario.client.PantallaCalendario.boton;
import static com.calendario.client.PantallaCalendario.dentro;
import static com.calendario.client.PantallaCalendario.icono;
import static com.calendario.client.PantallaCalendario.marco;
import static com.calendario.client.PantallaCalendario.nombreMes;
import static com.calendario.client.PantallaCalendario.recortar;

/** "¿Cuándo es tu cumpleaños?": se elige el mes y el día (sin año) y se guarda en el calendario de todos. */
public class PantallaCumple extends BaseScreen {
    static final int W = 270, H = 214;
    private int mes, dia;
    /** true si se abrió desde el calendario (al cerrar vuelve a él). */
    private final boolean volver;

    public PantallaCumple(boolean volver) {
        super(Component.translatable(Calendario.MODID + ".pregunta.titulo"));
        this.volver = volver;
        this.mes = Cliente.miMes;
        this.dia = Cliente.miDia;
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

    private int diasDelMes() {
        return mes == 0 ? 31 : YearMonth.of(2024, mes).lengthOfMonth();
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        drawBackground(g, mx, my, pt);
        Font font = Minecraft.getInstance().font;
        int x0 = x0(), y0 = y0();
        g.fill(x0 + 4, y0 + 4, x0 + W + 4, y0 + H + 4, 0x66000000);
        g.fill(x0 - 1, y0 - 1, x0 + W + 1, y0 + H + 1, BORDE);
        g.fillGradient(x0, y0, x0 + W, y0 + H, PAPEL, 0xFFF6E3EC);
        // título con pastelito
        icono(g, "pastel", x0 + 10, y0 + 8, 16);
        icono(g, "gorro", x0 + W - 26, y0 + 8, 16);
        String t = I18n.get(Calendario.MODID + ".pregunta.titulo");
        g.drawString(font, t, x0 + W / 2 - font.width(t) / 2, y0 + 10, ROSA, false);
        String sub = I18n.get(Calendario.MODID + ".pregunta.sub");
        g.push();
        g.translate(x0 + W / 2.0, y0 + 23, 0);
        g.scale(0.75F, 0.75F, 1F);
        g.drawString(font, sub, -font.width(sub) / 2, 0, GRIS, false);
        g.pop();
        // meses: 4 x 3
        for (int i = 0; i < 12; i++) {
            int bx = x0 + 10 + (i % 4) * 63, by = y0 + 36 + (i / 4) * 18;
            boolean sel = mes == i + 1, encima = dentro(mx, my, bx, by, 60, 15);
            g.fill(bx, by, bx + 60, by + 15, sel ? ROSA : encima ? 0xFFFFFFFF : 0xFFF1E6CF);
            marco(g, bx, by, 60, 15, sel ? 0xFFB02A5C : BORDE);
            String n = recortar(font, nombreMes(i + 1), 56);
            g.drawString(font, n, bx + 30 - font.width(n) / 2, by + 4, sel ? 0xFFFFFFFF : TINTA, false);
        }
        // días: 7 columnas
        int n = diasDelMes();
        for (int d = 1; d <= 31; d++) {
            int k = d - 1;
            int bx = x0 + 10 + (k % 7) * 36, by = y0 + 94 + (k / 7) * 17;
            boolean vale = d <= n, sel = dia == d && vale, encima = vale && dentro(mx, my, bx, by, 33, 14);
            int fondo = !vale ? 0x22000000 : sel ? ROSA : encima ? 0xFFFFFFFF : 0xFFF7EEDC;
            g.fill(bx, by, bx + 33, by + 14, fondo);
            if (vale) {
                marco(g, bx, by, 33, 14, sel ? 0xFFB02A5C : 0xFFD9C7A2);
            }
            String s = String.valueOf(d);
            g.drawString(font, s, bx + 17 - font.width(s) / 2, by + 3, !vale ? 0xFFCFC4B4 : sel ? 0xFFFFFFFF : TINTA, false);
        }
        // cómo queda
        boolean listo = mes > 0 && dia > 0 && Fechas.valida(dia, mes);
        String vista = listo ? I18n.get(Calendario.MODID + ".pregunta.queda", I18n.get(Calendario.MODID + ".dia_largo", dia, PantallaCalendario.mesEnFrase(mes)))
                : I18n.get(Calendario.MODID + ".pregunta.elige");
        g.drawString(font, vista, x0 + W / 2 - font.width(vista) / 2, y0 + 182, listo ? 0xFF2E7D32 : GRIS, false);
        // botones
        int by = y0 + H - 22;
        boton(g, font, x0 + 10, by, 120, 16, I18n.get(Calendario.MODID + ".pregunta.no"), dentro(mx, my, x0 + 10, by, 120, 16), 0xFFE7E0D2);
        boton(g, font, x0 + W - 130, by, 120, 16, I18n.get(Calendario.MODID + ".pregunta.guardar"), listo && dentro(mx, my, x0 + W - 130, by, 120, 16),
                listo ? 0xFFB9F0C2 : 0xFFDDDDDD);
    }

    private void clic() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Registro.PAGINA.get(), 1.3F, 0.5F));
    }

    @Override
    protected boolean onClick(double mx, double my, int b) {
        if (b != 0) {
            return superClick(mx, my, b);
        }
        int x0 = x0(), y0 = y0();
        for (int i = 0; i < 12; i++) {
            int bx = x0 + 10 + (i % 4) * 63, by = y0 + 36 + (i / 4) * 18;
            if (dentro(mx, my, bx, by, 60, 15)) {
                mes = i + 1;
                if (dia > diasDelMes()) {
                    dia = 0;
                }
                clic();
                return true;
            }
        }
        for (int d = 1; d <= diasDelMes(); d++) {
            int k = d - 1;
            int bx = x0 + 10 + (k % 7) * 36, by = y0 + 94 + (k / 7) * 17;
            if (dentro(mx, my, bx, by, 33, 14)) {
                dia = d;
                clic();
                return true;
            }
        }
        int by = y0 + H - 22;
        if (dentro(mx, my, x0 + 10, by, 120, 16)) {
            Red.NET.toServer(new Red.MiCumple(0, 0));
            cerrar();
            return true;
        }
        if (mes > 0 && dia > 0 && Fechas.valida(dia, mes) && dentro(mx, my, x0 + W - 130, by, 120, 16)) {
            Red.NET.toServer(new Red.MiCumple(dia, mes));
            Cliente.miDia = dia;
            Cliente.miMes = mes;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Registro.CUMPLE.get(), 1.0F, 0.6F));
            cerrar();
            return true;
        }
        return superClick(mx, my, b);
    }

    /**
     * La pregunta al entrar no se salta con Escape (ni por accidente): hay que elegir la fecha o «Prefiero no decirlo». Si se abrió
     * desde el calendario (para cambiar la fecha), Escape regresa al calendario sin cambiar nada.
     */
    @Override
    public boolean shouldCloseOnEsc() {
        return volver;
    }

    @Override
    public void onClose() {
        if (volver) {
            cerrar();
        }
    }

    private void cerrar() {
        if (volver) {
            Cliente.abrir(new PantallaCalendario());
        } else {
            Cliente.abrir(null);
        }
    }

    // para la prueba con fotos
    void poner(int dia, int mes) {
        this.dia = dia;
        this.mes = mes;
    }
}
