package com.calendario.client;

import com.calendario.Calendario;
import com.calendario.Fechas;
import com.calendario.Fechas.Cosa;
import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Evento;
import com.calendario.Fechas.Fiesta;
import com.calendario.Registro;
import com.calendario.plat.Ids;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * El calendario abierto: arriba el dibujo del mes con su nombre y flechas, abajo los días (hoy marcado, con pastelitos en los
 * cumpleaños y dibujitos en las fechas importantes) y a la derecha lo que viene pronto (o lo de un día, si le das clic).
 */
public class PantallaCalendario extends BaseScreen {
    static final ResourceLocation GUI = Ids.rl(Calendario.MODID, "textures/gui/calendario.png");
    static final ResourceLocation MESES = Ids.rl(Calendario.MODID, "textures/gui/meses.png");
    static final int W = 340, H = 226;
    static final int PAPEL = 0xFFFBF4E2, BORDE = 0xFFB89B6A, TINTA = 0xFF3B2F25, GRIS = 0xFF9A8F80, ROSA = 0xFFE0457B, AZUL = 0xFF3D7BD9;
    /** Los dibujitos de gui/calendario.png (16x16, en el orden del atlas). */
    static final List<String> ICONOS = List.of("pastel", "fuegos", "corazon", "flor", "gota", "tierra", "libro", "ramo", "pico", "hoja", "pez", "nota",
            "manos", "paloma", "huella", "calabaza", "cempasuchil", "estrella", "arbol", "evento", "izq", "der", "aro", "gorro");

    private int ano, mes;
    private LocalDate elegido;
    private final LocalDate hoy = LocalDate.now();

    public PantallaCalendario() {
        super(Component.translatable(Calendario.MODID + ".titulo"));
        ano = hoy.getYear();
        mes = hoy.getMonthValue();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int x0() {
        return (width - W) / 2;
    }

    private int y0() {
        return (height - H) / 2 + 4;
    }

    static void icono(G g, String nombre, int x, int y, int tam) {
        int i = Math.max(0, ICONOS.indexOf(nombre));
        g.blit(GUI, x, y, tam, tam, (i % 16) * 16, (i / 16) * 16, 16, 16, 256, 256);
    }

    static String nombreMes(int m) {
        return I18n.get(Calendario.MODID + ".mes." + m);
    }

    /** El mes dentro de una frase ("27 de febrero": en español con minúscula). */
    static String mesEnFrase(int m) {
        return I18n.get(Calendario.MODID + ".mes_frase." + m);
    }

    /** Lo que hay en un día: [icono, texto]. */
    static List<String[]> cosasDe(LocalDate d) {
        List<String[]> l = new ArrayList<>();
        for (Cumple c : Cliente.cumples) {
            if (Fechas.esHoy(d, c.dia(), c.mes())) {
                l.add(new String[]{"pastel", I18n.get(Calendario.MODID + ".cumple_de", c.nombre())});
            }
        }
        for (Fiesta f : Fechas.fiestasDe(d.getDayOfMonth(), d.getMonthValue())) {
            l.add(new String[]{f.icono(), I18n.get(Calendario.MODID + ".fiesta." + f.clave())});
        }
        for (Evento e : Cliente.eventos) {
            if (Fechas.esHoy(d, e.dia(), e.mes())) {
                l.add(new String[]{"evento", e.texto()});
            }
        }
        return l;
    }

    static String fechaLarga(LocalDate d) {
        return I18n.get(Calendario.MODID + ".dia_largo", d.getDayOfMonth(), mesEnFrase(d.getMonthValue()));
    }

    private LocalDate inicio() {
        LocalDate primero = LocalDate.of(ano, mes, 1);
        return primero.minusDays(primero.getDayOfWeek().getValue() - 1);
    }

    // ------------------------------------------------------------------------------------------------ dibujo

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        if (raton != null) {
            mx = raton[0];
            my = raton[1];
        }
        drawBackground(g, mx, my, pt);
        Font font = Minecraft.getInstance().font;
        int x0 = x0(), y0 = y0();
        // sombra, hoja de papel y borde
        g.fill(x0 + 4, y0 + 4, x0 + W + 4, y0 + H + 4, 0x66000000);
        g.fill(x0 - 1, y0 - 1, x0 + W + 1, y0 + H + 1, BORDE);
        g.fillGradient(x0, y0, x0 + W, y0 + H, PAPEL, 0xFFF3E7CB);
        // el dibujo del mes (164x19 al doble)
        g.blit(MESES, x0 + 6, y0 + 8, 328, 38, 0, (mes - 1) * 20, 164, 19, 256, 256);
        g.fill(x0 + 6, y0 + 46, x0 + 334, y0 + 47, BORDE);
        // los aros del calendario
        for (int i = 0; i < 14; i++) {
            icono(g, "aro", x0 + 14 + i * 23, y0 - 9, 16);
        }
        // nombre del mes y año (más grande, con sombra)
        String titulo = nombreMes(mes) + " " + ano;
        g.push();
        g.translate(x0 + W / 2.0, y0 + 19, 0);
        g.scale(1.6F, 1.6F, 1F);
        int tw = font.width(titulo);
        g.drawString(font, titulo, -tw / 2 + 1, 1, 0xAA000000, false);
        g.drawString(font, titulo, -tw / 2, 0, 0xFFFFFFFF, false);
        g.pop();
        // flechas
        boolean sobreIzq = dentro(mx, my, x0 + 10, y0 + 15, 22, 22), sobreDer = dentro(mx, my, x0 + W - 32, y0 + 15, 22, 22);
        if (sobreIzq) {
            g.fill(x0 + 10, y0 + 15, x0 + 32, y0 + 37, 0x55FFFFFF);
        }
        if (sobreDer) {
            g.fill(x0 + W - 32, y0 + 15, x0 + W - 10, y0 + 37, 0x55FFFFFF);
        }
        icono(g, "izq", x0 + 13, y0 + 18, 16);
        icono(g, "der", x0 + W - 29, y0 + 18, 16);
        // días de la semana
        int gx = x0 + 8, gy = y0 + 62, cw = 32, ch = 26;
        for (int i = 0; i < 7; i++) {
            String d = I18n.get(Calendario.MODID + ".dia." + (i + 1));
            int col = i >= 5 ? ROSA : TINTA;
            g.drawString(font, d, gx + i * cw + cw / 2 - font.width(d) / 2, y0 + 51, col, false);
        }
        // la cuadrícula
        LocalDate d = inicio();
        LocalDate sobre = null;
        for (int k = 0; k < 42; k++, d = d.plusDays(1)) {
            int cx = gx + (k % 7) * cw, cy = gy + (k / 7) * ch;
            boolean esteMes = d.getMonthValue() == mes;
            boolean finde = k % 7 >= 5;
            int fondo = !esteMes ? 0x22B89B6A : finde ? 0x33F2B8C6 : 0x44FFFFFF;
            g.fill(cx + 1, cy + 1, cx + cw - 1, cy + ch - 1, fondo);
            boolean esHoy = d.equals(hoy), esElegido = d.equals(elegido), encima = dentro(mx, my, cx, cy, cw, ch);
            if (encima) {
                sobre = d;
                g.fill(cx + 1, cy + 1, cx + cw - 1, cy + ch - 1, 0x33FFFFFF);
            }
            if (esHoy) {
                marco(g, cx + 1, cy + 1, cw - 2, ch - 2, ROSA);
                marco(g, cx + 2, cy + 2, cw - 4, ch - 4, 0x88E0457B);
            } else if (esElegido) {
                marco(g, cx + 1, cy + 1, cw - 2, ch - 2, AZUL);
            }
            String num = String.valueOf(d.getDayOfMonth());
            int color = !esteMes ? 0xFFC4B8A6 : esHoy ? ROSA : finde ? 0xFFB0506E : TINTA;
            g.drawString(font, num, cx + 4, cy + 3, color, false);
            List<String[]> cosas = cosasDe(d);
            for (int i = 0; i < Math.min(2, cosas.size()); i++) {
                icono(g, cosas.get(i)[0], cx + cw - 13 - i * 11, cy + ch - 13, 12);
            }
            if (cosas.size() > 2) {
                g.drawString(font, "+", cx + 4, cy + ch - 10, GRIS, false);
            }
        }
        lateral(g, font, x0 + 238, y0 + 50, mx, my);
        if (sobre != null) {
            List<String[]> cosas = cosasDe(sobre);
            List<Component> lineas = new ArrayList<>();
            lineas.add(Component.literal(fechaLarga(sobre)).withStyle(ChatFormatting.YELLOW));
            for (String[] c : cosas) {
                lineas.add(Component.literal(c[1]));
            }
            if (cosas.isEmpty() && sobre.equals(hoy)) {
                lineas.add(Component.translatable(Calendario.MODID + ".hoy_texto").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            g.renderTooltip(font, lineas, mx, my);
        }
    }

    /** La columna de la derecha: lo que viene pronto, o lo del día elegido. Los nombres largos se parten en renglones (nunca «…»). */
    private void lateral(G g, Font font, int x, int y, int mx, int my) {
        g.fill(x - 4, y - 2, x - 3, y + 166, BORDE);
        List<String[]> filas = new ArrayList<>();
        String titulo;
        boolean dia = elegido != null;
        if (dia) {
            titulo = fechaLarga(elegido);
            for (String[] c : cosasDe(elegido)) {
                filas.add(new String[]{c[0], c[1], ""});
            }
            if (filas.isEmpty()) {
                filas.add(new String[]{"", I18n.get(Calendario.MODID + ".nada"), ""});
            }
        } else {
            titulo = I18n.get(Calendario.MODID + ".proximas");
            for (Cosa c : Fechas.proximas(hoy, Cliente.cumples, Cliente.eventos, 6)) {
                String texto = c.tipo() == Cosa.CUMPLE ? I18n.get(Calendario.MODID + ".cumple_de", c.texto())
                        : c.tipo() == Cosa.FIESTA ? I18n.get(Calendario.MODID + ".fiesta." + c.texto()) : c.texto();
                long dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, c.fecha());
                String cuando = dias == 0 ? I18n.get(Calendario.MODID + ".hoy_texto") : dias == 1 ? I18n.get(Calendario.MODID + ".manana")
                        : I18n.get(Calendario.MODID + ".en_dias", dias);
                filas.add(new String[]{c.icono(), texto, cuando + " · " + c.fecha().getDayOfMonth() + " " + nombreMes(c.fecha().getMonthValue())
                        .substring(0, Math.min(3, nombreMes(c.fecha().getMonthValue()).length())).toLowerCase()});
            }
        }
        g.drawString(font, recortar(font, titulo, dia ? 84 : 94), x, y, 0xFF9A5B1E, false);
        int fy = y + 14, limite = y + 147; // los botones empiezan en y + 150
        for (String[] f : filas) {
            int tx = f[0].isEmpty() ? x : x + 15, ancho = 94 - (tx - x);
            int alto;
            if (dia) {
                // lo del día: hasta 3 renglones de letra normal
                List<String> lineas = hasta(font, partir(font, f[1], ancho), 3, ancho);
                alto = Math.max(16, lineas.size() * 10 + 6);
                if (fy + alto > limite) {
                    break;
                }
                for (int i = 0; i < lineas.size(); i++) {
                    g.drawString(font, lineas.get(i), tx, fy + 2 + i * 10, TINTA, false);
                }
            } else {
                // lo que viene: un renglón (si no cabe, con la letra un poco más chica) o dos renglones chiquitos; abajo cuándo
                alto = 22;
                if (fy + alto > limite) {
                    break;
                }
                int w1 = font.width(f[1]);
                float s = w1 <= ancho ? 1F : w1 * 0.8F <= ancho ? 0.8F : 0.72F;
                List<String> lineas = s >= 0.8F ? List.of(f[1]) : hasta(font, partir(font, f[1], (int) (ancho / s)), 2, (int) (ancho / s));
                int ly = lineas.size() > 1 ? fy : fy + 1;
                for (String linea : lineas) {
                    texto(g, font, linea, tx, ly, s, TINTA);
                    ly += lineas.size() > 1 ? 7 : 10;
                }
                if (!f[2].isEmpty()) {
                    texto(g, font, f[2], tx, lineas.size() > 1 ? fy + 14 : fy + 11, 0.75F, GRIS);
                }
            }
            if (!f[0].isEmpty()) {
                icono(g, f[0], x, fy, 12);
            }
            fy += alto;
        }
        // botones de abajo
        boton(g, font, x, y + 150, 30, 16, I18n.get(Calendario.MODID + ".boton.hoy"), dentro(mx, my, x, y + 150, 30, 16), 0xFFE8D9B5);
        boton(g, font, x + 33, y + 150, 62, 16, I18n.get(Calendario.MODID + ".boton.mi_cumple"), dentro(mx, my, x + 33, y + 150, 62, 16), 0xFFF7C6D9);
        if (elegido != null) {
            boolean sobreX = dentro(mx, my, x + 86, y - 2, 10, 10);
            g.drawString(font, "×", x + 88, y, sobreX ? ROSA : GRIS, false);
        }
    }

    /** Parte un texto en renglones de un ancho (por palabras; una palabra que no cabe sola se corta). */
    static List<String> partir(Font font, String s, int ancho) {
        List<String> out = new ArrayList<>();
        String linea = "";
        for (String palabra : s.split(" ")) {
            String prueba = linea.isEmpty() ? palabra : linea + " " + palabra;
            if (font.width(prueba) <= ancho) {
                linea = prueba;
                continue;
            }
            if (!linea.isEmpty()) {
                out.add(linea);
            }
            linea = font.width(palabra) <= ancho ? palabra : recortar(font, palabra, ancho);
        }
        if (!linea.isEmpty()) {
            out.add(linea);
        }
        return out;
    }

    /** Deja como mucho {@code max} renglones (lo que sobra se junta en el último, recortado). */
    static List<String> hasta(Font font, List<String> lineas, int max, int ancho) {
        if (lineas.size() <= max) {
            return lineas;
        }
        List<String> out = new ArrayList<>(lineas.subList(0, max - 1));
        out.add(recortar(font, String.join(" ", lineas.subList(max - 1, lineas.size())), ancho));
        return out;
    }

    static void texto(G g, Font font, String s, int x, int y, float esc, int color) {
        if (esc == 1F) {
            g.drawString(font, s, x, y, color, false);
            return;
        }
        g.push();
        g.translate(x, y, 0);
        g.scale(esc, esc, 1F);
        g.drawString(font, s, 0, 0, color, false);
        g.pop();
    }

    static String recortar(Font font, String s, int ancho) {
        if (font.width(s) <= ancho) {
            return s;
        }
        while (s.length() > 1 && font.width(s + "…") > ancho) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }

    static void marco(G g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    static void boton(G g, Font font, int x, int y, int w, int h, String texto, boolean encima, int color) {
        g.fill(x, y + 1, x + w, y + h + 1, 0x55000000);
        g.fill(x, y, x + w, y + h, encima ? 0xFFFFFFFF : color);
        marco(g, x, y, w, h, encima ? ROSA : BORDE);
        int tw = font.width(texto);
        if (tw <= w - 4) {
            g.drawString(font, texto, x + w / 2 - tw / 2, y + (h - 8) / 2, TINTA, false);
            return;
        }
        // si no cabe (por ejemplo "Today" en inglés), la letra se achica un poco en vez de cortarse
        float s = (w - 4F) / tw;
        if (s < 0.72F) {
            String t = recortar(font, texto, (int) ((w - 4) / 0.72F));
            tw = font.width(t);
            texto = t;
            s = 0.72F;
        }
        g.push();
        g.translate(x + w / 2.0, y + h / 2.0, 0);
        g.scale(s, s, 1F);
        g.drawString(font, texto, -tw / 2, -4, TINTA, false);
        g.pop();
    }

    static boolean dentro(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------------------------------------ clics y teclas

    private void sonido() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Registro.PAGINA.get(), 1.1F, 0.6F));
    }

    void cambiarMes(int delta) {
        mes += delta;
        if (mes < 1) {
            mes = 12;
            ano--;
        } else if (mes > 12) {
            mes = 1;
            ano++;
        }
        sonido();
    }

    @Override
    protected boolean onClick(double mx, double my, int b) {
        if (b != 0) {
            return superClick(mx, my, b);
        }
        int x0 = x0(), y0 = y0();
        if (dentro(mx, my, x0 + 10, y0 + 15, 22, 22)) {
            cambiarMes(-1);
            return true;
        }
        if (dentro(mx, my, x0 + W - 32, y0 + 15, 22, 22)) {
            cambiarMes(1);
            return true;
        }
        int x = x0 + 238, y = y0 + 50;
        if (dentro(mx, my, x, y + 150, 30, 16)) {
            ano = hoy.getYear();
            mes = hoy.getMonthValue();
            elegido = null;
            sonido();
            return true;
        }
        if (dentro(mx, my, x + 33, y + 150, 62, 16)) {
            Cliente.abrir(new PantallaCumple(true));
            return true;
        }
        if (elegido != null && dentro(mx, my, x + 86, y - 2, 10, 10)) {
            elegido = null;
            return true;
        }
        int gx = x0 + 8, gy = y0 + 62;
        if (dentro(mx, my, gx, gy, 7 * 32, 6 * 26)) {
            int k = (int) ((my - gy) / 26) * 7 + (int) ((mx - gx) / 32);
            LocalDate d = inicio().plusDays(k);
            elegido = d.equals(elegido) ? null : d;
            if (d.getMonthValue() != mes) {
                ano = d.getYear();
                mes = d.getMonthValue();
            }
            sonido();
            return true;
        }
        return superClick(mx, my, b);
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 263) { // flecha izquierda
            cambiarMes(-1);
            return true;
        }
        if (key == 262) { // flecha derecha
            cambiarMes(1);
            return true;
        }
        return superKey(key, scan, mods);
    }

    @Override
    protected boolean onScroll(double x, double y, double delta) {
        cambiarMes(delta > 0 ? -1 : 1);
        return true;
    }

    // para la prueba con fotos
    /** Dónde está el "ratón" en las fotos (null = el de verdad; lejos = sin letrero encima de la cuadrícula). */
    static int[] raton;

    void ir(int ano, int mes, LocalDate elegido) {
        this.ano = ano;
        this.mes = mes;
        this.elegido = elegido;
    }

    /** El centro de la casilla de un día del mes que se ve. */
    int[] centroDe(LocalDate d) {
        long k = java.time.temporal.ChronoUnit.DAYS.between(inicio(), d);
        return new int[]{x0() + 8 + (int) (k % 7) * 32 + 16, y0() + 62 + (int) (k / 7) * 26 + 13};
    }
}
