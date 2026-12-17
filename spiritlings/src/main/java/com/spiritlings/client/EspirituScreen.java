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
 * La ventana de tus espiritines (tecla B). Arriba, los que tienes (hasta ocho; puede haber dos del mismo elemento), cada uno con su
 * retrato. A la izquierda el retrato grande; a la derecha su nombre, su nivel, su lazo, sus órdenes, sus ataques y en qué te ayuda.
 * Abajo, el botón para que te acompañe, llamarlo o guardarlo.
 */
public class EspirituScreen extends UiScreen {
    private static final int LADO = 30, PASO = 34;
    /** (Pruebas) true si en el último dibujo las tarjetas no cupieron en la ventana. */
    public static boolean desborde;
    private String visto;

    public EspirituScreen() {
        super(Component.translatable("spiritlings.titulo"), 300, 266, Theme.AXELIS);
        visto = Nbt.s(datos(), "activo");
        List<String> l = Espiritus.lista(datos());
        if (!l.contains(visto)) {
            visto = l.isEmpty() ? "fuego" : l.get(0);
        }
    }

    private static List<String> lista() {
        return Espiritus.lista(datos());
    }

    private static CompoundTag datos() {
        return ClientData.player(Spiritlings.MODID);
    }

    private int tiraX() {
        int n = Math.max(1, lista().size());
        return px + (pw - (n * PASO - (PASO - LADO))) / 2;
    }

    /** (También para pruebas) Cambia el espiritín que se ve. */
    public void ver(Elemento e) {
        if (e != null) {
            ver(e.id);
        }
    }

    public void ver(String id) {
        if (id != null && !id.equals(visto) && lista().contains(id)) {
            visto = id;
            Ui.click(1F + Espiritus.elementoDe(id).ordinal() * 0.06F);
            reconstruir();
        }
    }

    @Override
    protected void build() {
        CompoundTag t = datos();
        String e = visto;
        if (!lista().contains(e)) {
            return;
        }
        boolean activo = e.equals(Nbt.s(t, "activo"));
        int bx = px + 10, by = py + ph - 26;
        if (!activo) {
            add(new Button(bx, by, 100, 18, Component.translatable("spiritlings.boton.elegir").getString(), () -> {
                CompoundTag d = new CompoundTag();
                d.putString("e", e);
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
        String ahora = Nbt.s(t, "activo") + Nbt.b(t, "fuera") + Nbt.s(t, "lista");
        if (!ahora.equals(ultimo)) {
            ultimo = ahora;
            reconstruir();
        }
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        int tx = tiraX(), ty = py + cabecera + 6;
        List<String> l = lista();
        for (int i = 0; i < l.size(); i++) {
            int sx = tx + i * PASO;
            if (x >= sx && x < sx + LADO && y >= ty && y < ty + LADO) {
                ver(l.get(i));
                return true;
            }
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        CompoundTag t = datos();
        List<String> l = lista();
        int tx = tiraX(), ty = py + cabecera + 6;
        if (l.isEmpty()) {
            Axelis.negraCentro(g, Component.translatable("spiritlings.ninguno").getString(), px + pw / 2, py + ph / 2 - 10, Axelis.GRIS);
            Axelis.textoCentro(g, Component.translatable("spiritlings.ninguno.sub").getString(), px + pw / 2, py + ph / 2 + 6, Axelis.TENUE);
            desborde = false;
            return;
        }
        String id = visto;
        Elemento e = Espiritus.elementoDe(id);
        int color = 0xFF000000 | e.color;
        boolean evo = Nbt.b(t, id + ".evo");
        int forma = ModClient.forma(t, id);
        String activo = Nbt.s(t, "activo");
        // ------------------------------------------------------------ arriba: los tuyos
        for (int i = 0; i < l.size(); i++) {
            String x = l.get(i);
            Elemento xe = Espiritus.elementoDe(x);
            int sx = tx + i * PASO;
            boolean elegido = x.equals(visto), encima = mx >= sx && mx < sx + LADO && my >= ty && my < ty + LADO;
            boolean caido = Nbt.l(t, x + ".desmayo") > mundo();
            Axelis.cristal(g, sx, ty, LADO, LADO, Ui.alpha(elegido ? (0xFF000000 | xe.color) : Axelis.NEGRO, elegido ? 0.22F : 0.35F));
            Axelis.marco(g, sx, ty, LADO, LADO, elegido ? Axelis.ORO : Ui.alpha(Axelis.BLANCO, encima ? 0.6F : 0.2F));
            g.blitTint(ModClient.retrato(xe, ModClient.forma(t, x)), sx + 3, ty + 3, 24, 24, 0, 0, 96, 96, 96, 96, caido ? 0x66FFFFFF : 0xFFFFFFFF);
            if (Espiritus.numero(x) > 1) {
                Axelis.textoDer(g, String.valueOf(Espiritus.numero(x)), sx + LADO - 3, ty + LADO - 10, Axelis.BLANCO);
            }
            if (elegido) {
                Axelis.diamante(g, sx + LADO / 2, ty + LADO + 4, 2, Axelis.ORO, 1F);
            }
            if (x.equals(activo)) {
                Axelis.diamante(g, sx + LADO - 4, ty + 4, 2, 0xFF000000 | xe.color, 1F);
            }
        }
        int top = ty + LADO + 10;
        Axelis.guia(g, px + 8, px + pw - 8, top - 3, 1F, false);
        // ------------------------------------------------------------ izquierda: el retrato
        int lx = px + 10, lw = 100, lh = ph - 26 - 4 - (top - py) - 2;
        Axelis.hueco(g, lx, top, lw, lh, 1F);
        g.fill(lx + 1, top + lh - 20, lx + lw - 1, top + lh - 1, Ui.alpha(color, 0.10F));
        int lado = Math.min(96, lh - 4);
        g.blitTint(ModClient.retrato(e, forma), lx + (lw - lado) / 2, top + (lh - lado) / 2, lado, lado, 0, 0, 96, 96, 96, 96, 0xFFFFFFFF);
        Axelis.etiqueta(g, Component.translatable(e.clave()).getString(), lx + 4, top + 4, color);
        for (int f = 0; f < Elemento.FORMAS; f++) {
            int fx = lx + lw - 4 - (Elemento.FORMAS - f) * 17, fy = top + lh - 19;
            g.blitTint(ModClient.retrato(e, f), fx, fy, 16, 16, 0, 0, 96, 96, 96, 96, f <= forma ? 0xFFFFFFFF : 0xFF0E0F16);
            if (f == forma) {
                Axelis.diamante(g, fx + 8, fy - 2, 1, Axelis.ORO, 1F);
            }
        }
        // ------------------------------------------------------------ derecha: quién es
        int x = px + 118, w = pw - 118 - 10, y = top;
        int lazo = Nbt.i(t, id + ".lazo"), nivel = Espiritus.nivel(lazo);
        Axelis.negra(g, ModClient.nombre(t, id), x, y, color);
        Axelis.textoDer(g, Component.translatable("spiritlings.nv", nivel).getString(), x + w, y + 2, Axelis.BLANCO);
        Axelis.etiqueta(g, Component.translatable(forma == 2 ? "spiritlings.forma.mayor" : evo ? "spiritlings.forma.evo" : "spiritlings.forma.cria").getString(), x, y + 13, Axelis.GRIS);
        int base = Espiritus.total(nivel), sig = Espiritus.total(nivel + 1);
        boolean tope = nivel >= Espiritus.NIVEL_MAX;
        Axelis.textoDer(g, tope ? Component.translatable("spiritlings.lazo.max").getString()
                : Component.translatable("spiritlings.lazo", lazo - base, sig - base).getString(), x + w, y + 13, Axelis.TENUE);
        Axelis.barra(g, x, y + 24, w, 3, tope ? 1F : (lazo - base) / (float) Math.max(1, sig - base), color);
        long caido = Nbt.l(t, id + ".desmayo") - mundo();
        String estado = caido > 0 ? Component.translatable("spiritlings.hud.desmayado", (caido + 19) / 20).getString()
                : Component.translatable("spiritlings.orden." + Nbt.i(t, id + ".orden")).getString() + " · "
                + Component.translatable("spiritlings.actitud." + Espiritus.actitud(t, id)).getString()
                + (Nbt.has(t, id + ".cama.x") ? " · " + Component.translatable("spiritlings.con_cama").getString() : "");
        Axelis.texto(g, estado, x, y + 30, caido > 0 ? 0xFFE0453A : Axelis.TENUE);
        y += 41;
        // ------------------------------------------------------------ sus estadísticas (como un Pokémon)
        int[] st = Espiritus.estadisticas(e, forma, nivel);
        int[] maximo = {150, 110, 110, 110};
        int[] colores = {0xFF5BD45B, 0xFFE0453A, 0xFF5FA8FF, 0xFFFFD24D};
        String[] nombres = {"vida", "ataque", "defensa", "velocidad"};
        Axelis.etiqueta(g, Component.translatable("spiritlings.rotulo.estadisticas").getString(), x, y, Axelis.GRIS);
        Axelis.textoDer(g, Component.translatable(e.rasgo()).getString(), x + w, y, Axelis.TENUE);
        y += 11;
        for (int k = 0; k < 4; k++) {
            Axelis.texto(g, Component.translatable("spiritlings.stat." + nombres[k]).getString(), x, y, Axelis.BLANCO);
            int bx = x + 52, bw = w - 52 - 22;
            Axelis.barra(g, bx, y + 3, bw, 3, Math.min(1F, st[k] / (float) maximo[k]), colores[k]);
            Axelis.textoDer(g, String.valueOf(st[k]), x + w, y, Axelis.GRIS);
            y += 9;
        }
        y += 4;
        int sabe = com.spiritlings.espiritu.Habilidades.sabe(nivel);
        String ataques = Component.translatable("spiritlings.ataque.basico", Component.translatable(com.spiritlings.espiritu.Habilidades.clave(e, 0))).getString()
                + "  " + Component.translatable("spiritlings.ataque.habilidad", Component.translatable(com.spiritlings.espiritu.Habilidades.clave(e, sabe))).getString();
        String siguiente = sabe < 3 ? Component.translatable("spiritlings.ataque.siguiente", Component.translatable(com.spiritlings.espiritu.Habilidades.clave(e, sabe + 1)),
                sabe == 1 ? Espiritus.NIVEL_EVO : Espiritus.NIVEL_MAX).getString() : "";
        String eficaz = Component.translatable("spiritlings.eficaz.contra", Component.translatable("spiritlings.eficaz." + e.id)).getString();
        y = tarjeta(g, x, y, w, Component.translatable("spiritlings.rotulo.ataques").getString(), "", 0xFFE0453A,
                ataques + (siguiente.isEmpty() ? "" : " " + siguiente) + " " + eficaz) + 3;
        y = tarjeta(g, x, y, w, Component.translatable("spiritlings.rotulo.ayuda").getString(),
                Component.translatable("spiritlings.rotulo.tecla", ModClient.tecla(Spiritlings.TECLA_TRUCO, "V")).getString(), Axelis.VERDE,
                Component.translatable("spiritlings.pasivo." + e.id + (forma == 2 ? ".mayor" : evo ? ".evo" : "")).getString() + " "
                        + Component.translatable(e.truco()).getString() + ".") + 3;
        desborde = y > py + ph - 5;
    }

    private static long mundo() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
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
