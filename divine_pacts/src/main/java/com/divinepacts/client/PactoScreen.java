package com.divinepacts.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.plat.client.G;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Button;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import com.divinepacts.pacto.Dios;
import com.divinepacts.pacto.Dioses;
import com.divinepacts.pacto.Pactos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * La ventana del pacto (tecla G; se abre sola al entrar sin dios). A la izquierda los dioses; a la derecha el elegido: su emblema, su
 * don, su poder, su carga y lo que le agrada y le ofende. Sin pacto, abajo está el botón para sellarlo; con pacto, el favor.
 */
public class PactoScreen extends UiScreen {
    private Dios visto;

    public PactoScreen() {
        super(Component.translatable("divine_pacts.titulo"), 404, 232, Theme.AXELIS);
        visto = mio();
        if (visto == null) {
            visto = Dioses.TODOS.get(0);
        }
    }

    private static Dios mio() {
        return Dioses.de(Nbt.s(ClientData.player(Pactos.M), "dios"));
    }

    @Override
    protected void build() {
        int x = px + 10, y = py + 30;
        for (Dios d : Dioses.TODOS) {
            add(new Button(x, y, 92, 18, Component.translatable(d.clave()).getString(), () -> {
                visto = d;
                reconstruir();
            }));
            y += 21;
        }
        if (mio() == null) {
            add(new Button(px + pw - 132, py + ph - 28, 120, 20, Component.translatable("divine_pacts.sellar").getString(), () -> {
                CompoundTag t = new CompoundTag();
                t.putString("dios", visto.id);
                ClientData.send(Pactos.ELEGIR, t);
                Screens.close();
            }).principal());
        }
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        Dios d = visto;
        Dios pacto = mio();
        int x = px + 114, y = py + 30, w = pw - 114 - 12;
        // la raya del dios que se está viendo, junto a su botón
        int fila = Dioses.TODOS.indexOf(d);
        Axelis.diamante(g, px + 106, py + 39 + fila * 21, 2, 0xFF000000 | d.color, 1F);
        // emblema, nombre y título
        g.push();
        g.translate(x, y, 0);
        g.scale(1.5F, 1.5F, 1F);
        g.renderItem(new ItemStack(Plat.item(d.emblema)), 0, 0);
        g.pop();
        Axelis.negra(g, Component.translatable(d.clave()).getString(), x + 30, y + 2, 0xFF000000 | d.color);
        Axelis.etiqueta(g, Component.translatable(d.clave() + ".titulo").getString(), x + 30, y + 15, Axelis.GRIS);
        Axelis.guia(g, x, x + w, y + 28, 1F, false);
        int ty = y + 34;
        ty = parrafo(g, "don", d, x, ty, w, Axelis.VERDE);
        ty = parrafo(g, "poder", d, x, ty, w, Axelis.ORO);
        ty = parrafo(g, "carga", d, x, ty, w, Axelis.ROJO_CLARO);
        ty = parrafo(g, "agrada", d, x, ty, w, Axelis.BLANCO);
        parrafo(g, "ofende", d, x, ty, w, Axelis.BLANCO);
        // abajo: mi favor, o el aviso de que el pacto queda sellado
        int by = py + ph - 24;
        if (pacto == null) {
            int ty2 = by - 1;
            for (String linea : Ui.wrap(Component.translatable("divine_pacts.aviso_sellar").getString(), pw - 160)) {
                Axelis.texto(g, linea, px + 12, ty2, Axelis.TENUE);
                ty2 += 9;
            }
        } else if (pacto == d) {
            float favor = Nbt.f(ClientData.player(Pactos.M), "favor");
            int nivel = Pactos.nivel(favor);
            Axelis.etiqueta(g, Component.translatable("divine_pacts.favor").getString(), x, by, Axelis.GRIS);
            Axelis.barra(g, x + 52, by + 2, w - 130, 4, favor / 100F, 0xFF000000 | d.color);
            Axelis.textoDer(g, Component.translatable("divine_pacts.nivel." + nivel).getString(), x + w, by, 0xFF000000 | d.color);
            for (int n = 1; n <= 2; n++) {
                int mxp = x + 52 + (w - 130) * (n == 1 ? 34 : 67) / 100;
                g.fill(mxp, by, mxp + 1, by + 8, Ui.alpha(Axelis.BLANCO, 0.5F));
            }
        } else {
            Axelis.texto(g, Component.translatable("divine_pacts.otro_dios", Component.translatable(pacto.clave())).getString(), x, by + 3, Axelis.TENUE);
        }
    }

    /** Un renglón con su rótulo de color y su texto partido en líneas. Devuelve dónde sigue el siguiente. */
    private static int parrafo(G g, String que, Dios d, int x, int y, int w, int color) {
        Axelis.etiqueta(g, Component.translatable("divine_pacts.rotulo." + que).getString(), x, y, color);
        String texto = Component.translatable(d.clave() + "." + que).getString();
        if (que.equals("poder")) {
            texto = Component.translatable(d.clave() + ".poder.nombre").getString() + " (" + d.espera + " s): " + texto;
        }
        int ty = y;
        for (String linea : Ui.wrap(texto, w - 80)) {
            Axelis.texto(g, linea, x + 80, ty, Axelis.BLANCO);
            ty += 9;
        }
        return Math.max(ty, y + 9) + 3;
    }
}
