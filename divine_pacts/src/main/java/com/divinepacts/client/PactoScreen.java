package com.divinepacts.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Button;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import com.divinepacts.DivinePacts;
import com.divinepacts.pacto.Dios;
import com.divinepacts.pacto.Dioses;
import com.divinepacts.pacto.Pactos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * La ventana del pacto (tecla G; se abre sola al entrar sin dios). Está pensada para los 25 dioses:
 * <ul>
 *     <li><b>Arriba</b>, una tira de bustos que se recorre de izquierda a derecha (flechas, clic o rueda del ratón).</li>
 *     <li><b>A la izquierda</b>, la estatua del dios con su marca; con I, II y III se ve cómo crece (devoto, elegido, avatar).
 *     Debajo, el botón para sellar el pacto (o el favor, si ya hay pacto).</li>
 *     <li><b>A la derecha</b>, una tarjeta para cada cosa: el don (lo que te regala), el poder (tecla y espera), la carga (lo que te
 *     cuesta) y lo que le agrada y le ofende. Cada tarjeta mide lo que mide su texto: nada se encima.</li>
 * </ul>
 */
public class PactoScreen extends UiScreen {
    private static final int LADO = 30, PASO = 34;
    /** (Pruebas) true si en el último dibujo las tarjetas no cupieron en la ventana. */
    public static boolean desborde;
    private Dios visto;
    private int nivelVisto = 3;
    /** Primer dios que se ve en la tira. */
    private int desde;
    /** (Pruebas) El botón de sellar el pacto, cuando está. */
    public BotonMantener sellar;
    /** Vueltas que le quedan a la ruleta del dios al azar y ticks que faltan para la siguiente. */
    private int ruleta, espera;

    public PactoScreen() {
        super(Component.translatable("divine_pacts.titulo"), 420, 236, Theme.AXELIS);
        cabecera = 0;
        suena("divine_pacts:ui.abrir", 1F, 0.7F);
        visto = mio();
        if (visto == null) {
            visto = Dioses.TODOS.get(0);
        } else {
            nivelVisto = Pactos.nivel(Nbt.f(ClientData.player(Pactos.M), "favor"));
        }
    }

    /** La ruleta del dios al azar: va pasando de dios cada vez más despacio hasta quedarse en uno. */
    @Override
    public void tick() {
        super.tick();
        for (com.axeliscore.ui.Widget w : new java.util.ArrayList<>(widgets)) {
            if (w instanceof BotonMantener b && b.completo) {
                b.completo = false;
                com.axeliscore.ui.Ui.click(1F);
                b.onClick.run();
                break;
            }
        }
        if (ruleta > 0 && --espera <= 0) {
            int n = Dioses.TODOS.size(), i = Dioses.TODOS.indexOf(visto), k = i;
            while (n > 1 && k == i) {
                k = (int) (Math.random() * n);
            }
            ver(k);
            ruleta--;
            espera = ruleta > 9 ? 1 : ruleta > 5 ? 2 : ruleta > 2 ? 3 : 5;
            if (ruleta == 0) {
                suena("divine_pacts:ui.listo", 1F, 1F);
            }
        }
    }

    /** Sin pacto no se puede cerrar con Esc: hay que elegir un dios. Con pacto se cierra como cualquier ventana. */
    @Override
    public boolean shouldCloseOnEsc() {
        return mio() != null;
    }

    /** Un sonido de interfaz por su id (solo lo oye este jugador). */
    static void suena(String id, float tono, float vol) {
        try {
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvent.createVariableRangeEvent(com.axeliscore.plat.Ids.parse(id)), tono, vol));
        } catch (RuntimeException ignored) {
            // un nombre mal escrito no debe tirar el juego
        }
    }

    private static Dios mio() {
        return Dioses.de(Nbt.s(ClientData.player(Pactos.M), "dios"));
    }

    private int caben() {
        return (pw - 56) / PASO;
    }

    private int tiraX() {
        int n = Math.min(caben(), Dioses.TODOS.size());
        return px + (pw - n * PASO + (PASO - LADO)) / 2;
    }

    /** Cambia el dios que se ve (y mueve la tira para que quede a la vista). */
    public void ver(int i) {
        int n = Dioses.TODOS.size();
        i = Math.floorMod(i, n);
        if (visto != Dioses.TODOS.get(i)) {
            suena(ruleta > 0 ? "divine_pacts:ui.azar" : "divine_pacts:ui.pasar", ruleta > 0 ? 1F : 0.9F + (i % 5) * 0.06F, 0.8F);
        }
        visto = Dioses.TODOS.get(i);
        if (i < desde) {
            desde = i;
        } else if (i >= desde + caben()) {
            desde = i - caben() + 1;
        }
        desde = Math.max(0, Math.min(desde, Math.max(0, n - caben())));
        reconstruir();
    }

    @Override
    protected void build() {
        int i = Dioses.TODOS.indexOf(visto);
        add(new Button(px + 6, py + 13, 16, 20, "<", () -> ver(i - 1)));
        add(new Button(px + pw - 22, py + 13, 16, 20, ">", () -> ver(i + 1)));
        String[] romanos = {"I", "II", "III"};
        for (int n = 1; n <= 3; n++) {
            int nivel = n;
            add(new Button(px + 10 + (n - 1) * 36, py + 181, 34, 14, romanos[n - 1], () -> {
                nivelVisto = nivel;
                reconstruir();
            }));
        }
        if (mio() != null && mio() != visto) {
            // con pacto, viendo a otro dios: romperlo y pasarse a este (el servidor cobra y comprueba)
            add(new BotonMantener(px + 10, py + ph - 28, 106, 20, Component.translatable("divine_pacts.cambiar").getString(), 2000, Axelis.ORO, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("dios", visto.id);
                ClientData.send(Pactos.CAMBIAR, t);
                Screens.close();
            }).help(Component.translatable("divine_pacts.cambiar.ayuda1", Pactos.COSTO_NIVELES), Component.translatable("divine_pacts.cambiar.ayuda2"),
                    Component.translatable("divine_pacts.mantener", 2)));
        }
        if (mio() == null) {
            // los botones que deciden (sellar, al azar, cambiar) se mantienen presionados: así no se aprietan sin querer
            sellar = new BotonMantener(px + 10, py + ph - 28, 84, 20, Component.translatable("divine_pacts.sellar").getString(), 2000, 0xFFFFFFFF, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("dios", visto.id);
                ClientData.send(Pactos.ELEGIR, t);
                Screens.close();
            });
            add(sellar.principal().help(Component.translatable("divine_pacts.sellar.ayuda", Component.translatable(visto.clave())),
                    Component.translatable("divine_pacts.mantener", 2)));
            // que el destino elija: la ruleta pasa por varios dioses y se queda en uno (igual hay que sellar el pacto)
            add(new BotonMantener(px + 96, py + ph - 28, 20, 20, "?", 1000, Axelis.ORO, () -> {
                ruleta = 16;
                espera = 0;
            }).help(Component.translatable("divine_pacts.azar"), Component.translatable("divine_pacts.azar.ayuda"),
                    Component.translatable("divine_pacts.mantener", 1)));
        }
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        int tx = tiraX(), n = Math.min(caben(), Dioses.TODOS.size());
        if (y >= py + 8 && y < py + 8 + LADO && x >= tx && x < tx + n * PASO) {
            int k = (int) ((x - tx) / PASO);
            if (x - tx - k * PASO < LADO && desde + k < Dioses.TODOS.size()) {
                ver(desde + k);
                return true;
            }
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected boolean onScroll(double x, double y, double delta) {
        if (y < py + 46) {
            ver(Dioses.TODOS.indexOf(visto) + (delta < 0 ? 1 : -1));
            return true;
        }
        return super.onScroll(x, y, delta);
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        Dios d = visto;
        Dios pacto = mio();
        int color = 0xFF000000 | d.color;
        tira(g, mx, my, pacto);
        // ------------------------------------------------------------ izquierda: la estatua y cómo crece la marca
        int lx = px + 10, ly = py + 48, lw = 106;
        Axelis.hueco(g, lx, ly, lw, 130, 1F);
        g.fill(lx + 1, ly + 108, lx + lw - 1, ly + 129, Ui.alpha(d.color | 0xFF000000, 0.10F));
        g.blit(Ids.rl(DivinePacts.MODID, "textures/gui/estatua/" + d.id + "_" + nivelVisto + ".png"), lx + 5, ly + 1, 96, 128, 0, 0, 288, 384, 288, 384);
        Axelis.etiqueta(g, Component.translatable("divine_pacts.nivel." + nivelVisto).getString(), lx + 4, ly + 4, color);
        Axelis.diamante(g, lx + 17 + (nivelVisto - 1) * 36, py + 199, 2, color, 1F);
        // ------------------------------------------------------------ derecha: nombre y tarjetas
        int x = px + 126, w = pw - 126 - 10, y = py + 48;
        Axelis.negra(g, Component.translatable(d.clave()).getString(), x, y, color);
        Axelis.textoDer(g, (Dioses.TODOS.indexOf(d) + 1) + " / " + Dioses.TODOS.size(), x + w, y + 2, Axelis.TENUE);
        Axelis.etiqueta(g, Component.translatable(d.clave() + ".titulo").getString(), x, y + 13, Axelis.GRIS);
        y += 23;
        y = tarjeta(g, x, y, w, "don", Component.translatable("divine_pacts.rotulo.don.sub").getString(), Axelis.VERDE,
                Component.translatable(d.clave() + ".don").getString()) + 3;
        y = tarjeta(g, x, y, w, Component.translatable(d.clave() + ".poder.nombre").getString(),
                Component.translatable("divine_pacts.rotulo.poder.sub", ModClient.teclaPoder(), d.espera).getString(), Axelis.ORO,
                Component.translatable(d.clave() + ".poder").getString()) + 3;
        y = tarjeta(g, x, y, w, "carga", Component.translatable("divine_pacts.rotulo.carga.sub").getString(), Axelis.ROJO_CLARO,
                Component.translatable(d.clave() + ".carga").getString()) + 3;
        int mitad = (w - 3) / 2;
        int y1 = tarjeta(g, x, y, mitad, "agrada", "", Axelis.BLANCO, Component.translatable(d.clave() + ".agrada").getString());
        int y2 = tarjeta(g, x + mitad + 3, y, w - mitad - 3, "ofende", "", Axelis.GRIS, Component.translatable(d.clave() + ".ofende").getString());
        desborde = Math.max(y1, y2) > py + ph - 5;
        // ------------------------------------------------------------ abajo a la izquierda: mi favor (con pacto)
        int by = py + ph - 28;
        if (pacto != null && pacto == d) {
            float favor = Nbt.f(ClientData.player(Pactos.M), "favor");
            Axelis.etiqueta(g, Component.translatable("divine_pacts.favor").getString(), lx, by + 2, Axelis.GRIS);
            Axelis.textoDer(g, Math.round(favor) + " / 100", lx + lw, by + 2, color);
            Axelis.barra(g, lx, by + 13, lw, 4, favor / 100F, color);
            for (int n = 1; n <= 2; n++) {
                int mxp = lx + lw * (n == 1 ? 34 : 67) / 100;
                g.fill(mxp, by + 11, mxp + 1, by + 19, Ui.alpha(Axelis.BLANCO, 0.6F));
            }
        }
    }

    /** La tira de arriba: un busto por dios; el que se ve lleva marco dorado, y el del pacto, un diamante. */
    private void tira(G g, int mx, int my, Dios pacto) {
        int tx = tiraX(), n = Math.min(caben(), Dioses.TODOS.size());
        for (int k = 0; k < n && desde + k < Dioses.TODOS.size(); k++) {
            Dios d = Dioses.TODOS.get(desde + k);
            int x = tx + k * PASO, y = py + 8;
            boolean elegido = d == visto, encima = mx >= x && mx < x + LADO && my >= y && my < y + LADO;
            Axelis.cristal(g, x, y, LADO, LADO, Ui.alpha(elegido ? (0xFF000000 | d.color) : Axelis.NEGRO, elegido ? 0.22F : 0.35F));
            Axelis.marco(g, x, y, LADO, LADO, elegido ? Axelis.ORO : Ui.alpha(Axelis.BLANCO, encima ? 0.6F : 0.2F));
            g.blit(Ids.rl(DivinePacts.MODID, "textures/gui/busto/" + d.id + ".png"), x + 4, y + 4, 22, 22, 0, 0, 66, 66, 66, 66);
            if (elegido) {
                Axelis.diamante(g, x + LADO / 2, y + LADO + 4, 2, Axelis.ORO, 1F);
            }
            if (d == pacto) {
                Axelis.diamante(g, x + LADO - 4, y + 4, 2, 0xFF000000 | d.color, 1F);
            }
        }
        Axelis.guia(g, px + 8, px + pw - 8, py + 43, 1F, false);
    }

    /**
     * Una tarjeta con borde, su raya de color a la izquierda, su rótulo (una clave de {@code divine_pacts.rotulo.*} o un texto ya
     * hecho), una aclaración a la derecha y su texto partido en renglones. Devuelve dónde termina.
     */
    private static int tarjeta(G g, int x, int y, int w, String rotulo, String aclaracion, int color, String texto) {
        List<String> lineas = Ui.wrap(texto, w - 14);
        int h = 15 + lineas.size() * 9 + 2;
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Ui.alpha(Axelis.NEGRO, 0.30F));
        Axelis.marco(g, x, y, w, h, Ui.alpha(Axelis.BLANCO, 0.16F));
        g.fill(x, y + 1, x + 2, y + h - 1, color);
        String clave = "divine_pacts.rotulo." + rotulo;
        String titulo = rotulo.matches("[a-z]+") ? Component.translatable(clave).getString() : rotulo;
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
