package com.spiritlings.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Button;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritus;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * La ventana de tus espiritines (tecla B). Arriba, los cinco elementos: los que ya tienes con su retrato y los que faltan en sombra.
 * A la izquierda el retrato grande; a la derecha su nombre, su nivel y su lazo, en qué te ayuda y cuál es su truco (o dónde nace, si
 * todavía no lo tienes). Abajo, el botón para que te acompañe, llamarlo o guardarlo.
 */
public class EspirituScreen extends UiScreen {
    private static final int LADO = 30, PASO = 34;
    /** (Pruebas) true si en el último dibujo las tarjetas no cupieron en la ventana. */
    public static boolean desborde;
    private Elemento visto;

    public EspirituScreen() {
        super(Component.translatable("spiritlings.titulo"), 300, 202, Theme.AXELIS);
        visto = Elemento.de(Nbt.s(datos(), "activo"));
        if (visto == null) {
            visto = Elemento.FUEGO;
            for (Elemento e : Elemento.values()) {
                if (Nbt.b(datos(), e.id + ".tiene")) {
                    visto = e;
                    break;
                }
            }
        }
    }

    private static CompoundTag datos() {
        return ClientData.player(Spiritlings.MODID);
    }

    private int tiraX() {
        return px + (pw - (Elemento.values().length * PASO - (PASO - LADO))) / 2;
    }

    /** (También para pruebas) Cambia el espiritín que se ve. */
    public void ver(Elemento e) {
        if (e != null && e != visto) {
            visto = e;
            Ui.click(1F + e.ordinal() * 0.06F);
            reconstruir();
        }
    }

    @Override
    protected void build() {
        CompoundTag t = datos();
        Elemento e = visto;
        if (!Nbt.b(t, e.id + ".tiene")) {
            return;
        }
        boolean activo = e.id.equals(Nbt.s(t, "activo"));
        int bx = px + 10, by = py + ph - 26;
        if (!activo) {
            add(new Button(bx, by, 100, 18, Component.translatable("spiritlings.boton.elegir").getString(), () -> {
                CompoundTag d = new CompoundTag();
                d.putString("e", e.id);
                ClientData.send(Espiritus.ELEGIR, d);
            }).principal());
        } else {
            add(new Button(bx, by, 100, 18, Component.translatable(Nbt.b(t, "fuera") ? "spiritlings.boton.guardar" : "spiritlings.boton.llamar").getString(),
                    () -> ClientData.send(Espiritus.LLAMAR)));
        }
    }

    private String ultimo = "";

    @Override
    public void tick() {
        super.tick();
        // si cambió algo (lo elegí, lo llamé, subió de nivel), los botones se ponen al día
        CompoundTag t = datos();
        String ahora = Nbt.s(t, "activo") + Nbt.b(t, "fuera") + Nbt.b(t, visto.id + ".tiene");
        if (!ahora.equals(ultimo)) {
            ultimo = ahora;
            reconstruir();
        }
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        int tx = tiraX(), ty = py + cabecera + 6;
        for (Elemento e : Elemento.values()) {
            int sx = tx + e.ordinal() * PASO;
            if (x >= sx && x < sx + LADO && y >= ty && y < ty + LADO) {
                ver(e);
                return true;
            }
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        CompoundTag t = datos();
        Elemento e = visto;
        int color = 0xFF000000 | e.color;
        boolean tiene = Nbt.b(t, e.id + ".tiene"), evo = Nbt.b(t, e.id + ".evo");
        int forma = ModClient.forma(t, e);
        String activo = Nbt.s(t, "activo");
        // ------------------------------------------------------------ arriba: los cinco
        int tx = tiraX(), ty = py + cabecera + 6;
        for (Elemento x : Elemento.values()) {
            int sx = tx + x.ordinal() * PASO;
            boolean elegido = x == visto, encima = mx >= sx && mx < sx + LADO && my >= ty && my < ty + LADO, mio = Nbt.b(t, x.id + ".tiene");
            Axelis.cristal(g, sx, ty, LADO, LADO, Ui.alpha(elegido ? (0xFF000000 | x.color) : Axelis.NEGRO, elegido ? 0.22F : 0.35F));
            Axelis.marco(g, sx, ty, LADO, LADO, elegido ? Axelis.ORO : Ui.alpha(Axelis.BLANCO, encima ? 0.6F : 0.2F));
            if (mio || !x.secreto()) {
                g.blitTint(ModClient.retrato(x, mio ? ModClient.forma(t, x) : 0), sx + 3, ty + 3, 24, 24, 0, 0, 96, 96, 96, 96, mio ? 0xFFFFFFFF : 0xFF0E0F16);
            }
            if (!mio) {
                Axelis.textoCentro(g, "?", sx + LADO / 2, ty + 11, Axelis.TENUE);
            }
            if (elegido) {
                Axelis.diamante(g, sx + LADO / 2, ty + LADO + 4, 2, Axelis.ORO, 1F);
            }
            if (x.id.equals(activo)) {
                Axelis.diamante(g, sx + LADO - 4, ty + 4, 2, 0xFF000000 | x.color, 1F);
            }
        }
        int top = ty + LADO + 10;
        Axelis.guia(g, px + 8, px + pw - 8, top - 3, 1F, false);
        // ------------------------------------------------------------ izquierda: el retrato
        int lx = px + 10, lw = 100, lh = ph - 26 - 4 - (top - py) - 2;
        Axelis.hueco(g, lx, top, lw, lh, 1F);
        g.fill(lx + 1, top + lh - 20, lx + lw - 1, top + lh - 1, Ui.alpha(color, 0.10F));
        int lado = Math.min(96, lh - 4);
        boolean oculto = !tiene && e.secreto();
        if (oculto) {
            Axelis.negraCentro(g, "?", lx + lw / 2, top + lh / 2 - 6, Axelis.TENUE);
        } else {
            g.blitTint(ModClient.retrato(e, tiene ? forma : 0), lx + (lw - lado) / 2, top + (lh - lado) / 2, lado, lado, 0, 0, 96, 96, 96, 96,
                    tiene ? 0xFFFFFFFF : 0xFF0E0F16);
        }
        Axelis.etiqueta(g, oculto ? "? ? ?" : Component.translatable(e.clave()).getString(), lx + 4, top + 4, oculto ? Axelis.TENUE : color);
        if (!oculto) {
            // sus tres formas en chiquito: las que ya alcanzó a color, las que faltan en sombra, la de ahora con su rombo
            for (int f = 0; f < Elemento.FORMAS; f++) {
                int fx = lx + lw - 4 - (Elemento.FORMAS - f) * 17, fy = top + lh - 19;
                boolean lograda = tiene && f <= forma;
                g.blitTint(ModClient.retrato(e, f), fx, fy, 16, 16, 0, 0, 96, 96, 96, 96, lograda ? 0xFFFFFFFF : 0xFF0E0F16);
                if (tiene && f == forma) {
                    Axelis.diamante(g, fx + 8, fy - 2, 1, Axelis.ORO, 1F);
                }
            }
        }
        // ------------------------------------------------------------ derecha: quién es
        int x = px + 118, w = pw - 118 - 10, y = top;
        if (!tiene) {
            Axelis.negra(g, "? ? ?", x, y, Axelis.GRIS);
            Axelis.etiqueta(g, Component.translatable("spiritlings.falta").getString(), x, y + 13, Axelis.TENUE);
            y += 25;
            y = tarjeta(g, x, y, w, Component.translatable("spiritlings.rotulo.nace").getString(), "", oculto ? Axelis.GRIS : color,
                    Component.translatable("spiritlings.nace." + e.id + ".largo").getString()) + 3;
            if (!oculto) {
                y = tarjeta(g, x, y, w, Component.translatable(e.truco()).getString(), "", Axelis.ORO, Component.translatable(e.truco() + ".desc").getString());
            }
            desborde = y > py + ph - 5;
            return;
        }
        int lazo = Nbt.i(t, e.id + ".lazo"), nivel = Espiritus.nivel(lazo);
        Axelis.negra(g, ModClient.nombre(t, e), x, y, color);
        Axelis.textoDer(g, Component.translatable("spiritlings.nv", nivel).getString(), x + w, y + 2, Axelis.BLANCO);
        Axelis.etiqueta(g, Component.translatable(forma == 2 ? "spiritlings.forma.mayor" : evo ? "spiritlings.forma.evo" : "spiritlings.forma.cria").getString(), x, y + 13, Axelis.GRIS);
        int base = Espiritus.total(nivel), sig = Espiritus.total(nivel + 1);
        boolean tope = nivel >= Espiritus.NIVEL_MAX;
        Axelis.textoDer(g, tope ? Component.translatable("spiritlings.lazo.max").getString()
                : Component.translatable("spiritlings.lazo", lazo - base, sig - base).getString(), x + w, y + 13, Axelis.TENUE);
        Axelis.barra(g, x, y + 24, w, 3, tope ? 1F : (lazo - base) / (float) Math.max(1, sig - base), color);
        if (forma < 2) {
            // cuándo le toca su siguiente forma
            Axelis.texto(g, Component.translatable(evo ? "spiritlings.forma_final_en" : "spiritlings.evoluciona_en", evo ? Espiritus.NIVEL_MAX : Espiritus.NIVEL_EVO)
                    .getString(), x, y + 30, Axelis.TENUE);
        }
        y += forma < 2 ? 41 : 32;
        y = tarjeta(g, x, y, w, Component.translatable("spiritlings.rotulo.ayuda").getString(), "", Axelis.VERDE,
                Component.translatable("spiritlings.pasivo." + e.id + (forma == 2 ? ".mayor" : evo ? ".evo" : "")).getString()) + 3;
        y = tarjeta(g, x, y, w, Component.translatable(e.truco()).getString(),
                Component.translatable("spiritlings.rotulo.tecla", ModClient.tecla(Spiritlings.TECLA_TRUCO, "V")).getString(), Axelis.ORO,
                Component.translatable(e.truco() + ".desc").getString());
        desborde = y > py + ph - 5;
    }

    /** Una tarjeta con borde, su raya de color, su rótulo, una aclaración a la derecha y su texto en renglones. Devuelve dónde termina. */
    private static int tarjeta(G g, int x, int y, int w, String titulo, String aclaracion, int color, String texto) {
        List<String> lineas = Ui.wrap(texto, w - 14);
        int h = 15 + lineas.size() * 9 + 2;
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Ui.alpha(Axelis.NEGRO, 0.30F));
        Axelis.marco(g, x, y, w, h, Ui.alpha(Axelis.BLANCO, 0.16F));
        g.fill(x, y + 1, x + 2, y + h - 1, color);
        Axelis.etiqueta(g, titulo, x + 8, y + 4, color);
        if (!aclaracion.isEmpty()) {
            Axelis.textoDer(g, aclaracion, x + w - 6, y + 4, Axelis.TENUE);
        }
        g.fill(x + 8, y + 13, x + w - 6, y + 14, Ui.alpha(Axelis.BLANCO, 0.10F));
        int ty = y + 15;
        for (String linea : lineas) {
            Axelis.texto(g, linea, x + 8, ty, Axelis.BLANCO);
            ty += 9;
        }
        return y + h;
    }
}
