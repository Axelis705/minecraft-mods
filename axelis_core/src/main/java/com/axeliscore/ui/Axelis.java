package com.axeliscore.ui;

import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * El estilo "Axelis": la interfaz propia de los mods nuevos (API 17). Sale del logo de Axelis: paneles de cristal ahumado que dejan
 * ver el mundo, guías punteadas en las esquinas, el diamante como marca (cursor, pestaña, rareza, balas...), dos letras propias
 * ({@link #NEGRA} para nombres y títulos, {@link #FINA} para todo lo demás) e iconos de pixel art.
 * <p>
 * Es opcional: una pantalla lo usa con {@link Theme#AXELIS} (o {@link Theme#axelis(int)} con otro color de acento) y todo lo que
 * dibuja el Core dentro de ella cambia solo (panel, botones, pestañas, listas, barras, cuadros de información y la letra). Para lo que
 * un mod dibuja por su cuenta en la pantalla de juego (con {@code Hud.add}) están estos pinceles:
 * <pre>
 *     Axelis.panel(g, x, y, 132, 92, 17, 1F, 1F);                       // cristal con cabecera de 17 px
 *     Axelis.etiqueta(g, "Granja de Axelis", x + 8, y + 6, Axelis.GRIS); // mayúsculas espaciadas
 *     Axelis.negra(g, "OLEADA 5", x + 22, y + 23, Axelis.BLANCO);        // letra gruesa
 *     Axelis.texto(g, "Cultivos", x + 20, y + 60, Axelis.GRIS);          // letra fina
 *     Axelis.icono(g, x + 7, y + 58, Axelis.Icono.BROTE, 1F);
 *     Axelis.barra(g, x + 8, y + 70, 116, 2, 1F, Axelis.VERDE);
 *     Axelis.diamante(g, x, y + 30, 3, Axelis.ORO, 1F);
 * </pre>
 * Las letras y los iconos se generan con {@code herramientas/estilo_axelis.py}.
 */
public final class Axelis {
    private Axelis() {
    }

    /** Las dos letras (assets/axelis_core/font). */
    public static final ResourceLocation FINA = Ids.core("fina"), NEGRA = Ids.core("negra");
    public static final ResourceLocation ICONOS = Ids.core("textures/gui/axelis_iconos.png"), TRAMA = Ids.core("textures/gui/axelis_trama.png");

    public static final int TINTA = 0xFF0B0C12, NEGRO = 0xFF07070B, BLANCO = 0xFFF4F0E8, GRIS = 0xFFB4AFC0, TENUE = 0xFF7C778C,
            ORO = 0xFFF2C14E, ORO_CLARO = 0xFFFFE596, ORO_SOMBRA = 0xFFB8822E, ROJO = 0xFFE0524A, ROJO_CLARO = 0xFFFF8B6B,
            ROJO_SOMBRA = 0xFF9A2C3C, VERDE = 0xFF7BD66A, VERDE_SOMBRA = 0xFF3E8F4F, ROSA = 0xFFF08CAE, AZUL = 0xFF6FC3E8,
            MORADO = 0xFFB58CF0;

    /** Los iconos del atlas (9x9; el logo 11x10), en el orden de {@code herramientas/estilo_axelis.py}. */
    public enum Icono {
        MONEDA, CORAZON, ESCUDO, BROTE, CANDADO, ESPADA, ESTRELLA, CALAVERA, PLUMA, RELOJ, PALOMITA, LOGO
    }

    // ------------------------------------------------------------------------------------------------ la letra

    private static final Style FINA_ST = estilo(FINA), NEGRA_ST = estilo(NEGRA);

    private static Style estilo(ResourceLocation id) {
        //#if MC >= 1.21.9
        //$$ return Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(id));
        //#else
        return Style.EMPTY.withFont(id);
        //#endif
    }

    /** Cuántos "dibujando con el estilo Axelis" hay abiertos: mientras sea mayor que cero, todo el texto del Core sale con la Fina. */
    private static int activo;

    /** Desde aquí y hasta {@link #salir}, lo que dibuje el Core usa la letra y las piezas del estilo. Siempre con try/finally. */
    public static void entrar() {
        activo++;
    }

    public static void salir() {
        if (activo > 0) {
            activo--;
        }
    }

    public static boolean activo() {
        return activo > 0;
    }

    /** Por si algo falló a medio dibujo: se llama al empezar cada cuadro. */
    public static void reiniciar() {
        activo = 0;
    }

    public static MutableComponent fina(String s) {
        return Component.literal(s).withStyle(FINA_ST);
    }

    public static MutableComponent negra(String s) {
        return Component.literal(s.toUpperCase(Locale.ROOT)).withStyle(NEGRA_ST);
    }

    /** El mismo texto con la letra Fina (lo que ya traiga su propia letra la conserva). */
    public static Component fina(Component c) {
        return Component.empty().withStyle(FINA_ST).append(c);
    }

    /**
     * ¿Esto es de un mod con el estilo Axelis ({@code AxelisCore.estiloAxelis(MODID)})? Se le pasa el nombre interno de una criatura,
     * bloque u objeto ({@code getDescriptionId()}: "entity.mimod.jefe", "block.mimod.mesa"...).
     */
    public static boolean deId(String descriptionId) {
        if (descriptionId == null) {
            return false;
        }
        int a = descriptionId.indexOf('.'), b = descriptionId.indexOf('.', a + 1);
        return a > 0 && b > a && com.axeliscore.AxelisCore.esAxelis(descriptionId.substring(a + 1, b));
    }

    /** ¿Esta criatura es de un mod con el estilo Axelis? */
    public static boolean de(net.minecraft.world.entity.Entity e) {
        return e != null && deId(e.getType().getDescriptionId());
    }

    public static int ancho(String s) {
        return Ui.font().width(fina(s));
    }

    public static int anchoNegra(String s) {
        return Ui.font().width(negra(s));
    }

    /** Texto con la Fina (sin sombra). Devuelve dónde termina. */
    public static int texto(G g, String s, int x, int y, int col) {
        Component c = fina(s);
        g.drawString(Ui.font(), c, x, y, col, false);
        return x + Ui.font().width(c);
    }

    public static int textoDer(G g, String s, int xDer, int y, int col) {
        return texto(g, s, xDer - ancho(s), y, col);
    }

    public static int textoCentro(G g, String s, int cx, int y, int col) {
        return texto(g, s, cx - ancho(s) / 2, y, col);
    }

    /** Texto con la Negra (siempre en mayúsculas; mide 10 de alto). */
    public static int negra(G g, String s, int x, int y, int col) {
        Component c = negra(s);
        g.drawString(Ui.font(), c, x, y, col, false);
        return x + Ui.font().width(c);
    }

    public static int negraDer(G g, String s, int xDer, int y, int col) {
        return negra(g, s, xDer - anchoNegra(s), y, col);
    }

    public static int negraCentro(G g, String s, int cx, int y, int col) {
        return negra(g, s, cx - anchoNegra(s) / 2, y, col);
    }

    /** Etiqueta: Fina en mayúsculas con las letras separadas 2 px (como "STUDIO" en el logo). */
    public static int etiqueta(G g, String s, int x, int y, int col) {
        return etiqueta(g, s, x, y, col, 2);
    }

    public static int etiqueta(G g, String s, int x, int y, int col, int sep) {
        s = s.toUpperCase(Locale.ROOT);
        Font f = Ui.font();
        for (int i = 0; i < s.length();) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Component c = fina(new String(Character.toChars(cp)));
            g.drawString(f, c, x, y, col, false);
            x += f.width(c) + sep;
        }
        return x - sep;
    }

    /** Etiqueta con contorno oscuro (para lo que va encima del mundo sin panel). */
    public static int etiquetaContorno(G g, String s, int x, int y, int col, int sep, float a) {
        int b = Ui.alpha(NEGRO, 0.70F * a);
        int[] fin = {0};
        g.junto(() -> {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) {
                        etiqueta(g, s, x + dx, y + dy, b, sep);
                    }
                }
            }
            fin[0] = etiqueta(g, s, x, y, Ui.alpha(col, a), sep);
        });
        return fin[0];
    }

    public static int anchoEtiqueta(String s, int sep) {
        s = s.toUpperCase(Locale.ROOT);
        return ancho(s) + sep * Math.max(0, s.codePointCount(0, s.length()) - 1);
    }

    public static int etiquetaDer(G g, String s, int xDer, int y, int col) {
        return etiqueta(g, s, xDer - anchoEtiqueta(s, 2), y, col, 2);
    }

    public static int etiquetaCentro(G g, String s, int cx, int y, int col, int sep) {
        return etiqueta(g, s, cx - anchoEtiqueta(s, sep) / 2, y, col, sep);
    }

    /**
     * Texto con contorno oscuro, para lo que va encima del mundo sin panel (nombre del jefe, números de daño). {@code c} se arma con
     * {@link #fina(String)} o {@link #negra(String)}.
     */
    public static void contorno(G g, Component c, int x, int y, int col, float a) {
        Font f = Ui.font();
        int b = Ui.alpha(NEGRO, 0.70F * a);
        g.junto(() -> {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) {
                        g.drawString(f, c, x + dx, y + dy, b, false);
                    }
                }
            }
            g.drawString(f, c, x, y, Ui.alpha(col, a), false);
        });
    }

    // ------------------------------------------------------------------------------------------------ piezas

    /** Línea de 1 px por dentro del rectángulo, sin los cuatro pixeles de las esquinas. */
    public static void marco(G g, int x, int y, int w, int h, int c) {
        g.fill(x + 1, y, x + w - 1, y + 1, c);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    /** Relleno con las esquinas recortadas. */
    public static void cristal(G g, int x, int y, int w, int h, int c) {
        g.fill(x + 1, y, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    /**
     * Panel de cristal ahumado. {@code cab}: alto de la cabecera más oscura (0 = sin cabecera); {@code a}: opacidad (0..1, para que
     * aparezca suave); {@code guias}: cuánto han salido las guías punteadas de las esquinas (0..1; 0 = sin guías).
     */
    public static void panel(G g, int x, int y, int w, int h, int cab, float a, float guias) {
        a = Math.max(0, Math.min(1, a));
        marco(g, x - 1, y - 1, w + 2, h + 2, Ui.alpha(NEGRO, 0.35F * a));
        cristal(g, x, y, w, h, Ui.alpha(TINTA, 0.72F * a));
        if (cab > 0) {
            int c = Ui.alpha(NEGRO, 0.30F * a);
            g.fill(x + 1, y + 1, x + w - 1, y + cab, c);
            // la orilla de la cabecera, tramada a mano
            for (int i = x + 1; i < x + w - 1; i += 16) {
                int seg = Math.min(16, x + w - 1 - i);
                g.blitTint(TRAMA, i, y + cab, seg, 3, 0, 0, seg, 3, 16, 3, c);
            }
        }
        marco(g, x, y, w, h, Ui.alpha(BLANCO, 0.26F * a));
        int m = Ui.alpha(BLANCO, 0.75F * a);
        int r = x + w - 1, b = y + h - 1;
        g.fill(x + 1, y, x + 5, y + 1, m);
        g.fill(x, y + 1, x + 1, y + 5, m);
        g.fill(r - 4, y, r, y + 1, m);
        g.fill(r, y + 1, r + 1, y + 5, m);
        g.fill(x + 1, b, x + 5, b + 1, m);
        g.fill(x, b - 4, x + 1, b, m);
        g.fill(r - 4, b, r, b + 1, m);
        g.fill(r, b - 4, r + 1, b, m);
        if (guias > 0.01F) {
            puntas(g, x, y, w, h, a, guias);
        }
    }

    /** Las guías punteadas que se salen de las esquinas de un rectángulo (como la cuadrícula del logo). */
    public static void puntas(G g, int x, int y, int w, int h, float a, float largo) {
        int n = Math.round(3 * Math.max(0, Math.min(1, largo)));
        int c = Ui.alpha(BLANCO, 0.55F * a), s = Ui.alpha(NEGRO, 0.35F * a);
        int r = x + w - 1, b = y + h - 1;
        for (int i = 1; i <= n; i++) {
            int k = i * 2;
            int[][] p = {{x - k, y}, {r + k, y}, {x - k, b}, {r + k, b}, {x, y - k}, {r, y - k}, {x, b + k}, {r, b + k}};
            for (int[] q : p) {
                g.fill(q[0] + 1, q[1] + 1, q[0] + 2, q[1] + 2, s);
                g.fill(q[0], q[1], q[0] + 1, q[1] + 1, c);
            }
        }
    }

    /** Línea que separa (por ejemplo la cabecera): fina por dentro y con tres puntos que se salen a cada lado. */
    public static void guia(G g, int x0, int x1, int y, float a, boolean puntas) {
        g.fill(x0, y, x1, y + 1, Ui.alpha(BLANCO, 0.20F * a));
        if (puntas) {
            int c = Ui.alpha(BLANCO, 0.55F * a);
            for (int k = 2; k <= 6; k += 2) {
                g.fill(x0 - k, y, x0 - k + 1, y + 1, c);
                g.fill(x1 - 1 + k, y, x1 + k, y + 1, c);
            }
        }
    }

    /** Puntitos entre un nombre y su valor ("Precio ......... 24"). */
    public static void puntos(G g, int x0, int x1, int y, int c) {
        for (int x = x0 + ((3 - x0 % 3) % 3); x < x1; x += 3) {
            g.fill(x, y, x + 1, y + 1, c);
        }
    }

    /** El diamante dorado del logo, con su contorno. {@code r}: radio (1 a 4 se ven bien). */
    public static void diamante(G g, int cx, int cy, int r, int color, float a) {
        diamante(g, cx, cy, r, color, Ui.mix(color, 0xFFFFFFFF, 0.45F), Ui.mix(color, 0xFF000000, 0.32F), a);
    }

    /** Diamante como gema de tres tonos (color, luz arriba a la izquierda, sombra abajo a la derecha). */
    public static void diamante(G g, int cx, int cy, int r, int color, int luz, int sombra, float a) {
        if (a <= 0.01F) {
            return;
        }
        int o = Ui.alpha(NEGRO, 0.85F * a);
        for (int dy = -r - 1; dy <= r + 1; dy++) {
            int m = r + 1 - Math.abs(dy);
            g.fill(cx - m, cy + dy, cx + m + 1, cy + dy + 1, o);
        }
        int c = Ui.alpha(color, a), cl = Ui.alpha(luz, a), cs = Ui.alpha(sombra, a);
        for (int dy = -r; dy <= r; dy++) {
            int m = r - Math.abs(dy);
            g.fill(cx - m, cy + dy, cx + m + 1, cy + dy + 1, c);
            if (r <= 1) {
                continue;
            }
            // filo de luz arriba a la izquierda y de sombra abajo a la derecha
            for (int dx = -m; dx <= m; dx++) {
                int d = Math.abs(dx) + Math.abs(dy);
                if (d >= r - 1) {
                    if (dx + dy < 0) {
                        g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, cl);
                    } else if (dx + dy > 0) {
                        g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, cs);
                    }
                }
            }
        }
        if (r == 1) {
            g.fill(cx, cy - 1, cx + 1, cy, cl);
        }
    }

    /** Diamante hueco (apagado, por hacer, fase que falta). */
    public static void diamanteHueco(G g, int cx, int cy, int r, int color, float a) {
        int o = Ui.alpha(NEGRO, 0.85F * a), c = Ui.alpha(color, a);
        for (int dy = -r - 1; dy <= r + 1; dy++) {
            int m = r + 1 - Math.abs(dy);
            g.fill(cx - m, cy + dy, cx + m + 1, cy + dy + 1, o);
        }
        for (int dy = -r; dy <= r; dy++) {
            int m = r - Math.abs(dy);
            g.fill(cx - m, cy + dy, cx - m + 1, cy + dy + 1, c);
            g.fill(cx + m, cy + dy, cx + m + 1, cy + dy + 1, c);
        }
    }

    /** Un icono del atlas en (x, y). */
    public static void icono(G g, int x, int y, Icono ic, float a) {
        int n = ic.ordinal();
        g.blitTint(ICONOS, x, y, 12, 12, (n % 8) * 16, (n / 8) * 16, 12, 12, 128, 64, Ui.alpha(0xFFFFFFFF, a));
    }

    /** El logo (la A con diamante, 11x10) teñido. */
    public static void logo(G g, int x, int y, int color) {
        int n = Icono.LOGO.ordinal();
        g.blitTint(ICONOS, x, y, 12, 12, (n % 8) * 16, (n / 8) * 16, 12, 12, 128, 64, color);
    }

    /** Barra delgada: pista clara, relleno de color con filo de luz arriba (y de sombra abajo si mide 4 o más). */
    public static void barra(G g, int x, int y, int w, int h, float frac, int color) {
        barra(g, x, y, w, h, frac, color, 0F, 1F);
    }

    /** Igual, con el pedazo "recién perdido" en blanco ({@code golpe}, 0..1 del ancho) y opacidad. */
    public static void barra(G g, int x, int y, int w, int h, float frac, int color, float golpe, float a) {
        frac = Math.max(0, Math.min(1, frac));
        g.fill(x, y, x + w, y + h, Ui.alpha(BLANCO, 0.14F * a));
        int n = Math.round(w * frac);
        if (n > 0) {
            g.fill(x, y, x + n, y + h, Ui.alpha(color, a));
            if (h >= 3) {
                g.fill(x, y, x + n, y + 1, Ui.alpha(Ui.mix(color, 0xFFFFFFFF, 0.38F), a));
            }
            if (h >= 4) {
                g.fill(x, y + h - 1, x + n, y + h, Ui.alpha(Ui.mix(color, 0xFF000000, 0.32F), a));
            }
        }
        int gp = Math.min(w - n, Math.round(w * Math.max(0, golpe)));
        if (gp > 0) {
            g.fill(x + n, y, x + n + gp, y + h, Ui.alpha(0xFFFFF0D6, 0.9F * a));
        }
    }

    /** Casilla de objeto (18x18 por defecto): oscura con línea; dorada si está elegida. */
    public static void casilla(G g, int x, int y, int lado, boolean elegida, float a) {
        g.fill(x, y, x + lado, y + lado, Ui.alpha(NEGRO, 0.38F * a));
        marco(g, x, y, lado, lado, elegida ? Ui.alpha(ORO, 0.9F * a) : Ui.alpha(BLANCO, 0.20F * a));
    }

    /** Hueco (listas, retratos): un poco más oscuro que el panel, con línea. */
    public static void hueco(G g, int x, int y, int w, int h, float a) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Ui.alpha(NEGRO, 0.28F * a));
        marco(g, x, y, w, h, Ui.alpha(BLANCO, 0.14F * a));
    }

    /**
     * El cuerpo de un botón (sin texto). Normal: cristal con línea; con el mouse: línea blanca; apretado: se llena de blanco; apagado:
     * línea punteada. {@code principal}: dorado macizo (el botón importante de la pantalla).
     */
    public static void cuerpo(G g, int x, int y, int w, int h, float hover, boolean apretado, boolean encendido, boolean principal, int acento) {
        if (!encendido) {
            cristal(g, x, y, w, h, Ui.alpha(NEGRO, 0.25F));
            int c = Ui.alpha(BLANCO, 0.25F);
            for (int i = x + 1; i < x + w - 1; i += 2) {
                g.fill(i, y, i + 1, y + 1, c);
                g.fill(i, y + h - 1, i + 1, y + h, c);
            }
            for (int j = y + 1; j < y + h - 1; j += 2) {
                g.fill(x, j, x + 1, j + 1, c);
                g.fill(x + w - 1, j, x + w, j + 1, c);
            }
            return;
        }
        if (principal) {
            int dy = apretado ? 1 : 0;
            int base = Ui.mix(acento, 0xFFFFFFFF, hover * 0.18F);
            marco(g, x - 1, y - 1 + dy, w + 2, h + 2, Ui.alpha(NEGRO, 0.55F));
            cristal(g, x, y + dy, w, h, base);
            g.fill(x + 1, y + dy, x + w - 1, y + dy + 1, Ui.mix(base, 0xFFFFFFFF, 0.45F));
            if (!apretado) {
                int s = Ui.mix(acento, 0xFF000000, 0.26F);
                g.fill(x + 1, y + h - 2, x + w - 1, y + h, s);
                g.fill(x, y + h - 3, x + 1, y + h - 1, s);
                g.fill(x + w - 1, y + h - 3, x + w, y + h - 1, s);
            }
            return;
        }
        if (apretado) {
            cristal(g, x, y, w, h, Ui.alpha(BLANCO, 0.85F));
            return;
        }
        cristal(g, x, y, w, h, Ui.alpha(BLANCO, 0.08F + 0.12F * hover));
        marco(g, x, y, w, h, Ui.alpha(BLANCO, 0.42F + 0.53F * hover));
    }

    /** Botón con su texto (etiqueta en mayúsculas). Con el mouse encima sale el diamante a la izquierda del texto. */
    public static void boton(G g, int x, int y, int w, int h, String texto, float hover, boolean apretado, boolean encendido, boolean principal,
            int acento) {
        cuerpo(g, x, y, w, h, hover, apretado, encendido, principal, acento);
        String t = texto.toUpperCase(Locale.ROOT);
        int sep = 1;
        int tw = anchoEtiqueta(t, sep);
        if (tw > w - 8) {
            sep = 0;
            tw = anchoEtiqueta(t, 0);
            while (tw > w - 6 && t.length() > 2) {
                t = t.substring(0, t.length() - 1);
                tw = anchoEtiqueta(t, 0);
            }
        }
        int ty = y + (h - 7) / 2;
        int tx = x + (w - tw) / 2;
        if (!encendido) {
            etiqueta(g, t, tx, ty, TENUE, sep);
        } else if (principal) {
            etiqueta(g, t, tx, ty - 1 + (apretado ? 1 : 0), 0xFF2A1C10, sep);
        } else if (apretado) {
            etiqueta(g, t, tx, ty, 0xFF15111C, sep);
        } else {
            boolean cabe = tw + 16 <= w - 4;
            int corre = cabe ? Math.round(4 * hover) : 0;
            if (cabe && hover > 0.05F) {
                diamante(g, tx + corre - 7, y + h / 2, 2, acento, hover);
            }
            etiqueta(g, t, tx + corre, ty, BLANCO, sep);
        }
    }

    /** Una tecla ("Shift", "R") dibujada; devuelve dónde termina. */
    public static int tecla(G g, int x, int y, String s) {
        int w = ancho(s) + 6;
        cristal(g, x, y, w, 11, Ui.alpha(BLANCO, 0.10F));
        marco(g, x, y, w, 11, Ui.alpha(BLANCO, 0.5F));
        g.fill(x + 1, y + 10, x + w - 1, y + 11, Ui.alpha(BLANCO, 0.5F));
        texto(g, s, x + 3, y + 2, BLANCO);
        return x + w;
    }

    /** Colores de gema de una rareza: {color, luz, sombra}. */
    public static int[] gema(Rareza r) {
        return new int[] {r.light | 0xFF000000, Ui.mix(r.light | 0xFF000000, 0xFFFFFFFF, 0.45F), r.dark | 0xFF000000};
    }
}
